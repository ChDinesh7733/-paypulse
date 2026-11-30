package com.paypulse.frontier.trust.model;

/**
 * Classical 3-phase Practical Byzantine Fault Tolerance (PBFT) states.
 */
public enum ConsensusPhase {
    PRE_PREPARE,
    PREPARE,
    COMMIT,
    COMMITTED,
    FAILED_BYZANTINE_DEADLOCK
}
