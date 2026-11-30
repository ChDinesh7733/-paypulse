package com.paypulse.payment.zkp;

/**
 * Result returned by the ZKP Verification Engine.
 * Verifies regulatory predicate compliance while guaranteeing zero personal data disclosure.
 */
public record ZkProofVerificationResult(
        String proofId,
        String didSubject,
        String verifierDid,
        ZkCredentialType credentialType,
        String verifiedPredicate,
        ZkProofVerificationStatus status,
        boolean isValid,
        boolean piiDisclosed,
        long computationTimeMs,
        String merkleRootUsed,
        long verificationTimestamp,
        String verificationReceiptHash
) {}
