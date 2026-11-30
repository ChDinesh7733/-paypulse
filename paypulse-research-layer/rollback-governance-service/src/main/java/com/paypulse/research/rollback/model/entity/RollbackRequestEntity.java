package com.paypulse.research.rollback.model.entity;

import com.paypulse.research.rollback.model.enums.EvidenceStandard;
import com.paypulse.research.rollback.model.enums.OutcomePathway;
import com.paypulse.research.rollback.model.enums.RollbackCondition;
import com.paypulse.research.rollback.model.enums.TriggerAuthority;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "rollback_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RollbackRequestEntity {

    @Id
    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(name = "idempotency_key", length = 64, nullable = false, unique = true)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_authority", length = 64, nullable = false)
    private TriggerAuthority triggerAuthority;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_code", length = 64, nullable = false)
    private RollbackCondition conditionCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_type", length = 64, nullable = false)
    private EvidenceStandard evidenceType;

    @Column(name = "attestation_payload_hex", length = 4000, nullable = false)
    private String attestationPayloadHex;

    @Column(name = "attestation_signature_hex", length = 128, nullable = false)
    private String attestationSignatureHex;

    @Column(name = "authority_public_key_hex", length = 64, nullable = false)
    private String authorityPublicKeyHex;

    @Column(name = "amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal amountUsd;

    @Column(name = "debtor_account", length = 64, nullable = false)
    private String debtorAccount;

    @Column(name = "creditor_account", length = 64, nullable = false)
    private String creditorAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome_pathway", length = 32, nullable = false)
    private OutcomePathway outcomePathway;

    @Column(name = "compensation_tx_id", length = 64)
    private String compensationTxId;

    @Column(name = "adjudication_case_id", length = 64)
    private String adjudicationCaseId;

    @Column(name = "rejection_reason", length = 512)
    private String rejectionReason;

    @Column(name = "is_idempotent_replayed", nullable = false)
    @Builder.Default
    private Boolean isIdempotentReplayed = false;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;

    @Column(name = "correlation_id", length = 64, nullable = false)
    private String correlationId;
}
