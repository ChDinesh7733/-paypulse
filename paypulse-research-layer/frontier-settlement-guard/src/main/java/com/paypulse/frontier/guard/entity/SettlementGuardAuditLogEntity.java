package com.paypulse.frontier.guard.entity;

import com.paypulse.frontier.guard.model.ProofStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "settlement_guard_audit_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementGuardAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private String transactionId;

    @Column(name = "sender_account_id", nullable = false)
    private String senderAccountId;

    @Column(name = "receiver_account_id", nullable = false)
    private String receiverAccountId;

    @Column(name = "currency", nullable = false, length = 8)
    private String currency;

    @Column(name = "gross_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal grossAmount;

    @Column(name = "fee_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal feeAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "proof_status", nullable = false, length = 24)
    private ProofStatus proofStatus;

    @Column(name = "is_allowed_to_commit", nullable = false)
    private boolean isAllowedToCommit;

    @Column(name = "solver_latency_ms", nullable = false)
    private double solverLatencyMs;

    @Column(name = "invariants_checked", columnDefinition = "TEXT")
    private String invariantsChecked;

    @Column(name = "counterexample_detail", columnDefinition = "TEXT")
    private String counterexampleDetail;

    @Column(name = "smt_formula", columnDefinition = "TEXT", nullable = false)
    private String smtFormula;

    @Column(name = "solver_engine", nullable = false)
    private String solverEngine;

    @Column(name = "is_real_solver", nullable = false)
    private boolean isRealSolver;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
