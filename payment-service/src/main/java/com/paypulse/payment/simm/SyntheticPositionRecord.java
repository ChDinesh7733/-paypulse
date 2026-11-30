package com.paypulse.payment.simm;

import java.math.BigDecimal;

/**
 * Prime brokerage synthetic cross-asset position record.
 */
public record SyntheticPositionRecord(
        String positionId,
        String accountId,
        String accountName,
        SyntheticContractType contractType,
        SimmAssetClass assetClass,
        String underlyingTicker,
        String direction, // "LONG" or "SHORT"
        BigDecimal notionalUsd,
        BigDecimal entryPrice,
        BigDecimal currentPrice,
        BigDecimal unrealizedPnlUsd,
        BigDecimal deltaSensitivityUsd,
        BigDecimal vegaSensitivityUsd
) {}
