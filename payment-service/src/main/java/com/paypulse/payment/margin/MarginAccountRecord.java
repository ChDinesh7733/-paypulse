package com.paypulse.payment.margin;

import java.math.BigDecimal;

/**
 * Record representing the institutional margin portfolio state for an account.
 */
public record MarginAccountRecord(
        String accountId,
        String accountName,
        BigDecimal cashBalanceUsd,
        BigDecimal unrealizedPnlUsd,
        BigDecimal equityUsd,
        BigDecimal totalInitialMarginUsd,
        BigDecimal totalMaintenanceMarginUsd,
        BigDecimal freeMarginUsd,
        BigDecimal marginHealthRatio,
        MarginHealthStatus healthStatus,
        int openPositionsCount,
        long lastEvaluatedEpochMs
) {
}
