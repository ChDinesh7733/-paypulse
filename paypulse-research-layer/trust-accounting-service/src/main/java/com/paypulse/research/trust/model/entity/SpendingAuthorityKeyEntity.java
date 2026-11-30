package com.paypulse.research.trust.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "spending_authority_keys")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpendingAuthorityKeyEntity {

    @Id
    @Column(name = "authority_id", length = 64)
    private String authorityId;

    @Column(name = "algorithm", length = 32, nullable = false)
    @Builder.Default
    private String algorithm = "ED25519";

    @Column(name = "public_key_hex", length = 128, nullable = false)
    private String publicKeyHex;

    @Column(name = "max_single_tx_limit_usd", nullable = false, precision = 19, scale = 4)
    private BigDecimal maxSingleTxLimitUsd;

    @Column(name = "valid_until_epoch_ms", nullable = false)
    private Long validUntilEpochMs;

    @Column(name = "is_revoked", nullable = false)
    @Builder.Default
    private Boolean isRevoked = false;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
