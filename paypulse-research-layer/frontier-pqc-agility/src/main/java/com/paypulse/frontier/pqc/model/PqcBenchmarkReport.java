package com.paypulse.frontier.pqc.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Honest empirical benchmark comparison across KeyGen, Sign, and Verify operations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PqcBenchmarkReport implements Serializable {

    private int iterations;

    private double classicKeyGenAvgMs;
    private double classicSignAvgMs;
    private double classicVerifyAvgMs;

    private double pqcKeyGenAvgMs;
    private double pqcSignAvgMs;
    private double pqcVerifyAvgMs;

    private double hybridKeyGenAvgMs;
    private double hybridSignAvgMs;
    private double hybridVerifyAvgMs;

    private double p50HybridLatencyMs;
    private double p95HybridLatencyMs;

    private Instant benchmarkedAt;
    private String honestyNotes;
}
