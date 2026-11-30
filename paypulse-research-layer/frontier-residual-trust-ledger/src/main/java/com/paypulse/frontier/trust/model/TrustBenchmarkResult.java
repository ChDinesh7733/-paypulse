package com.paypulse.frontier.trust.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Honest, measured benchmark metrics across BFT consensus rounds.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustBenchmarkResult implements Serializable {

    private int totalRounds;
    private int successfulCommits;
    private int byzantineAttacksSurmounted;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
