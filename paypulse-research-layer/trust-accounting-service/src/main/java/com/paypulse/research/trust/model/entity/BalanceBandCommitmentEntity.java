package com.paypulse.research.trust.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "balance_band_commitments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceBandCommitmentEntity {

    @Id
    @Column(name = "commitment_id", length = 64)
    private String commitmentId;

    @Column(name = "participant_id", length = 64, nullable = false)
    private String participantId;

    @Column(name = "commitment_hash", length = 128, nullable = false)
    private String commitmentHash;

    @Column(name = "band_lower_usd", nullable = false, precision = 19, scale = 4)
    private BigDecimal bandLowerUsd;

    @Column(name = "band_upper_usd", nullable = false, precision = 19, scale = 4)
    private BigDecimal bandUpperUsd;

    @Column(name = "is_valid", nullable = false)
    private Boolean isValid;

    @Column(name = "verified_epoch_ms", nullable = false)
    private Long verifiedEpochMs;
}
