package com.paypulse.payment.openbanking;

/**
 * Lifecycle status of an Open Banking customer consent grant.
 */
public enum ConsentStatus {
    AUTHORIZED,
    PENDING_BIOMETRIC,
    EXPIRED,
    REVOKED
}
