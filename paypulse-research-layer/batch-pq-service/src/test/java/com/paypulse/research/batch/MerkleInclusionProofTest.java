package com.paypulse.research.batch;

import com.paypulse.research.batch.crypto.MerkleBatchTree;
import com.paypulse.research.batch.crypto.MerkleInclusionProof;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Test 2: Merkle Tree Construction & Inclusion Proof Verification")
class MerkleInclusionProofTest {

    private final MerkleBatchTree merkleTree = new MerkleBatchTree();

    @Test
    @DisplayName("Should build 16-leaf Merkle tree and verify valid inclusion proof for leaf 7")
    void shouldBuildTreeAndVerifyInclusionProof() {
        List<String> leaves = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            leaves.add(merkleTree.computeLeafHash(
                    "PAY-" + i,
                    "DEBTOR-" + i,
                    "CREDITOR-" + i,
                    new BigDecimal("100." + i),
                    "FEDNOW"
            ));
        }

        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leaves);
        assertNotNull(tree.merkleRoot());
        assertEquals(64, tree.merkleRoot().length()); // 256-bit hex
        assertEquals(5, tree.levels().size()); // 16 -> 8 -> 4 -> 2 -> 1 (5 levels)

        // Generate proof for leaf 7
        int targetIndex = 7;
        String targetLeafHash = leaves.get(targetIndex);
        MerkleInclusionProof proof = merkleTree.generateInclusionProof("PAY-7", targetIndex, tree.levels(), tree.merkleRoot());

        assertNotNull(proof);
        assertEquals(4, proof.getAuditPath().size()); // log2(16) = 4 steps

        // Verify Proof
        boolean isValid = merkleTree.verifyInclusionProof(targetLeafHash, proof);
        assertTrue(isValid, "Legitimate leaf with valid audit path must verify against Merkle root");
    }

    @Test
    @DisplayName("Should reject inclusion proof if payment amount or recipient is altered")
    void shouldRejectProofWhenPaymentDataIsTampered() {
        List<String> leaves = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            leaves.add(merkleTree.computeLeafHash(
                    "PAY-" + i,
                    "DEBTOR-" + i,
                    "CREDITOR-" + i,
                    new BigDecimal("50.00"),
                    "ACH"
            ));
        }

        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leaves);
        MerkleInclusionProof proof = merkleTree.generateInclusionProof("PAY-3", 3, tree.levels(), tree.merkleRoot());

        // Attacker attempts to claim amount was $5000.00 instead of $50.00
        String forgedLeafHash = merkleTree.computeLeafHash(
                "PAY-3",
                "DEBTOR-3",
                "CREDITOR-3",
                new BigDecimal("5000.00"), // Tampered amount
                "ACH"
        );

        boolean isValid = merkleTree.verifyInclusionProof(forgedLeafHash, proof);
        assertFalse(isValid, "Forged payment leaf hash must fail verification against Merkle root");
    }

    @Test
    @DisplayName("Should correctly handle odd number of leaves with duplicate padding")
    void shouldHandleOddLeafCountGracefully() {
        List<String> leaves = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            leaves.add(merkleTree.computeLeafHash("PAY-" + i, "ACC-A", "ACC-B", BigDecimal.TEN, "INTERNAL_BOOK"));
        }

        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leaves);
        assertNotNull(tree.merkleRoot());

        // Verify inclusion for the last leaf (index 6, which got paired with itself)
        MerkleInclusionProof proof = merkleTree.generateInclusionProof("PAY-6", 6, tree.levels(), tree.merkleRoot());
        boolean isValid = merkleTree.verifyInclusionProof(leaves.get(6), proof);
        assertTrue(isValid, "Last leaf of odd-length batch must verify correctly");
    }
}
