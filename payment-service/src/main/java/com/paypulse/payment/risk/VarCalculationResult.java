package com.paypulse.payment.risk;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Result record containing multi-model Value-at-Risk, Expected Shortfall (CVaR), and Basel III liquidity ratios.
 */
public record VarCalculationResult(
    String calculationId,
    BigDecimal portfolioValueUsd,
    BigDecimal parametricVar95Usd,
    BigDecimal parametricVar99Usd,
    BigDecimal historicalVar99Usd,
    BigDecimal monteCarloVar99Usd,
    BigDecimal expectedShortfallCvar99Usd,
    int monteCarloPathCount,
    BigDecimal lcrPercent,
    BigDecimal nsfrPercent,
    boolean isLcrCompliant,
    StressScenario scenario,
    List<Double> simulatedPnlDistributionSample, // 100 sample data points for frontend distribution curve
    Instant timestamp
) {}
