package com.paypulse.payment.amm;

import java.math.BigDecimal;
import java.time.Instant;

public record AmmLiquidityPoolRecord(
    String poolId,
    String tokenX,
    String tokenY,
    BigDecimal reserveX,
    BigDecimal reserveY,
    BigDecimal constantProductK,
    BigDecimal totalLpTokens,
    BigDecimal baseFeeRate,
    BigDecimal dynamicFeeRate,
    BigDecimal totalVolume24h,
    BigDecimal totalFeesCollected24h,
    Instant createdAt,
    Instant lastUpdatedAt
) {
    public BigDecimal getSpotPriceXInY() {
        if (reserveX.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return reserveY.divide(reserveX, 6, java.math.RoundingMode.HALF_UP);
    }

    public BigDecimal getSpotPriceYInX() {
        if (reserveY.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return reserveX.divide(reserveY, 6, java.math.RoundingMode.HALF_UP);
    }
}
