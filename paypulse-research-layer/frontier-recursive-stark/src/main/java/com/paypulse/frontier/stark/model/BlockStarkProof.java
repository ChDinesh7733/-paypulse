package com.paypulse.frontier.stark.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlockStarkProof {
    private String blockProofId;
    private List<String> aggregatedTier1ProofIds;
    private int totalAggregatedTransactions;
    private String recursivePolynomialDigest;
    private String idempotencyChainRoot;
    private String pqcAlgorithm; // "ML-DSA-65" (NIST FIPS 204)
    private String pqcSignatureHex;
    private String pqcPublicKeyHex;
    private boolean verified;
    private long executionTimeMicros;
    private long timestamp;
}
