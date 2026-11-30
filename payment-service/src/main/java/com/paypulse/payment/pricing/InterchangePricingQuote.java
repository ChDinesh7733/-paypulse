package com.paypulse.payment.pricing;

import java.math.BigDecimal;
import java.time.Instant;

public record InterchangePricingQuote(
    String quoteId,
    BigDecimal grossAmountUsd,
    CardTier cardTier,
    boolean isDurbinRegulated,
    BigDecimal interchangeFeeUsd,
    BigDecimal schemeAssessmentFeeUsd,
    BigDecimal processorMarkupUsd,
    BigDecimal totalAcquiringCostUsd,
    BigDecimal effectiveRatePercent,
    BigDecimal blendedFlatComparisonCostUsd,
    BigDecimal costSavingsUsd,
    Instant timestamp
) {}
