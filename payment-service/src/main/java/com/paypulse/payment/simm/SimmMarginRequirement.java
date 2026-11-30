package com.paypulse.payment.simm;

import java.math.BigDecimal;

/**
 * Institutional ISDA SIMM v2.6 portfolio margin requirement & netting calculation.
 */
public record SimmMarginRequirement(
        String accountId,
        String accountName,
        BigDecimal grossUnnettedMarginUsd,
        BigDecimal simmNetInitialMarginUsd,
        BigDecimal nettingBenefitUsd,
        BigDecimal nettingDiscountPercent,
        BigDecimal variationMarginUsd,
        BigDecimal totalMarginRequirementUsd,
        BigDecimal pledgedCollateralUsd,
        String marginHealthStatus
) {}
