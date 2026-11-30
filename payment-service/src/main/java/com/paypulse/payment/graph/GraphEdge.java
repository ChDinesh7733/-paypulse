package com.paypulse.payment.graph;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Directed transaction or identity association edge in the entity graph.
 */
public record GraphEdge(
    String edgeId,
    String sourceNodeId,
    String targetNodeId,
    BigDecimal amountUsd,
    Instant timestamp,
    String railType,
    String relationType // FINANCIAL_TRANSFER, SHARED_DEVICE, SHARED_IP
) {}
