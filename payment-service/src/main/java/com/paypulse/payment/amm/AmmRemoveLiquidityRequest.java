package com.paypulse.payment.amm;

import java.math.BigDecimal;

public record AmmRemoveLiquidityRequest(
    String poolId,
    BigDecimal lpTokensToBurn,
    String providerId
) {}
