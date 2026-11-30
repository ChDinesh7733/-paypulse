package com.paypulse.payment.seclending;

import java.math.BigDecimal;

/**
 * Allocated collateral slice from the Cheapest-to-Deliver optimizer.
 */
public record CollateralPledgeAllocation(
        SecuritiesCollateralType collateralType,
        BigDecimal faceValueUsd,
        BigDecimal haircutPercent,
        BigDecimal effectiveValueUsd,
        int opportunityCostBps
) {}
