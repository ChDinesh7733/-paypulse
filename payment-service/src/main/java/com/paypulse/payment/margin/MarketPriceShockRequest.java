package com.paypulse.payment.margin;

import java.math.BigDecimal;

/**
 * Request payload to simulate market volatility or flash crashes.
 */
public record MarketPriceShockRequest(
        String currencyPair,
        BigDecimal shockPercent
) {
}
