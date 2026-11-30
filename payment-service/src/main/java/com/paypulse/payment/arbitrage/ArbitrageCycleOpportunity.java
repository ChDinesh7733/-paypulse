package com.paypulse.payment.arbitrage;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Arbitrage opportunity discovered via Bellman-Ford negative weight cycle detection.
 */
public record ArbitrageCycleOpportunity(
    String cycleId,
    List<String> path,
    double grossMultiplier,
    double netProfitBps,
    BigDecimal estimatedProfitUsd,
    BigDecimal recommendedTradeVolumeUsd,
    Instant timestamp
) {}
