package com.paypulse.frontier.tla.service;

import com.paypulse.frontier.tla.engine.MachineCheckedHoldStateMachine;
import com.paypulse.frontier.tla.engine.TlaStateSpaceExplorer;
import com.paypulse.frontier.tla.entity.FormalHoldEntity;
import com.paypulse.frontier.tla.entity.HoldCaptureEntity;
import com.paypulse.frontier.tla.entity.HoldTransitionAuditEntity;
import com.paypulse.frontier.tla.entity.ModelCheckReportEntity;
import com.paypulse.frontier.tla.model.*;
import com.paypulse.frontier.tla.repository.FormalHoldRepository;
import com.paypulse.frontier.tla.repository.HoldCaptureRepository;
import com.paypulse.frontier.tla.repository.HoldTransitionAuditRepository;
import com.paypulse.frontier.tla.repository.ModelCheckReportRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HoldLifecycleService {

    private final FormalHoldRepository holdRepository;
    private final HoldCaptureRepository captureRepository;
    private final HoldTransitionAuditRepository auditRepository;
    private final ModelCheckReportRepository modelCheckRepository;
    private final MachineCheckedHoldStateMachine stateMachine;
    private final TlaStateSpaceExplorer stateSpaceExplorer;

    @PostConstruct
    public void init() {
        seedCanonicalHold();
    }

    @Transactional
    public FormalHold authorizeHold(
            String accountId,
            String merchantId,
            String currency,
            BigDecimal initialBalance,
            BigDecimal amount,
            int ttlSeconds
    ) {
        long startNano = System.nanoTime();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Hold authorization amount must be strictly positive");
        }
        if (amount.compareTo(initialBalance) > 0) {
            throw new IllegalArgumentException("Hold authorization amount (" + amount + ") exceeds customer initial balance (" + initialBalance + ")");
        }

        String holdId = "hold_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Instant expiresAt = now.plus(ttlSeconds > 0 ? ttlSeconds : 86400, ChronoUnit.SECONDS);

        BigDecimal available = initialBalance.subtract(amount);

        FormalHoldEntity entity = FormalHoldEntity.builder()
                .holdId(holdId)
                .accountId(accountId)
                .merchantId(merchantId)
                .currency(currency != null ? currency : "USD")
                .authorizedAmount(amount.setScale(4, RoundingMode.HALF_UP))
                .capturedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP))
                .remainingHeldAmount(amount.setScale(4, RoundingMode.HALF_UP))
                .initialCustomerBalance(initialBalance.setScale(4, RoundingMode.HALF_UP))
                .availableCustomerBalance(available.setScale(4, RoundingMode.HALF_UP))
                .currentState(HoldState.AUTHORIZED.name())
                .createdAt(now)
                .expiresAt(expiresAt)
                .lastTransitionAt(now)
                .build();

        holdRepository.save(entity);

        double elapsedMs = (System.nanoTime() - startNano) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        HoldTransitionAuditEntity audit = HoldTransitionAuditEntity.builder()
                .auditId("aud_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .holdId(holdId)
                .action(HoldTransitionAction.AUTHORIZE.name())
                .fromState("NONE")
                .toState(HoldState.AUTHORIZED.name())
                .deltaAmount(amount.setScale(4, RoundingMode.HALF_UP))
                .balancePreservationProved(true)
                .transitionLatencyMs(elapsedMs)
                .transitionedAt(now)
                .build();
        auditRepository.save(audit);

        log.info("Authorized formal hold [{}] for account [{}] amount [{} {}]", holdId, accountId, amount, currency);
        return mapToDomain(entity);
    }

    @Transactional
    public HoldTransitionVerdict captureHold(String holdId, BigDecimal amount, boolean isFinal) {
        FormalHoldEntity entity = holdRepository.findById(holdId)
                .orElseThrow(() -> new NoSuchElementException("Hold not found: " + holdId));

        FormalHold domainHold = mapToDomain(entity);
        HoldTransitionAction action = isFinal ? HoldTransitionAction.CAPTURE_FINAL : HoldTransitionAction.CAPTURE_PARTIAL;
        HoldTransitionVerdict verdict = stateMachine.transition(domainHold, action, amount);

        if (verdict.isTransitionAllowed()) {
            entity.setCurrentState(verdict.getNewState().name());
            entity.setCapturedAmount(domainHold.getCapturedAmount().setScale(4, RoundingMode.HALF_UP));
            entity.setRemainingHeldAmount(domainHold.getRemainingEscrowAmount().setScale(4, RoundingMode.HALF_UP));
            entity.setAvailableCustomerBalance(domainHold.getAvailableCustomerBalance().setScale(4, RoundingMode.HALF_UP));
            entity.setLastTransitionAt(verdict.getEvaluatedAt());
            holdRepository.save(entity);

            HoldCaptureEntity captureEntity = HoldCaptureEntity.builder()
                    .captureId("cap_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                    .holdId(holdId)
                    .captureAmount(amount.setScale(4, RoundingMode.HALF_UP))
                    .isFinalCapture(isFinal)
                    .capturedAt(verdict.getEvaluatedAt())
                    .build();
            captureRepository.save(captureEntity);
        }

        HoldTransitionAuditEntity audit = HoldTransitionAuditEntity.builder()
                .auditId("aud_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .holdId(holdId)
                .action(action.name())
                .fromState(verdict.getPreviousState().name())
                .toState(verdict.getNewState().name())
                .deltaAmount(amount.setScale(4, RoundingMode.HALF_UP))
                .balancePreservationProved(verdict.isBalancePreservationProved())
                .transitionLatencyMs(verdict.getEvaluationLatencyMs())
                .transitionedAt(verdict.getEvaluatedAt())
                .build();
        auditRepository.save(audit);

        return verdict;
    }

    @Transactional
    public HoldTransitionVerdict releaseHold(String holdId) {
        FormalHoldEntity entity = holdRepository.findById(holdId)
                .orElseThrow(() -> new NoSuchElementException("Hold not found: " + holdId));

        FormalHold domainHold = mapToDomain(entity);
        HoldTransitionVerdict verdict = stateMachine.transition(domainHold, HoldTransitionAction.RELEASE, domainHold.getRemainingEscrowAmount());

        if (verdict.isTransitionAllowed()) {
            entity.setCurrentState(verdict.getNewState().name());
            entity.setRemainingHeldAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            entity.setAvailableCustomerBalance(domainHold.getAvailableCustomerBalance().setScale(4, RoundingMode.HALF_UP));
            entity.setLastTransitionAt(verdict.getEvaluatedAt());
            holdRepository.save(entity);
        }

        HoldTransitionAuditEntity audit = HoldTransitionAuditEntity.builder()
                .auditId("aud_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .holdId(holdId)
                .action(HoldTransitionAction.RELEASE.name())
                .fromState(verdict.getPreviousState().name())
                .toState(verdict.getNewState().name())
                .deltaAmount(verdict.getDeltaAmount().setScale(4, RoundingMode.HALF_UP))
                .balancePreservationProved(verdict.isBalancePreservationProved())
                .transitionLatencyMs(verdict.getEvaluationLatencyMs())
                .transitionedAt(verdict.getEvaluatedAt())
                .build();
        auditRepository.save(audit);

        return verdict;
    }

    @Transactional
    public HoldTransitionVerdict expireHold(String holdId) {
        FormalHoldEntity entity = holdRepository.findById(holdId)
                .orElseThrow(() -> new NoSuchElementException("Hold not found: " + holdId));

        FormalHold domainHold = mapToDomain(entity);
        HoldTransitionVerdict verdict = stateMachine.transition(domainHold, HoldTransitionAction.EXPIRE, domainHold.getRemainingEscrowAmount());

        if (verdict.isTransitionAllowed()) {
            entity.setCurrentState(verdict.getNewState().name());
            entity.setRemainingHeldAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            entity.setAvailableCustomerBalance(domainHold.getAvailableCustomerBalance().setScale(4, RoundingMode.HALF_UP));
            entity.setLastTransitionAt(verdict.getEvaluatedAt());
            holdRepository.save(entity);
        }

        HoldTransitionAuditEntity audit = HoldTransitionAuditEntity.builder()
                .auditId("aud_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .holdId(holdId)
                .action(HoldTransitionAction.EXPIRE.name())
                .fromState(verdict.getPreviousState().name())
                .toState(verdict.getNewState().name())
                .deltaAmount(verdict.getDeltaAmount().setScale(4, RoundingMode.HALF_UP))
                .balancePreservationProved(verdict.isBalancePreservationProved())
                .transitionLatencyMs(verdict.getEvaluationLatencyMs())
                .transitionedAt(verdict.getEvaluatedAt())
                .build();
        auditRepository.save(audit);

        return verdict;
    }

    public FormalHold getHold(String holdId) {
        FormalHoldEntity entity = holdRepository.findById(holdId)
                .orElseThrow(() -> new NoSuchElementException("Hold not found: " + holdId));
        return mapToDomain(entity);
    }

    public List<FormalHoldEntity> getAllHolds() {
        return holdRepository.findAll();
    }

    public List<HoldTransitionAuditEntity> getHoldAudits(String holdId) {
        return auditRepository.findByHoldIdOrderByTransitionedAtAsc(holdId);
    }

    public List<HoldCaptureEntity> getHoldCaptures(String holdId) {
        return captureRepository.findByHoldIdOrderByCapturedAtAsc(holdId);
    }

    @Transactional
    public StateSpaceExplorationResult runModelCheck(int initialBalance, int maxHoldAmount) {
        int initBal = initialBalance > 0 ? initialBalance : 100;
        int maxHold = maxHoldAmount > 0 ? maxHoldAmount : 100;

        StateSpaceExplorationResult result = stateSpaceExplorer.exploreStateSpace(initBal, maxHold);

        ModelCheckReportEntity reportEntity = ModelCheckReportEntity.builder()
                .reportId("rep_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .initialBalance(initBal)
                .maxHoldAmount(maxHold)
                .totalStatesExplored(result.getTotalStatesExplored())
                .distinctStatesCount(result.getDistinctStatesCount())
                .maxDepthReached(result.getMaxDepthReached())
                .transitionsEvaluated(result.getTransitionsEvaluated())
                .invariantViolationsCount(result.getInvariantViolationsCount())
                .provedSafe(result.isProvedSafe())
                .explorationDurationMs(result.getExplorationDurationMs())
                .evaluatedAt(result.getEvaluatedAt())
                .formalProofSummary(result.getFormalProofSummary())
                .build();

        modelCheckRepository.save(reportEntity);
        return result;
    }

    public List<ModelCheckReportEntity> getModelCheckReports() {
        return modelCheckRepository.findAllByOrderByEvaluatedAtDesc();
    }

    private void seedCanonicalHold() {
        if (holdRepository.existsById("hold_demo_canonical")) {
            return;
        }

        log.info("Seeding canonical TLA+ hold demonstration data...");
        // 1. Authorize $100 hold on account with $500 balance
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        FormalHoldEntity hold = FormalHoldEntity.builder()
                .holdId("hold_demo_canonical")
                .accountId("acc_hold_user_1")
                .merchantId("merch_cloud_store")
                .currency("USD")
                .authorizedAmount(new BigDecimal("100.0000"))
                .capturedAmount(new BigDecimal("35.0000"))
                .remainingHeldAmount(new BigDecimal("65.0000"))
                .initialCustomerBalance(new BigDecimal("500.0000"))
                .availableCustomerBalance(new BigDecimal("400.0000"))
                .currentState(HoldState.PARTIALLY_CAPTURED.name())
                .createdAt(now.minus(1, ChronoUnit.HOURS))
                .expiresAt(now.plus(7, ChronoUnit.DAYS))
                .lastTransitionAt(now.minus(30, ChronoUnit.MINUTES))
                .build();
        holdRepository.save(hold);

        // 2. Authorize audit
        auditRepository.save(HoldTransitionAuditEntity.builder()
                .auditId("aud_demo_init")
                .holdId("hold_demo_canonical")
                .action(HoldTransitionAction.AUTHORIZE.name())
                .fromState("NONE")
                .toState(HoldState.AUTHORIZED.name())
                .deltaAmount(new BigDecimal("100.0000"))
                .balancePreservationProved(true)
                .transitionLatencyMs(0.85)
                .transitionedAt(now.minus(1, ChronoUnit.HOURS))
                .build());

        // 3. Partial Capture audit & entity
        captureRepository.save(HoldCaptureEntity.builder()
                .captureId("cap_demo_part_1")
                .holdId("hold_demo_canonical")
                .captureAmount(new BigDecimal("35.0000"))
                .isFinalCapture(false)
                .capturedAt(now.minus(30, ChronoUnit.MINUTES))
                .build());

        auditRepository.save(HoldTransitionAuditEntity.builder()
                .auditId("aud_demo_part_1")
                .holdId("hold_demo_canonical")
                .action(HoldTransitionAction.CAPTURE_PARTIAL.name())
                .fromState(HoldState.AUTHORIZED.name())
                .toState(HoldState.PARTIALLY_CAPTURED.name())
                .deltaAmount(new BigDecimal("35.0000"))
                .balancePreservationProved(true)
                .transitionLatencyMs(0.62)
                .transitionedAt(now.minus(30, ChronoUnit.MINUTES))
                .build());

        // 4. Initial state-space model checking run
        runModelCheck(100, 100);
        log.info("Canonical TLA+ hold data successfully seeded.");
    }

    private FormalHold mapToDomain(FormalHoldEntity entity) {
        return FormalHold.builder()
                .holdId(entity.getHoldId())
                .accountId(entity.getAccountId())
                .merchantId(entity.getMerchantId())
                .currency(entity.getCurrency())
                .authorizedAmount(entity.getAuthorizedAmount())
                .capturedAmount(entity.getCapturedAmount())
                .remainingEscrowAmount(entity.getRemainingHeldAmount())
                .initialCustomerBalance(entity.getInitialCustomerBalance())
                .availableCustomerBalance(entity.getAvailableCustomerBalance())
                .state(HoldState.valueOf(entity.getCurrentState()))
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .updatedAt(entity.getLastTransitionAt())
                .build();
    }
}
