package com.paypulse.payment.amm;

import java.math.BigDecimal;
import java.time.Instant;

public record AmmSwapResult(
    String swapId,
    String poolId,
    String inputCurrency,
    String outputCurrency,
    BigDecimal amountIn,
    BigDecimal amountOut,
    BigDecimal feePaid,
    BigDecimal executionPrice,
    BigDecimal priceImpactPct,
    BigDecimal slippagePct,
    BigDecimal poolReserveXBefore,
    BigDecimal poolReserveYBefore,
    BigDecimal poolReserveXAfter,
    BigDecimal poolReserveYAfter,
    BigDecimal constantProductK,
    Instant executedAt
) {}
