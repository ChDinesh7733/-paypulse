package com.paypulse.payment.margin;

import java.math.BigDecimal;

/**
 * Request payload to initiate a new leveraged margin position.
 */
public record OpenPositionRequest(
        String accountId,
        String currencyPair,
        MarginPositionSide side,
        BigDecimal collateralUsd,
        BigDecimal leverage
) {
}
