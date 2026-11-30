package com.paypulse.payment.amm;

import java.math.BigDecimal;

public record AmmAddLiquidityResult(
    String poolId,
    BigDecimal amountXAdded,
    BigDecimal amountYAdded,
    BigDecimal lpTokensMinted,
    BigDecimal newTotalLpTokens,
    BigDecimal shareOfPoolPct
) {}
