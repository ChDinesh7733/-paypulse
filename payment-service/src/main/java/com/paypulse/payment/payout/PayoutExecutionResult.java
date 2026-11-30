package com.paypulse.payment.payout;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Result of executing a merchant payout across designated clearing rails.
 */
public record PayoutExecutionResult(
    String payoutId,
    String merchantId,
    BigDecimal grossAmount,
    BigDecimal netPayoutAmount,
    BigDecimal feeDeducted,
    BigDecimal reserveWithheld,
    PayoutRail rail,
    String networkReference,
    String isoResponseCode,
    long settlementLatencyMs,
    String batchHash,
    PayoutStatus status,
    Instant timestamp
) {}
