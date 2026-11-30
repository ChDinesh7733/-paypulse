package com.paypulse.payment.openbanking;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Normalized and AI-enriched bank statement transaction.
 */
public record EnrichedTransaction(
    String transactionId,
    String accountId,
    String rawStatementLine,
    String cleanMerchantName,
    String merchantCategory,
    String mcc,
    BigDecimal amount,
    String currency,
    double enrichmentConfidence,
    String logoIcon,
    Instant timestamp
) {}
