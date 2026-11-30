package com.paypulse.payment.repo;

import java.math.BigDecimal;

/**
 * Record representing an individual collateral instrument pledged to the Tri-Party Custody account.
 */
public record PledgedCollateralItem(
        String isin,
        String securityName,
        CollateralSecurityType securityType,
        BigDecimal nominalUnits,
        BigDecimal marketPrice,
        BigDecimal haircutPercent,
        BigDecimal marketValueUsd,
        BigDecimal collateralValueAfterHaircutUsd
) {
}
