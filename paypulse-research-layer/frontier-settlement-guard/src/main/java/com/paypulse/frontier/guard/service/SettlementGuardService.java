package com.paypulse.frontier.guard.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.guard.entity.SettlementGuardAuditLogEntity;
import com.paypulse.frontier.guard.model.*;
import com.paypulse.frontier.guard.repository.SettlementGuardAuditRepository;
import com.paypulse.frontier.guard.solver.Z3SettlementSolver;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementGuardService {

    private final Z3SettlementSolver solver;
    private final SettlementGuardAuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public GuardVerdict verifyAndAudit(GuardRequest request) {
        GuardVerdict verdict = solver.verify(request);

        String counterexampleJson = null;
        if (verdict.getCounterexample() != null) {
            try {
                counterexampleJson = objectMapper.writeValueAsString(verdict.getCounterexample());
            } catch (Exception e) {
                counterexampleJson = verdict.getCounterexample().toString();
            }
        }

        SettlementGuardAuditLogEntity entity = SettlementGuardAuditLogEntity.builder()
                .transactionId(request.getTransactionId())
                .senderAccountId(request.getSenderAccountId())
                .receiverAccountId(request.getReceiverAccountId())
                .currency(request.getCurrency())
                .grossAmount(request.getGrossAmount())
                .feeAmount(request.getFeeAmount() != null ? request.getFeeAmount() : BigDecimal.ZERO)
                .proofStatus(verdict.getProofStatus())
                .isAllowedToCommit(verdict.isAllowedToCommit())
                .solverLatencyMs(verdict.getSolverLatencyMs())
                .invariantsChecked(verdict.getInvariantsChecked() != null ? verdict.getInvariantsChecked().toString() : "ALL")
                .counterexampleDetail(counterexampleJson)
                .smtFormula(verdict.getSmtLibFormula())
                .solverEngine(verdict.getSolverEngine())
                .isRealSolver(verdict.isRealSolver())
                .createdAt(Instant.now())
                .build();

        auditRepository.save(entity);

        return verdict;
    }

    public Page<SettlementGuardAuditLogEntity> getAudits(Pageable pageable) {
        return auditRepository.findAll(pageable);
    }

    public Optional<SettlementGuardAuditLogEntity> getAuditByTransactionId(String transactionId) {
        return auditRepository.findByTransactionId(transactionId);
    }

    public Map<String, Object> getSystemStats() {
        long total = auditRepository.count();
        long proven = auditRepository.countByProofStatus(ProofStatus.PROVED_UNSAT);
        long violated = auditRepository.countByProofStatus(ProofStatus.VIOLATED_SAT);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalVerificationsEvaluated", total);
        stats.put("provenSafeCommits", proven);
        stats.put("violatedRejections", violated);
        stats.put("cleanCommitRatePercent", total > 0 ? (double) proven / total * 100.0 : 100.0);
        stats.put("solverStatus", "ACTIVE");
        stats.put("formalLogic", "QF_LRA (Quantifier-Free Linear Real Arithmetic)");
        return stats;
    }

    @PostConstruct
    public void seedInitialAudits() {
        if (auditRepository.count() > 0) return;

        log.info("Seeding PayPulse Frontier Lab :: SMT/Z3 Settlement Guard canonical verifications...");

        // 1. Nominal Clean P2P Settlement (PROVED_UNSAT)
        verifyAndAudit(GuardRequest.builder()
                .transactionId("tx_frontier_seed_nominal_01")
                .senderAccountId("acc_alice_treasury")
                .receiverAccountId("acc_bob_merchant")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("84100.00"))
                .receiverInitialBalance(new BigDecimal("112450.00"))
                .grossAmount(new BigDecimal("5000.00"))
                .feeAmount(new BigDecimal("0.00"))
                .singleMandateCap(new BigDecimal("100000.00"))
                .build());

        // 2. Overdraft Violation Counterexample (VIOLATED_SAT)
        verifyAndAudit(GuardRequest.builder()
                .transactionId("tx_frontier_seed_overdraft_02")
                .senderAccountId("acc_charlie_retail")
                .receiverAccountId("acc_bob_merchant")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("250.00"))
                .receiverInitialBalance(new BigDecimal("1000.00"))
                .grossAmount(new BigDecimal("2500.00"))
                .feeAmount(new BigDecimal("0.00"))
                .build());

        // 3. Mandate Spending Cap Breach (VIOLATED_SAT)
        verifyAndAudit(GuardRequest.builder()
                .transactionId("tx_frontier_seed_cap_breach_03")
                .senderAccountId("acc_agent_sweeper_99")
                .receiverAccountId("acc_liquidity_pool")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("500000.00"))
                .receiverInitialBalance(new BigDecimal("200000.00"))
                .grossAmount(new BigDecimal("150000.00"))
                .singleMandateCap(new BigDecimal("50000.00")) // Cap is ₹50,000, attempt is ₹150,000
                .build());

        log.info("Seeded canonical formal verifications in Frontier Settlement Guard.");
    }
}
