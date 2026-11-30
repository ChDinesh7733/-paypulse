package com.paypulse.research.batch.model.entity;

import com.paypulse.research.batch.model.enums.SettlementRail;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "pq_batched_payments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchedPaymentEntity {

    @Id
    @Column(name = "payment_id", length = 64, nullable = false)
    private String paymentId;

    @Column(name = "batch_id", length = 64, nullable = false)
    private String batchId;

    @Column(name = "leaf_index", nullable = false)
    private Integer leafIndex;

    @Column(name = "leaf_hash", length = 64, nullable = false)
    private String leafHash;

    @Column(name = "debtor_account", length = 64, nullable = false)
    private String debtorAccount;

    @Column(name = "creditor_account", length = 64, nullable = false)
    private String creditorAccount;

    @Column(name = "amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal amountUsd;

    @Enumerated(EnumType.STRING)
    @Column(name = "rail", length = 32, nullable = false)
    private SettlementRail rail;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;
}
