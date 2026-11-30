package com.paypulse.research.atomic.crypto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Groth16 zk-SNARK Proof Artifacts.
 * 
 * Represents proof elements:
 * pi = (A in G1, B in G2, C in G1)
 * along with public inputs vector X = [x1, x2].
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProofArtifacts {
    private String pointAHex;
    private String pointBHex;
    private String pointCHex;
    private List<String> publicInputs;
    private String verifyingKeyHex;

    /**
     * Serializes proof into standard hex-colon format: A_HEX:B_HEX:C_HEX
     */
    public String toProofString() {
        return pointAHex + ":" + pointBHex + ":" + pointCHex;
    }

    public static ProofArtifacts fromProofString(String proofString) {
        if (proofString == null || !proofString.contains(":")) {
            throw new IllegalArgumentException("Invalid proof format. Expected 'A_HEX:B_HEX:C_HEX'");
        }
        String[] parts = proofString.split(":");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed Groth16 proof: Expected 3 curve points (A, B, C)");
        }
        return ProofArtifacts.builder()
                .pointAHex(parts[0].trim())
                .pointBHex(parts[1].trim())
                .pointCHex(parts[2].trim())
                .build();
    }
}
