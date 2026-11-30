package com.paypulse.payment.compliance.bsa;

/**
 * Lifecycle states of a FinCEN BSA regulatory filing batch.
 */
public enum BsaFilingStatus {
    DETECTED,
    PENDING_REVIEW,
    PACKAGED_XML,
    TRANSMITTED,
    ACCEPTED,
    REJECTED
}
