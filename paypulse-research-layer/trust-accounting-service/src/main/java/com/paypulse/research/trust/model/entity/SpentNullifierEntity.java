package com.paypulse.research.trust.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "spent_nullifiers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpentNullifierEntity {

    @Id
    @Column(name = "nullifier_hash", length = 64, nullable = false)
    private String nullifierHash;

    @Column(name = "commitment_hash", length = 64, nullable = false)
    private String commitmentHash;

    @Column(name = "spent_by_account", length = 64, nullable = false)
    private String spentByAccount;

    @Column(name = "amount_usd", nullable = false, precision = 19, scale = 4)
    private BigDecimal amountUsd;

    @Column(name = "tx_reference", length = 64, nullable = false)
    private String txReference;

    @Column(name = "spent_epoch_ms", nullable = false)
    private Long spentEpochMs;

    @Column(name = "correlation_id", length = 64, nullable = false)
    private String correlationId;
}
