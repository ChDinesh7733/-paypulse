package com.paypulse.research.batch;

import com.paypulse.research.batch.crypto.MerkleBatchTree;
import com.paypulse.research.batch.crypto.MerkleInclusionProof;
import com.paypulse.research.batch.crypto.PostQuantumSignerEngine;
import org.bouncycastle.util.encoders.Hex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Test 3: Signature Amortization Economics (100 Payments -> 99% Bandwidth Reduction)")
class SignatureAmortizationEconomyTest {

    private final PostQuantumSignerEngine pqEngine = new PostQuantumSignerEngine();
    private final MerkleBatchTree merkleTree = new MerkleBatchTree();

    @Test
    @DisplayName("Should prove 99.0% cryptographic bandwidth savings when amortizing ML-DSA-65 over 100 payments")
    void shouldProveAmortizationMathOver100Payments() {
        int paymentCount = 100;
        int rawPqSignatureBytes = 3309;

        // Individual signing cost
        long classicalByteCost = (long) paymentCount * rawPqSignatureBytes; // 330,900 bytes (~330.9 KB)
        assertEquals(330_900L, classicalByteCost);

        // Build 100 payment leaves
        List<String> leaves = new ArrayList<>(paymentCount);
        for (int i = 0; i < paymentCount; i++) {
            leaves.add(merkleTree.computeLeafHash(
                    "TX-" + i,
                    "USER-DEBT-" + i,
                    "USER-CRED-" + i,
                    BigDecimal.valueOf(10 + i),
                    "FEDNOW"
            ));
        }

        // Aggregate into single Merkle tree
        MerkleBatchTree.TreeBuildResult tree = merkleTree.buildTree(leaves);
        assertEquals(64, tree.merkleRoot().length());

        // Single ML-DSA-65 Post-Quantum Signature over the root
        PostQuantumSignerEngine.PqKeyPair authorityKey = pqEngine.generateKeyPair();
        byte[] rootBytes = Hex.decode(tree.merkleRoot());
        String batchSignatureHex = pqEngine.sign(authorityKey.privateKeyHex(), rootBytes);

        int actualSignatureBytes = Hex.decode(batchSignatureHex).length;
        assertEquals(3309, actualSignatureBytes);

        // Calculate Amortization
        double amortizedBytesPerPayment = (double) actualSignatureBytes / paymentCount;
        assertEquals(33.09, amortizedBytesPerPayment, 0.001);

        double savingsPercentage = ((double) (classicalByteCost - actualSignatureBytes) / classicalByteCost) * 100.0;
        assertEquals(99.0, savingsPercentage, 0.01);

        // Verification efficiency:
        // Verifying 1 payment requires only 1 ML-DSA-65 verification + 7 SHA-256 hashes (ceil(log2(100)) = 7),
        // NOT 100 lattice signature verifications!
        int targetIdx = 42;
        MerkleInclusionProof proof = merkleTree.generateInclusionProof("TX-42", targetIdx, tree.levels(), tree.merkleRoot());
        assertEquals(7, proof.getAuditPath().size());

        boolean leafValid = merkleTree.verifyInclusionProof(leaves.get(targetIdx), proof);
        boolean rootSigValid = pqEngine.verifySignature(authorityKey.publicKeyHex(), rootBytes, batchSignatureHex);

        assertTrue(leafValid && rootSigValid, "Settlement verification succeeded with 99% bandwidth savings");
    }
}
