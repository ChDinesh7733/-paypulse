package com.paypulse.payment.carbon;

import java.math.BigDecimal;

/**
 * Real-time emission estimate record for an ingress payment transaction.
 */
public record TransactionEmissionEstimate(
        String transactionId,
        BigDecimal amountUsd,
        String mccCode,
        String mccCategory,
        GhgScopeType ghgScope,
        BigDecimal carbonGrams,
        BigDecimal carbonTonnes,
        BigDecimal offsetCostUsd,
        BigDecimal emissionFactorGramsPerUsd
) {}
