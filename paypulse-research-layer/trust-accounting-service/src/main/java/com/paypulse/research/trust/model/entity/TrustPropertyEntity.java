package com.paypulse.research.trust.model.entity;

import com.paypulse.research.trust.model.enums.AuditStatus;
import com.paypulse.research.trust.model.enums.RiskBearer;
import com.paypulse.research.trust.model.enums.TrustCategory;
import com.paypulse.research.trust.model.enums.VerificationType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trust_properties")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustPropertyEntity {

    @Id
    @Column(name = "property_id", length = 64)
    private String propertyId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private TrustCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_type", nullable = false, length = 16)
    private VerificationType verificationType;

    @Column(name = "cryptographic_primitive", length = 64)
    private String cryptographicPrimitive;

    @Column(name = "assumption_description", length = 4000)
    private String assumptionDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_bearer", nullable = false, length = 64)
    private RiskBearer riskBearer;

    @Column(name = "exposure_bound_usd", nullable = false, precision = 19, scale = 4)
    private BigDecimal exposureBoundUsd;

    @Column(name = "review_expiry_epoch_ms", nullable = false)
    private Long reviewExpiryEpochMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "audit_status", nullable = false, length = 32)
    private AuditStatus auditStatus;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Version
    @Column(name = "version")
    private Long version;

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = Instant.now();
    }
}
