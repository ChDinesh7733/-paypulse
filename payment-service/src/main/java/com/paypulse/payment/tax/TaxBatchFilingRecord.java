package com.paypulse.payment.tax;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TaxBatchFilingRecord(
    String filingId,
    TaxJurisdiction jurisdiction,
    int taxYear,
    int totalPayeesCount,
    BigDecimal totalGrossReported,
    BigDecimal totalFederalTaxWithheld,
    String transmitterControlCode,
    String publication1220BatchText,
    String sha256BatchChecksum,
    String filingStatus,
    Instant generatedAt
) {}
