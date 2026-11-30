package com.paypulse.payment.fraud;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

@Value
@Builder
public class FraudEvaluationResult {
    int riskScore;               // 0 to 100
    String riskTier;             // "LOW", "MODERATE", "HIGH"
    boolean requiresManualReview;// true if riskScore >= 75
    int velocityRiskScore;
    int amountDeviationScore;
    int temporalAnomalyScore;
    int counterpartyRiskScore;
    List<String> anomalyFactors;
    Instant evaluatedAt;
}
