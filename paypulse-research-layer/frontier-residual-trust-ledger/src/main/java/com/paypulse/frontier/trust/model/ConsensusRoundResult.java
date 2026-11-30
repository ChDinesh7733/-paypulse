package com.paypulse.frontier.trust.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Summary outcome of a single BFT consensus round.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsensusRoundResult implements Serializable {

    private boolean success;
    private long blockHeight;
    private BftBlock committedBlock;
    private double roundLatencyMs;
    private List<NodeId> participatingNodes;
    private int quorumSignaturesObtained;
    private boolean byzantineFaultEncountered;
    private String byzantineFaultSummary;
    private NodeId penalizedNodeId;
    private Double newTrustScore;
}
