package com.paypulse.frontier.tla.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Honest, measured latency percentiles for machine-checked hold state transitions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldBenchmarkResult implements Serializable {

    private int totalTransitions;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
