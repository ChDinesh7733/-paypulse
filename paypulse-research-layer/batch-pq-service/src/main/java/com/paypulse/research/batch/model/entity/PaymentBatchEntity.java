package com.paypulse.research.batch.model.entity;

import com.paypulse.research.batch.model.enums.BatchStatus;
import com.paypulse.research.batch.model.enums.SettlementRail;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "pq_payment_batches")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentBatchEntity {

    @Id
    @Column(name = "batch_id", length = 64, nullable = false)
    private String batchId;

    @Column(name = "batch_seq", nullable = false, unique = true)
    private Long batchSeq;

    @Column(name = "payment_count", nullable = false)
    private Integer paymentCount;

    @Column(name = "total_volume_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal totalVolumeUsd;

    @Column(name = "merkle_root_hex", length = 64, nullable = false)
    private String merkleRootHex;

    @Column(name = "pq_signature_hex", columnDefinition = "TEXT", nullable = false)
    private String pqSignatureHex;

    @Column(name = "authority_public_key_hex", columnDefinition = "TEXT", nullable = false)
    private String authorityPublicKeyHex;

    @Column(name = "pq_algorithm", length = 32, nullable = false)
    private String pqAlgorithm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private BatchStatus status;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;

    @Column(name = "dispatched_epoch_ms")
    private Long dispatchedEpochMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "rail", length = 32, nullable = false)
    private SettlementRail rail;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
