package com.paypulse.research.atomic.model.entity;

import com.paypulse.research.atomic.model.enums.EscrowStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "proof_escrows")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProofEscrowEntity {

    @Id
    @Column(name = "escrow_id", length = 64, nullable = false)
    private String escrowId;

    @Column(name = "idempotency_key", length = 64, nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "agent_account", length = 64, nullable = false)
    private String agentAccount;

    @Column(name = "provider_account", length = 64, nullable = false)
    private String providerAccount;

    @Column(name = "amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal amountUsd;

    @Column(name = "input_commitment", length = 64, nullable = false)
    private String inputCommitment;

    @Column(name = "verifying_key_hex", columnDefinition = "TEXT", nullable = false)
    private String verifyingKeyHex;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private EscrowStatus status;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;

    @Column(name = "expiry_epoch_ms", nullable = false)
    private Long expiryEpochMs;

    @Column(name = "released_epoch_ms")
    private Long releasedEpochMs;

    @Column(name = "refunded_epoch_ms")
    private Long refundedEpochMs;

    @Column(name = "submitted_output", columnDefinition = "TEXT")
    private String submittedOutput;

    @Column(name = "submitted_salt", length = 64)
    private String submittedSalt;

    @Column(name = "submitted_proof_hex", columnDefinition = "TEXT")
    private String submittedProofHex;

    @Column(name = "release_tx_id", length = 64)
    private String releaseTxId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
