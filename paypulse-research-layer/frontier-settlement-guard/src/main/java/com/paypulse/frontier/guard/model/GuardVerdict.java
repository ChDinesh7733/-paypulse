package com.paypulse.frontier.guard.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Formal verification verdict returned by the Settlement Guard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuardVerdict {
    private String transactionId;
    private ProofStatus proofStatus;
    private boolean isAllowedToCommit;
    private double solverLatencyMs;
    private List<InvariantType> invariantsChecked;
    private Counterexample counterexample;
    private String smtLibFormula;
    private String solverEngine;
    private boolean isRealSolver;

    @Builder.Default
    private Instant verifiedAt = Instant.now();
}
