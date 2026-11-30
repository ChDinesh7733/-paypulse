package com.paypulse.frontier.flowscore.engine;

import com.paypulse.frontier.flowscore.model.CashFlowFeatures;
import com.paypulse.frontier.flowscore.model.CreditTier;
import com.paypulse.frontier.flowscore.model.ScoreExplainabilityFactor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Mathematical Alternative Credit Scoring Model (Normalized 300 to 850).
 */
@Slf4j
@Component
public class FlowScoreScoringModel {

    public static class ScoreResult {
        public final int score;
        public final CreditTier tier;
        public final List<ScoreExplainabilityFactor> factors;

        public ScoreResult(int score, CreditTier tier, List<ScoreExplainabilityFactor> factors) {
            this.score = score;
            this.tier = tier;
            this.factors = factors;
        }
    }

    public ScoreResult calculateScore(CashFlowFeatures features) {
        int baseScore = 300;
        List<ScoreExplainabilityFactor> factors = new ArrayList<>();

        // 1. Savings Rate (Weight 30% -> 165 pts)
        double sr = features.getSavingsRateRatio();
        double srNorm = Math.max(0.0, Math.min(1.0, (sr + 0.05) / 0.35));
        int srPoints = (int) Math.round(165.0 * srNorm);
        factors.add(ScoreExplainabilityFactor.builder()
                .factorName("Net Savings Margin")
                .impact(sr >= 0.15 ? ScoreExplainabilityFactor.Impact.POSITIVE : ScoreExplainabilityFactor.Impact.NEGATIVE)
                .scoreContributionPoints(srPoints)
                .reasonCode("FACTOR_SAVINGS_RATE")
                .description(String.format("Net savings rate is %.1f%% of total revenue (+%d pts)", sr * 100.0, srPoints))
                .build());

        // 2. Inflow Regularity & Cadence (Weight 25% -> 137.5 pts)
        double regularity = features.getInflowRegularityScore();
        int regPoints = (int) Math.round(137.5 * regularity);
        factors.add(ScoreExplainabilityFactor.builder()
                .factorName("Inflow Cadence Regularity")
                .impact(regularity >= 0.65 ? ScoreExplainabilityFactor.Impact.POSITIVE : ScoreExplainabilityFactor.Impact.NEGATIVE)
                .scoreContributionPoints(regPoints)
                .reasonCode("FACTOR_INFLOW_CADENCE")
                .description(String.format("Receivable timing predictability score: %.2f (+%d pts)", regularity, regPoints))
                .build());

        // 3. Buffer Runway Days (Weight 25% -> 137.5 pts)
        double bufferDays = features.getBufferDays();
        double bufferNorm = Math.max(0.0, Math.min(1.0, bufferDays / 30.0));
        int bufferPoints = (int) Math.round(137.5 * bufferNorm);
        factors.add(ScoreExplainabilityFactor.builder()
                .factorName("Liquidity Buffer Runway")
                .impact(bufferDays >= 14.0 ? ScoreExplainabilityFactor.Impact.POSITIVE : ScoreExplainabilityFactor.Impact.NEGATIVE)
                .scoreContributionPoints(bufferPoints)
                .reasonCode("FACTOR_BUFFER_RUNWAY")
                .description(String.format("Operating liquidity covers %.1f days of median outflow (+%d pts)", bufferDays, bufferPoints))
                .build());

        // 4. Net Cash Momentum (Weight 10% -> 55 pts)
        double momentum = features.getNetCashMomentum();
        double momNorm = Math.max(0.0, Math.min(1.0, (momentum + 1.0) / 2.0));
        int momPoints = (int) Math.round(55.0 * momNorm);
        factors.add(ScoreExplainabilityFactor.builder()
                .factorName("Cash Momentum Trend")
                .impact(momentum >= 0.0 ? ScoreExplainabilityFactor.Impact.POSITIVE : ScoreExplainabilityFactor.Impact.NEGATIVE)
                .scoreContributionPoints(momPoints)
                .reasonCode("FACTOR_CASH_MOMENTUM")
                .description(String.format("Directional cash reserve momentum: %.2f (+%d pts)", momentum, momPoints))
                .build());

        // 5. Discretionary Expense Discipline (Weight 10% -> 55 pts)
        double discRatio = features.getDiscretionaryRatio();
        double discNorm = Math.max(0.0, Math.min(1.0, 1.0 - discRatio));
        int discPoints = (int) Math.round(55.0 * discNorm);
        factors.add(ScoreExplainabilityFactor.builder()
                .factorName("Discretionary Spending Ratio")
                .impact(discRatio <= 0.35 ? ScoreExplainabilityFactor.Impact.POSITIVE : ScoreExplainabilityFactor.Impact.NEGATIVE)
                .scoreContributionPoints(discPoints)
                .reasonCode("FACTOR_DISCRETIONARY_DISCIPLINE")
                .description(String.format("Discretionary spending represents %.1f%% of outflows (+%d pts)", discRatio * 100.0, discPoints))
                .build());

        // 6. NSF Penalty
        int nsfCount = features.getNsfIncidentsCount();
        int nsfPenalty = nsfCount * -45;
        if (nsfCount > 0) {
            factors.add(ScoreExplainabilityFactor.builder()
                    .factorName("NSF / Overdraft Incidents")
                    .impact(ScoreExplainabilityFactor.Impact.NEGATIVE)
                    .scoreContributionPoints(nsfPenalty)
                    .reasonCode("FACTOR_NSF_PENALTY")
                    .description(String.format("%d zero-balance or overdraft incidents detected (%d pts)", nsfCount, nsfPenalty))
                    .build());
        }

        int rawScore = baseScore + srPoints + regPoints + bufferPoints + momPoints + discPoints + nsfPenalty;
        int finalScore = Math.max(300, Math.min(850, rawScore));
        CreditTier tier = CreditTier.fromScore(finalScore);

        return new ScoreResult(finalScore, tier, factors);
    }
}
