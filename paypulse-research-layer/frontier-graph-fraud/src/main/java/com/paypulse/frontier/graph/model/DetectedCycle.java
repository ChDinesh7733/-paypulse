package com.paypulse.frontier.graph.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * Closed circular transaction loop extracted by the cycle mining engine.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetectedCycle implements Serializable {
    private String cycleId;
    private List<String> orderedAccounts;
    private int hopCount;
    private String closingTransactionId;
    private List<GraphEdge> edges;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private BigDecimal totalVolume;
    private double recirculationRatio; // minAmount / maxAmount (measures amount symmetry)
    private long durationSeconds;      // time from first edge to closing edge
}
