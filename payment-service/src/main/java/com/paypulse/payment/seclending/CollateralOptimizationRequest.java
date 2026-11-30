package com.paypulse.payment.seclending;

import java.math.BigDecimal;

/**
 * Request payload for Cheapest-to-Deliver collateral optimization.
 */
public record CollateralOptimizationRequest(
        BigDecimal requiredCollateralUsd,
        String borrowerId,
        boolean preserveLevel1Hqla
) {}
