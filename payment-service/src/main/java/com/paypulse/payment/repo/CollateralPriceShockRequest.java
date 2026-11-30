package com.paypulse.payment.repo;

import java.math.BigDecimal;

/**
 * Request payload to simulate market yield spikes or collateral price drops.
 */
public record CollateralPriceShockRequest(
        String isin,
        BigDecimal priceDropPercent
) {
}
