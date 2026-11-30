package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Honest, measured latency percentiles for verifying multi-depth KYA delegation chains.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaBenchmarkResult implements Serializable {

    private int totalVerifications;
    private int authorizedCount;
    private int rejectedCount;
    private double p50LatencyMs;
    private double p90LatencyMs;
    private double p95LatencyMs;
    private double minLatencyMs;
    private double maxLatencyMs;
    private double avgLatencyMs;
    private Instant benchmarkedAt;
    private String honestyNotes;
}
