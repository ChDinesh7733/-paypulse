package com.paypulse.payment.graph;

import java.time.Instant;

/**
 * Node vertex in the transaction and identity entity graph.
 */
public record GraphNode(
    String nodeId,
    String entityType, // WALLET, VPA, MERCHANT, DEVICE_FINGERPRINT, IP
    String label,
    int riskScore, // 0 - 100
    boolean isQuarantined,
    Instant firstSeen,
    String deviceFingerprint,
    String ipAddress
) {}
