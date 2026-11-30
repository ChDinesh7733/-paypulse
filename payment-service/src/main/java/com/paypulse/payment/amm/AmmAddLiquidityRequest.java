package com.paypulse.payment.amm;

import java.math.BigDecimal;

public record AmmAddLiquidityRequest(
    String poolId,
    BigDecimal amountX,
    BigDecimal amountY,
    String providerId
) {}
