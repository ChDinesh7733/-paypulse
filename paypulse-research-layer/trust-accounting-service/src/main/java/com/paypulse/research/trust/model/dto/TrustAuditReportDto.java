package com.paypulse.research.trust.model.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustAuditReportDto {
    private int totalPropertiesCount;
    private int provenPropertiesCount;
    private int trustedPropertiesCount;
    private double cryptographicProofCoveragePercent;
    private BigDecimal totalTrustedExposureUsd;
    private Map<String, BigDecimal> exposureByRiskBearerUsd;
    private List<TrustPropertyDto> overdueReviewProperties;
    private String auditTimestamp;
    private String auditAssessmentTier; // e.g. "AAA - QUANTITATIVE RESIDUAL TRUST ACCOUNTED"
}
