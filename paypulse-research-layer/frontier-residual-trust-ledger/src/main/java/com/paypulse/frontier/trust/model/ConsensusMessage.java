package com.paypulse.frontier.trust.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Signed consensus envelope passed across participant nodes during BFT rounds.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsensusMessage implements Serializable {

    private String messageId;
    private NodeId senderNodeId;
    private ConsensusPhase phase;
    private long blockHeight;
    private long round;
    private String proposalDigest;
    private VectorClock vectorClock;
    private String signature;

    @Builder.Default
    private Instant timestamp = Instant.now();
}
