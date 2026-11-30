package com.paypulse.frontier.graph.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Directed weighted transfer edge in the streaming financial transaction graph.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GraphEdge implements Serializable {
    private String edgeId;
    private String transactionId;
    private String sourceAccountId;
    private String targetAccountId;
    private BigDecimal amount;
    private String currency;
    private Instant timestamp;
}
