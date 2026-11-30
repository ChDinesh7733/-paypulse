package com.paypulse.payment.zkp;

/**
 * Outcome status codes for ZK-SNARK proof verification.
 */
public enum ZkProofVerificationStatus {
    VERIFIED,
    REJECTED_TAMPERED_PROOF,
    REJECTED_REVOKED,
    REJECTED_EXPIRED,
    REJECTED_UNAUTHORIZED_ISSUER,
    REJECTED_PREDICATE_UNMET,
    REJECTED_REPLAY_DETECTED
}
