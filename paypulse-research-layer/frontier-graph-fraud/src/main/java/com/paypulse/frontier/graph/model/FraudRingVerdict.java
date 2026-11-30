package com.paypulse.frontier.graph.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Output of in-stream graph analysis on an incoming payment event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudRingVerdict implements Serializable {

    private String transactionId;
    private boolean ringDetected;
    private double riskScore;
    private RingSeverity severity;
    private RecommendedAction action;
    private DetectedCycle detectedCycle;
    private double evaluationLatencyMs;
    private Instant evaluatedAt;

    public enum RingSeverity {
        NORMAL,
        SUSPICIOUS,
        HIGH_RISK,
        CRITICAL
    }

    public enum RecommendedAction {
        ALLOW,
        ALERT_COMPLIANCE,
        QUARANTINE_PAYMENT
    }
}
