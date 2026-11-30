package com.paypulse.payment.arbitrage;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Result of executing an atomic multi-leg triangular FX arbitrage trade.
 */
public record TriangularExecutionResult(
    String executionId,
    List<String> cyclePath,
    BigDecimal initialCapitalUsd,
    BigDecimal finalCapitalUsd,
    BigDecimal netArbitrageProfitUsd,
    double netGainBps,
    List<String> legsExecuted,
    String atomicBatchHash,
    long executionLatencyMs,
    Instant timestamp
) {}
