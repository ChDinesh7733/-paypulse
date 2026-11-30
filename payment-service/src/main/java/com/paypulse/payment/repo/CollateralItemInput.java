package com.paypulse.payment.repo;

import java.math.BigDecimal;

/**
 * Input specification for collateral items during trade booking.
 */
public record CollateralItemInput(
        String isin,
        String securityName,
        CollateralSecurityType securityType,
        BigDecimal nominalUnits,
        BigDecimal marketPrice
) {
}
