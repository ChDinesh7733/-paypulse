package com.paypulse.frontier.mesh.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigInteger;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MpcKeyShare {
    private String nodeId;
    private int participantIndex;        // 1, 2, or 3
    private BigInteger polynomialShare;  // f(x_i) mod q
    private int threshold;               // 2
    private int totalParticipants;       // 3
    private String verificationCommitment;
}
