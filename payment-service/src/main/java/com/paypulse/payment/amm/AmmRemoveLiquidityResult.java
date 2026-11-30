package com.paypulse.payment.amm;

import java.math.BigDecimal;

public record AmmRemoveLiquidityResult(
    String poolId,
    BigDecimal amountXReturned,
    BigDecimal amountYReturned,
    BigDecimal lpTokensBurned,
    BigDecimal remainingLpTokens
) {}
