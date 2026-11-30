package com.paypulse.frontier.flowscore.engine;

import com.paypulse.frontier.flowscore.model.CashFlowFeatures;
import com.paypulse.frontier.flowscore.model.CreditTier;
import com.paypulse.frontier.flowscore.model.ScoreExplainabilityFactor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Cash-flow underwriting decision engine.
 * Computes permissible credit lines, DSCR coverage, and CFPB-compliant Adverse Action notices.
 */
@Slf4j
@Component
public class UnderwritingDecisionEngine {

    public static class DecisionOutcome {
        public final String decision; // APPROVED, CONDITIONAL_APPROVAL, DECLINED
        public final BigDecimal creditLimit;
        public final String adverseActionSummary;

        public DecisionOutcome(String decision, BigDecimal creditLimit, String adverseActionSummary) {
            this.decision = decision;
            this.creditLimit = creditLimit;
            this.adverseActionSummary = adverseActionSummary;
        }
    }

    public DecisionOutcome evaluateDecision(
            FlowScoreScoringModel.ScoreResult scoreResult,
            CashFlowFeatures features
    ) {
        CreditTier tier = scoreResult.tier;
        int score = scoreResult.score;

        BigDecimal netSavings = features.getNetSavings();
        BigDecimal positiveSavings = netSavings.compareTo(BigDecimal.ZERO) > 0 ? netSavings : BigDecimal.ZERO;

        switch (tier) {
            case EXCELLENT: {
                BigDecimal limit = positiveSavings.multiply(new BigDecimal("3.0"))
                        .max(new BigDecimal("2500.00"))
                        .min(new BigDecimal("15000.00"));
                return new DecisionOutcome("APPROVED", limit.setScale(2, RoundingMode.HALF_UP), null);
            }
            case GOOD: {
                BigDecimal limit = positiveSavings.multiply(new BigDecimal("1.8"))
                        .max(new BigDecimal("1000.00"))
                        .min(new BigDecimal("8000.00"));
                return new DecisionOutcome("APPROVED", limit.setScale(2, RoundingMode.HALF_UP), null);
            }
            case FAIR: {
                BigDecimal limit = positiveSavings.multiply(new BigDecimal("0.75"))
                        .max(new BigDecimal("500.00"))
                        .min(new BigDecimal("2500.00"));
                String notice = buildAdverseActionNotice(scoreResult.factors, "Conditional credit line granted with lower limit and weekly monitoring");
                return new DecisionOutcome("CONDITIONAL_APPROVAL", limit.setScale(2, RoundingMode.HALF_UP), notice);
            }
            case POOR:
            default: {
                String notice = buildAdverseActionNotice(scoreResult.factors, "Application declined due to insufficient cash-flow reserves or credit risk factors");
                return new DecisionOutcome("DECLINED", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), notice);
            }
        }
    }

    private String buildAdverseActionNotice(List<ScoreExplainabilityFactor> factors, String preamble) {
        List<String> negativeReasons = factors.stream()
                .filter(f -> f.getImpact() == ScoreExplainabilityFactor.Impact.NEGATIVE)
                .map(f -> f.getFactorName() + " (" + f.getDescription() + ")")
                .collect(Collectors.toList());

        if (negativeReasons.isEmpty()) {
            return preamble + ". Overall cash-flow parameters fell below minimum threshold.";
        }

        return preamble + ". Primary contributing factors: " + String.join("; ", negativeReasons);
    }
}
