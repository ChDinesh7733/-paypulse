package com.paypulse.payment.matching;

import java.math.BigDecimal;

/**
 * Aggregated price level in the L2 order book depth ladder.
 */
public record OrderBookLevel(
        BigDecimal price,
        BigDecimal quantity,
        int orderCount,
        BigDecimal cumulativeVolume
) {}
