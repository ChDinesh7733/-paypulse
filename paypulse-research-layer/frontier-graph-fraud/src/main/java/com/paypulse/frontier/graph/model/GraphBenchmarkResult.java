package com.paypulse.frontier.graph.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Honest, measured benchmark metrics across in-stream graph evaluations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GraphBenchmarkResult implements Serializable {

    private int totalEventsProcessed;
    private int ringsDetected;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
