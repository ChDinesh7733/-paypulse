package com.paypulse.payment.pricing;

import java.math.BigDecimal;

public record MarketplaceSplitRequest(
    String merchantId,
    String subMerchantId,
    CardTier cardTier,
    BigDecimal grossAmountUsd,
    int platformCommissionBps,
    int rollingReserveBps
) {
    public MarketplaceSplitRequest {
        if (grossAmountUsd == null || grossAmountUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Gross transaction amount must be strictly positive");
        }
        if (platformCommissionBps < 0 || platformCommissionBps > 10000) {
            throw new IllegalArgumentException("Platform commission basis points must be between 0 and 10000");
        }
        if (rollingReserveBps < 0 || rollingReserveBps > 10000) {
            throw new IllegalArgumentException("Rolling reserve basis points must be between 0 and 10000");
        }
        if (merchantId == null || merchantId.isBlank()) {
            throw new IllegalArgumentException("Platform merchant ID is required");
        }
        if (subMerchantId == null || subMerchantId.isBlank()) {
            throw new IllegalArgumentException("Sub-merchant vendor ID is required");
        }
    }
}
