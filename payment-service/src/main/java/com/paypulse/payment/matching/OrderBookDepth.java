package com.paypulse.payment.matching;

import java.math.BigDecimal;
import java.util.List;

/**
 * Snapshot of the L2 Order Book Depth with metrics.
 */
public record OrderBookDepth(
        String symbol,
        List<OrderBookLevel> bids,
        List<OrderBookLevel> asks,
        BigDecimal spread,
        BigDecimal spreadBps,
        BigDecimal midPrice,
        BigDecimal vwap,
        BigDecimal lastTradedPrice,
        long totalOrders,
        long totalTrades,
        long averageLatencyMicros
) {}
