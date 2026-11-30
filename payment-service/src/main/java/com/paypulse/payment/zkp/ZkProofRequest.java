package com.paypulse.payment.zkp;

import java.util.List;

/**
 * zk-SNARK Groth16 proof submission payload.
 * Proves that the Subject satisfies the claimed predicate without disclosing raw PII or secret witnesses.
 */
public record ZkProofRequest(
        String didSubject,
        String verifierDid,
        ZkCredentialType credentialType,
        String claimedPredicate,
        String proofPiA,
        String proofPiB,
        String proofPiC,
        String merkleRoot,
        String challengeNonce,
        List<String> publicSignals
) {}
