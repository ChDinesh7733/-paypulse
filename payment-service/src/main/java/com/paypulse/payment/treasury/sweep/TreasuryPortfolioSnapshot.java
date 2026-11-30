package com.paypulse.payment.treasury.sweep;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record TreasuryPortfolioSnapshot(
    BigDecimal totalTreasuryCapital,
    BigDecimal operatingCashBalance,
    BigDecimal targetOperatingBuffer,
    BigDecimal surplusOperatingCash,
    Map<YieldInstrument, BigDecimal> instrumentAllocations,
    BigDecimal totalYieldAssets,
    BigDecimal weightedAverageYieldBps,
    BigDecimal projectedDailyInterest,
    BigDecimal projectedAnnualInterest,
    BigDecimal baselIiiLcrPercent,
    boolean lcrCompliant,
    Instant timestamp
) {}
