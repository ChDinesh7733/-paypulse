package com.paypulse.payment.pricing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record MarketplaceSplitSettlement(
    String splitSettlementId,
    String merchantId,
    String subMerchantId,
    BigDecimal grossAmountUsd,
    InterchangePricingQuote pricingQuote,
    BigDecimal platformCommissionUsd,
    BigDecimal rollingReserveWithheldUsd,
    BigDecimal netSubMerchantPayoutUsd,
    BigDecimal clearingEscrowUsd,
    Map<String, BigDecimal> ledgerEntriesSummary,
    Instant timestamp
) {}
