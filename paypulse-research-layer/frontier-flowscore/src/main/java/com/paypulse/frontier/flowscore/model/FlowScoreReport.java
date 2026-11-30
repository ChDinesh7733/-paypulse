package com.paypulse.frontier.flowscore.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Complete cash-flow underwriting evaluation report.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowScoreReport implements Serializable {

    private String userId;
    private int flowScore;
    private CreditTier creditTier;
    private String decision; // APPROVED, CONDITIONAL_APPROVAL, DECLINED
    private BigDecimal recommendedCreditLimit;
    private CashFlowFeatures features;
    private List<ScoreExplainabilityFactor> topAttributionFactors;
    private String adverseActionNotice;
    private double evaluationLatencyMs;
    private Instant assessedAt;
}
