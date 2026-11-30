package com.paypulse.frontier.flowscore.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Extracted quantitative cash-flow features from historical transaction events.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashFlowFeatures implements Serializable {

    private String userId;
    private int transactionCount;
    private BigDecimal totalInflow;
    private BigDecimal totalOutflow;
    private BigDecimal netSavings;
    private double savingsRateRatio;
    private double inflowRegularityScore; // 0.0 to 1.0
    private double bufferDays;            // median balance / daily outflow
    private double netCashMomentum;       // directional trend [-1.0 to 1.0]
    private double discretionaryRatio;    // non-essential / total outflow
    private int nsfIncidentsCount;        // overdraft or zero-balance breaches
}
