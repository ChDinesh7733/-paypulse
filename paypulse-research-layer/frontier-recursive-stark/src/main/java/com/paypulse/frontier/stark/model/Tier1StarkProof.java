package com.paypulse.frontier.stark.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tier1StarkProof {
    private String proofId;
    private String batchId;
    private int transactionCount;
    private String polynomialCommitment;
    private String merkleRootDigest;
    private String idempotencyChainHash;
    private long executionTimeMicros;
    private long timestamp;
}
