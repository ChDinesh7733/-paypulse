package com.paypulse.payment.arbitrage;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Directed foreign exchange rate quote with trading fee and market liquidity.
 */
public record FxQuote(
    String baseCurrency,
    String quoteCurrency,
    BigDecimal rate,
    double feeBps,
    BigDecimal liquidityDepthUsd,
    Instant timestamp
) {}
