package com.paypulse.payment.simm;

import java.math.BigDecimal;

/**
 * Request payload for booking a new synthetic prime brokerage position.
 */
public record OpenSyntheticPositionRequest(
        String positionId,
        String accountId,
        SyntheticContractType contractType,
        SimmAssetClass assetClass,
        String underlyingTicker,
        String direction,
        BigDecimal notionalUsd,
        BigDecimal entryPrice
) {}
