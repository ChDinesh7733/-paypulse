package com.paypulse.payment.treasury.sweep;

import java.math.BigDecimal;

public record SweepExecutionRequest(
    YieldInstrument instrument,
    SweepDirection direction,
    BigDecimal amount,
    String rationale
) {}
