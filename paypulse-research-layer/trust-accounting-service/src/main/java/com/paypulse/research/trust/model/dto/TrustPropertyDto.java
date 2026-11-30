package com.paypulse.research.trust.model.dto;

import com.paypulse.research.trust.model.enums.AuditStatus;
import com.paypulse.research.trust.model.enums.RiskBearer;
import com.paypulse.research.trust.model.enums.TrustCategory;
import com.paypulse.research.trust.model.enums.VerificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustPropertyDto {

    @NotBlank(message = "propertyId is mandatory")
    private String propertyId;

    @NotBlank(message = "name is mandatory")
    private String name;

    @NotNull(message = "category is mandatory")
    private TrustCategory category;

    @NotNull(message = "verificationType is mandatory")
    private VerificationType verificationType;

    private String cryptographicPrimitive;

    private String assumptionDescription;

    @NotNull(message = "riskBearer is mandatory")
    private RiskBearer riskBearer;

    @NotNull(message = "exposureBoundUsd is mandatory")
    private BigDecimal exposureBoundUsd;

    @NotNull(message = "reviewExpiryEpochMs is mandatory")
    private Long reviewExpiryEpochMs;

    private AuditStatus auditStatus;

    private Instant createdAt;
    private Instant updatedAt;
}
