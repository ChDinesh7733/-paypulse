package com.paypulse.payment.compliance.bsa;

import java.math.BigDecimal;

/**
 * Underlying transaction itemized in a FinCEN BSA filing.
 */
public record BsaTransaction(
        String txId,
        String timestampIso,
        BigDecimal amountUsd,
        String originalCurrency,
        String destinationVpaOrIban,
        String paymentMethod, // WIRE, ACH, CASH_DEPOSIT, CRYPTO_RAMP
        String suspiciousCategory // STRUCTURING, UNUSUAL_RAPID_MOVEMENT, SANCTIONS_EVASION, CTR_AGGREGATION
) {}
