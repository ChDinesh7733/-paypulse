package com.paypulse.common.enums;

/**
 * State machine stages for payments and settlement lifecycle.
 */
public enum PaymentStatus {
    PENDING,
    AUTHORIZED,
    PROCESSING,
    COMPLETED,
    FAILED,
    COMPENSATING,
    COMPENSATED,
    REFUNDED
}
