package com.paypulse.frontier.tla.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;

/**
 * Result of TLC-style exhaustive model checking over the state space of the hold lifecycle.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StateSpaceExplorationResult implements Serializable {

    private int totalStatesExplored;
    private int distinctStatesCount;
    private int maxDepthReached;
    private int transitionsEvaluated;
    private int invariantViolationsCount;
    private List<String> invariantsVerified;
    private double explorationDurationMs;
    private boolean provedSafe;
    private Instant evaluatedAt;
    private String formalProofSummary;
}
