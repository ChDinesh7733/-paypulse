package com.paypulse.research.tla.service;

import com.paypulse.research.tla.conformance.TlaConformanceHarness;
import com.paypulse.research.tla.engine.PaymentStateMachineEngine;
import com.paypulse.research.tla.engine.PaymentStateMachineEngine.MachineState;
import com.paypulse.research.tla.exception.PaymentNotFoundException;
import com.paypulse.research.tla.model.dto.*;
import com.paypulse.research.tla.model.entity.PaymentLifecycleEntity;
import com.paypulse.research.tla.model.entity.PaymentTransitionAuditEntity;
import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import com.paypulse.research.tla.repository.PaymentLifecycleRepository;
import com.paypulse.research.tla.repository.PaymentTransitionAuditRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PaymentLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(PaymentLifecycleService.class);

    private final PaymentLifecycleRepository paymentRepository;
    private final PaymentTransitionAuditRepository transitionRepository;
    private final PaymentStateMachineEngine engine;
    private final TlaConformanceHarness conformanceHarness;

    @Transactional
    public PaymentLifecycleResponse createPayment(CreatePaymentRequest request, String correlationId) {
        long now = Instant.now().toEpochMilli();

        // 1. Idempotency Check
        Optional<PaymentLifecycleEntity> existing = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.info("[IDEMPOTENT_REPLAY] Returning existing payment for key {}, Payment: {}, Corr: {}",
                    request.getIdempotencyKey(), existing.get().getPaymentId(), correlationId);
            return toResponseDto(existing.get(), true);
        }

        String paymentId = "PAY-TLA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long authExpiry = now + request.getAuthTtlMs();

        PaymentLifecycleEntity entity = PaymentLifecycleEntity.builder()
                .paymentId(paymentId)
                .idempotencyKey(request.getIdempotencyKey())
                .debtorAccount(request.getDebtorAccount())
                .creditorAccount(request.getCreditorAccount())
                .amountUsd(request.getAmountUsd())
                .state(PaymentState.INIT)
                .authExpired(false)
                .captureCount(0)
                .authExpiryEpochMs(authExpiry)
                .createdEpochMs(now)
                .updatedEpochMs(now)
                .correlationId(correlationId)
                .build();

        paymentRepository.save(entity);

        // Record Initial Transition Audit
        recordTransitionAudit(paymentId, PaymentState.INIT, PaymentState.INIT, PaymentAction.AUTHORIZE, now, true, correlationId);

        log.info("[TLA_PAYMENT_INITIATED] Payment {} created for amount ${}, Corr: {}", paymentId, request.getAmountUsd(), correlationId);
        return toResponseDto(entity, false);
    }

    @Transactional
    public PaymentLifecycleResponse transitionPayment(String paymentId, TransitionRequest request, String correlationId) {
        long now = Instant.now().toEpochMilli();

        PaymentLifecycleEntity entity = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + paymentId));

        PaymentState fromState = entity.getState();

        // Check if authorization has expired based on epoch time
        boolean isExpired = entity.isAuthExpired() || (now > entity.getAuthExpiryEpochMs());
        if (isExpired && !entity.isAuthExpired()) {
            entity.setAuthExpired(true);
        }

        // Build current state representation for engine
        BigDecimal initialBalance = entity.getAmountUsd().multiply(new BigDecimal("2")); // e.g. 2x amount
        BigDecimal debtorBal = (entity.getState() == PaymentState.INIT) ? initialBalance : initialBalance.subtract(entity.getAmountUsd());
        BigDecimal escrowBal = (entity.getState() == PaymentState.AUTHORIZED || entity.getState() == PaymentState.CAPTURED) ? entity.getAmountUsd() : BigDecimal.ZERO;
        BigDecimal creditorBal = (entity.getState() == PaymentState.SETTLED) ? entity.getAmountUsd() : BigDecimal.ZERO;

        MachineState machineState = MachineState.builder()
                .state(entity.getState())
                .debtorBalance(debtorBal)
                .creditorBalance(creditorBal)
                .escrowBalance(escrowBal)
                .amount(entity.getAmountUsd())
                .initialTotalBalance(initialBalance)
                .authExpired(entity.isAuthExpired())
                .captureCount(entity.getCaptureCount())
                .settledOnce(entity.getSettledEpochMs() != null)
                .failedOnce(entity.getState() == PaymentState.FAILED)
                .build();

        // Execute transition with TLA+ invariant validation
        MachineState postState = engine.executeTransition(machineState, request.getAction());

        // Update Entity
        entity.setState(postState.getState());
        entity.setAuthExpired(postState.isAuthExpired());
        entity.setCaptureCount(postState.getCaptureCount());
        entity.setUpdatedEpochMs(now);
        entity.setCorrelationId(correlationId);
        if (postState.getState() == PaymentState.SETTLED && entity.getSettledEpochMs() == null) {
            entity.setSettledEpochMs(now);
        }

        paymentRepository.save(entity);

        // Record Audit Transition
        recordTransitionAudit(paymentId, fromState, postState.getState(), request.getAction(), now, true, correlationId);

        log.info("[TLA_TRANSITION_APPLIED] Payment {}: {} -> {} via {}, Corr: {}",
                paymentId, fromState, postState.getState(), request.getAction(), correlationId);

        return toResponseDto(entity, false);
    }

    @Transactional(readOnly = true)
    public PaymentLifecycleResponse getPaymentById(String paymentId) {
        PaymentLifecycleEntity entity = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + paymentId));
        return toResponseDto(entity, false);
    }

    @Transactional(readOnly = true)
    public List<PaymentLifecycleEntity> listPayments() {
        return paymentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<TransitionAuditDto> getTransitions(String paymentId) {
        return transitionRepository.findByPaymentIdOrderByTransitionEpochMsAsc(paymentId).stream()
                .map(this::toAuditDto)
                .toList();
    }

    public TlaVerificationReportDto runConformanceVerification() {
        return conformanceHarness.runFullConformanceVerification();
    }

    private void recordTransitionAudit(
            String paymentId,
            PaymentState fromState,
            PaymentState toState,
            PaymentAction action,
            long epochMs,
            boolean invariantPassed,
            String correlationId
    ) {
        PaymentTransitionAuditEntity audit = PaymentTransitionAuditEntity.builder()
                .transitionId("TRANS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .paymentId(paymentId)
                .fromState(fromState)
                .toState(toState)
                .action(action)
                .transitionEpochMs(epochMs)
                .invariantCheckPassed(invariantPassed)
                .correlationId(correlationId)
                .build();
        transitionRepository.save(audit);
    }

    private PaymentLifecycleResponse toResponseDto(PaymentLifecycleEntity entity, boolean isReplay) {
        return PaymentLifecycleResponse.builder()
                .paymentId(entity.getPaymentId())
                .idempotencyKey(entity.getIdempotencyKey())
                .debtorAccount(entity.getDebtorAccount())
                .creditorAccount(entity.getCreditorAccount())
                .amountUsd(entity.getAmountUsd())
                .state(entity.getState())
                .authExpired(entity.isAuthExpired())
                .captureCount(entity.getCaptureCount())
                .authExpiryEpochMs(entity.getAuthExpiryEpochMs())
                .createdEpochMs(entity.getCreatedEpochMs())
                .updatedEpochMs(entity.getUpdatedEpochMs())
                .settledEpochMs(entity.getSettledEpochMs())
                .isIdempotentReplay(isReplay)
                .correlationId(entity.getCorrelationId())
                .build();
    }

    private TransitionAuditDto toAuditDto(PaymentTransitionAuditEntity entity) {
        return TransitionAuditDto.builder()
                .transitionId(entity.getTransitionId())
                .paymentId(entity.getPaymentId())
                .fromState(entity.getFromState())
                .toState(entity.getToState())
                .action(entity.getAction())
                .transitionEpochMs(entity.getTransitionEpochMs())
                .invariantCheckPassed(entity.isInvariantCheckPassed())
                .correlationId(entity.getCorrelationId())
                .build();
    }
}
