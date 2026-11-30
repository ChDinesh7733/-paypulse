package com.paypulse.frontier.mesh.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MpcThresholdSignature {
    private String sessionId;
    private String messageDigest;
    private List<Integer> participatingIndices; // e.g. [1, 2] for 2-of-3
    private String aggregatedSignatureHex;
    private boolean thresholdSatisfied;
    private String thresholdScheme;             // "Shamir-FROST 2-of-3"
    private long executionTimestamp;
}
