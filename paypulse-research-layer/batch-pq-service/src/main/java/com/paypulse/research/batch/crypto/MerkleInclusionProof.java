package com.paypulse.research.batch.crypto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Merkle Inclusion Proof representation.
 * Allows O(log2 N) verification that a payment is included in a signed batch root.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MerkleInclusionProof {
    private String paymentId;
    private int leafIndex;
    private String leafHash;
    private String merkleRoot;
    private List<ProofStep> auditPath;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProofStep {
        private String siblingHash;
        private Direction direction; // LEFT or RIGHT
    }

    public enum Direction {
        LEFT,
        RIGHT
    }
}
