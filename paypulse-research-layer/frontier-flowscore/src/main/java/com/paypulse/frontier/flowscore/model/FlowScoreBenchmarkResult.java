package com.paypulse.frontier.flowscore.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Measured empirical benchmarking telemetry for stream feature extraction and credit scoring.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowScoreBenchmarkResult implements Serializable {

    private int totalProfilesEvaluated;
    private int totalTransactionsProcessed;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
