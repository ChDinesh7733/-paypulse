package com.paypulse.payment.seclending;

import java.math.BigDecimal;
import java.util.List;

/**
 * Result of Cheapest-to-Deliver collateral optimization.
 */
public record CollateralOptimizationResult(
        BigDecimal requiredCollateralUsd,
        BigDecimal totalEffectiveCollateralUsd,
        BigDecimal weightedOpportunityCostBps,
        BigDecimal level1HqlaPreservedUsd,
        List<CollateralPledgeAllocation> allocations,
        String optimizerStatus,
        String strategyRecommendation
) {}
