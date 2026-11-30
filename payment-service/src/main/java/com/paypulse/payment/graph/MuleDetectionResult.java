package com.paypulse.payment.graph;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Result of multi-hop graph analysis identifying a mule ring or smurfing pattern.
 */
public record MuleDetectionResult(
    String clusterId,
    MuleRingPattern pattern,
    int confidenceScore, // 0 - 100
    List<String> involvedNodeIds,
    List<String> hopPath,
    BigDecimal totalAggregatedVolumeUsd,
    String recommendedAction, // MONITOR, QUARANTINE_RING, FILE_SAR
    String narrativeSummary,
    Instant detectedAt
) {}
