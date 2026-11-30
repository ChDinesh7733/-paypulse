package com.paypulse.payment.payout;

/**
 * Operational status of a merchant payout disbursement.
 */
public enum PayoutStatus {
    INITIATED,
    PROCESSING,
    SETTLED,
    FAILED_INSUFFICIENT_FUNDS
}
