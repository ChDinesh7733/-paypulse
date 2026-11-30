package com.paypulse.payment.openbanking;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Aggregated deposit or treasury account linked through FDX protocol.
 */
public record LinkedAccount(
    String accountId,
    String institutionId,
    String accountName,
    String accountNumberMasked,
    String accountType,
    String currency,
    BigDecimal availableBalance,
    BigDecimal currentBalance,
    Instant lastRefreshedAt
) {}
