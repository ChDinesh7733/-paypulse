package com.paypulse.frontier.guard.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Honest, measured benchmark metrics across synthetic proof runs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BenchmarkResult {
    private int totalRuns;
    private int provenUnsatCount;
    private int violatedSatCount;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private String solverEngine;
    private boolean isRealSolver;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
