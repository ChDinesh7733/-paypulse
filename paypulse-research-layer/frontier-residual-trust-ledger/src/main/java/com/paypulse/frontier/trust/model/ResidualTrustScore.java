package com.paypulse.frontier.trust.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Dynamic trust representation for a consortium node.
 * Degrades upon protocol deviation (equivocation, silence, corruption) and recovers over time.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResidualTrustScore implements Serializable {

    private NodeId nodeId;
    private double trustScore;
    private int successfulCommits;
    private int byzantineFaultsDetected;
    private NodeStatus status;
    private Instant lastPenalizedAt;
    private Instant lastUpdated;

    public enum NodeStatus {
        ACTIVE,
        DEGRADED,
        SLASHED_QUARANTINE
    }
}
