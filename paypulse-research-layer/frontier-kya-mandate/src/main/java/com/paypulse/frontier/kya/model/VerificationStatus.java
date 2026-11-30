package com.paypulse.frontier.kya.model;

/**
 * Outcome classifications for KYA cryptographic mandate provenance checks.
 */
public enum VerificationStatus {
    AUTHORIZED,
    REJECTED_ATTENUATION_BREACH,
    REJECTED_EXPIRED,
    REJECTED_REVOKED,
    REJECTED_SIGNATURE_INVALID,
    REJECTED_DEPTH_EXCEEDED,
    REJECTED_MCC_DISALLOWED,
    REJECTED_AMOUNT_EXCEEDED
}
