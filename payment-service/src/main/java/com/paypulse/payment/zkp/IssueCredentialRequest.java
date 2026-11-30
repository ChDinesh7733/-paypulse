package com.paypulse.payment.zkp;

/**
 * Request payload to issue a new Verifiable Credential into the Merkle identity tree.
 */
public record IssueCredentialRequest(
        String didSubject,
        String subjectName,
        String issuerDid,
        ZkCredentialType credentialType,
        int validityDays,
        String attributeSecret
) {}
