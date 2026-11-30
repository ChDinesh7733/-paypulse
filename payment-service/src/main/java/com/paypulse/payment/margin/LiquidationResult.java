package com.paypulse.payment.margin;

import java.math.BigDecimal;

/**
 * Record representing an automated sub-10ms liquidation bot execution.
 */
public record LiquidationResult(
        String liquidationId,
        String accountId,
        String positionId,
        String currencyPair,
        MarginPositionSide side,
        BigDecimal liquidatedUnits,
        BigDecimal liquidatedNotionalUsd,
        BigDecimal executionPrice,
        BigDecimal realizedLossUsd,
        BigDecimal penaltyFeeUsd,
        BigDecimal insuranceFundBalanceAfterUsd,
        double executionLatencyMs,
        MarginHealthStatus newHealthStatus,
        long timestampEpochMs
) {
}
