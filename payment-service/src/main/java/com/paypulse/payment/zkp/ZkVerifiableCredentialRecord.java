package com.paypulse.payment.zkp;

/**
 * W3C Verifiable Credential record anchored to the PayPulse Merkle Identity Tree.
 * Contains cryptographic commitments and issuer signatures with zero unhashed PII.
 */
public record ZkVerifiableCredentialRecord(
        String credentialId,
        String didSubject,
        String subjectName,
        String issuerDid,
        String issuerName,
        ZkCredentialType credentialType,
        long issuanceEpochMs,
        long expirationEpochMs,
        String merkleCommitmentHash,
        String signatureHex,
        boolean isRevoked,
        String revocationReason
) {}
