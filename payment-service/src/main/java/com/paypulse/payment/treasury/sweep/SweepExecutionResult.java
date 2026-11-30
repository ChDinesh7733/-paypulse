package com.paypulse.payment.treasury.sweep;

import java.math.BigDecimal;
import java.time.Instant;

public record SweepExecutionResult(
    String sweepId,
    YieldInstrument instrument,
    SweepDirection direction,
    BigDecimal amount,
    BigDecimal previousOperatingCash,
    BigDecimal newOperatingCash,
    BigDecimal previousInstrumentBalance,
    BigDecimal newInstrumentBalance,
    BigDecimal resultingLcrPercent,
    BigDecimal dailyInterestDelta,
    String executionStatus,
    String settlementBatchRef,
    Instant timestamp
) {}
