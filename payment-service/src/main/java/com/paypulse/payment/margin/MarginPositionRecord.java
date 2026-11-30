package com.paypulse.payment.margin;

import java.math.BigDecimal;

/**
 * Record representing an active or closed leveraged margin position.
 */
public record MarginPositionRecord(
        String positionId,
        String accountId,
        String currencyPair,
        MarginPositionSide side,
        BigDecimal units,
        BigDecimal entryPrice,
        BigDecimal markPrice,
        BigDecimal leverage,
        BigDecimal notionalUsd,
        BigDecimal unrealizedPnlUsd,
        BigDecimal initialMarginUsd,
        BigDecimal maintenanceMarginUsd,
        BigDecimal liquidationPrice,
        String status,
        long openedAtEpochMs,
        long updatedAtEpochMs
) {
}
