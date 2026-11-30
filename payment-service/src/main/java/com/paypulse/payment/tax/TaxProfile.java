package com.paypulse.payment.tax;

import java.math.BigDecimal;
import java.time.Instant;

public record TaxProfile(
    String merchantId,
    String legalEntityName,
    String dbaName,
    String tinMasked,
    TaxJurisdiction jurisdiction,
    TinVerificationStatus verificationStatus,
    BigDecimal annualGrossVolume,
    int annualTransactionCount,
    BigDecimal ytdTaxWithheld,
    BigDecimal effectiveWithholdingRateBps,
    boolean reportingThresholdBreached,
    Instant lastVerificationTimestamp
) {}
