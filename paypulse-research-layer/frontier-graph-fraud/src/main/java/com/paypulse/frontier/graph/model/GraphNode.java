package com.paypulse.frontier.graph.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Account vertex in the streaming financial transaction graph.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GraphNode implements Serializable {
    private String accountId;
    private int inDegree;
    private int outDegree;
    private BigDecimal totalSent;
    private BigDecimal totalReceived;
    private Instant firstSeenAt;
    private Instant lastSeenAt;
}
