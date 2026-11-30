package com.paypulse.payment.tax;

import java.math.BigDecimal;
import java.time.Instant;

public record TaxWithholdingResult(
    String clearanceId,
    String merchantId,
    String legalEntityName,
    TaxJurisdiction jurisdiction,
    TinVerificationStatus verificationStatus,
    BigDecimal grossAmount,
    BigDecimal platformFee,
    BigDecimal withholdingRatePercent,
    BigDecimal taxWithheld,
    BigDecimal netDisbursed,
    String escrowSubLedgerAccount,
    String publication1220RecordB,
    boolean backupWithholdingApplied,
    Instant timestamp
) {}
