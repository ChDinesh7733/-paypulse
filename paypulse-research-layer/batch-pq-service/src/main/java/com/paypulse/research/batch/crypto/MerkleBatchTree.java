package com.paypulse.research.batch.crypto;

import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

@Component
public class MerkleBatchTree {

    public String computeLeafHash(String paymentId, String debtor, String creditor, BigDecimal amount, String rail) {
        String data = String.format("%s:%s:%s:%s:%s", paymentId, debtor, creditor, amount.toPlainString(), rail);
        return sha256(data);
    }

    public TreeBuildResult buildTree(List<String> leafHashes) {
        if (leafHashes == null || leafHashes.isEmpty()) {
            throw new IllegalArgumentException("Cannot build Merkle tree from empty leaves");
        }

        List<List<String>> levels = new ArrayList<>();
        levels.add(new ArrayList<>(leafHashes));

        List<String> currentLevel = levels.get(0);

        while (currentLevel.size() > 1) {
            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                String left = currentLevel.get(i);
                String right = (i + 1 < currentLevel.size()) ? currentLevel.get(i + 1) : left; // Duplicate if odd
                String parent = sha256(left + right);
                nextLevel.add(parent);
            }
            levels.add(nextLevel);
            currentLevel = nextLevel;
        }

        String root = levels.get(levels.size() - 1).get(0);
        return new TreeBuildResult(root, levels);
    }

    public MerkleInclusionProof generateInclusionProof(
            String paymentId,
            int leafIndex,
            List<List<String>> levels,
            String expectedRoot
    ) {
        if (leafIndex < 0 || leafIndex >= levels.get(0).size()) {
            throw new IllegalArgumentException("Invalid leaf index for proof: " + leafIndex);
        }

        List<MerkleInclusionProof.ProofStep> steps = new ArrayList<>();
        int currentIndex = leafIndex;

        for (int l = 0; l < levels.size() - 1; l++) {
            List<String> level = levels.get(l);
            boolean isLeft = (currentIndex % 2 == 0);
            int siblingIndex = isLeft ? currentIndex + 1 : currentIndex - 1;

            if (siblingIndex >= level.size()) {
                siblingIndex = currentIndex; // Sibling was self due to odd duplication
            }

            String siblingHash = level.get(siblingIndex);
            steps.add(MerkleInclusionProof.ProofStep.builder()
                    .siblingHash(siblingHash)
                    .direction(isLeft ? MerkleInclusionProof.Direction.RIGHT : MerkleInclusionProof.Direction.LEFT)
                    .build());

            currentIndex /= 2;
        }

        return MerkleInclusionProof.builder()
                .paymentId(paymentId)
                .leafIndex(leafIndex)
                .leafHash(levels.get(0).get(leafIndex))
                .merkleRoot(expectedRoot)
                .auditPath(steps)
                .build();
    }

    public boolean verifyInclusionProof(String computedLeafHash, MerkleInclusionProof proof) {
        if (computedLeafHash == null || proof == null || proof.getAuditPath() == null) {
            return false;
        }

        String current = computedLeafHash.toLowerCase();

        for (MerkleInclusionProof.ProofStep step : proof.getAuditPath()) {
            String sibling = step.getSiblingHash().toLowerCase();
            if (step.getDirection() == MerkleInclusionProof.Direction.RIGHT) {
                // Sibling is on the right -> parent = H(current || sibling)
                current = sha256(current + sibling);
            } else {
                // Sibling is on the left -> parent = H(sibling || current)
                current = sha256(sibling + current);
            }
        }

        return current.equalsIgnoreCase(proof.getMerkleRoot());
    }

    public String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return Hex.toHexString(hash).toLowerCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public record TreeBuildResult(String merkleRoot, List<List<String>> levels) {}
}
