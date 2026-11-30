package com.paypulse.payment.amm;

import java.math.BigDecimal;

public record AmmSwapRequest(
    String poolId,
    String inputCurrency,
    String outputCurrency,
    BigDecimal amountIn,
    BigDecimal minAmountOut,
    long deadlineEpochMs,
    String traderId
) {}
