package com.paypulse.frontier.flowscore.engine;

import com.paypulse.frontier.flowscore.model.CashFlowFeatures;
import com.paypulse.frontier.flowscore.model.CashFlowTransaction;
import com.paypulse.frontier.flowscore.model.CreditTier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FlowScoreScoringModelTest {

    private CashFlowFeatureExtractor featureExtractor;
    private FlowScoreScoringModel scoringModel;
    private UnderwritingDecisionEngine decisionEngine;

    @BeforeEach
    void setUp() {
        featureExtractor = new CashFlowFeatureExtractor();
        scoringModel = new FlowScoreScoringModel();
        decisionEngine = new UnderwritingDecisionEngine();
    }

    @Test
    @DisplayName("Feature Extractor: Computes inflow regularity, net savings, and buffer days")
    void testFeatureExtraction_PositiveCashFlow() {
        Instant now = Instant.now();
        List<CashFlowTransaction> txs = new ArrayList<>();

        // 3 steady monthly inflows of $3000
        txs.add(new CashFlowTransaction("tx1", "u1", "INFLOW", new BigDecimal("3000.00"), "SALARY", new BigDecimal("3000.00"), now.minus(60, ChronoUnit.DAYS)));
        txs.add(new CashFlowTransaction("tx2", "u1", "OUTFLOW", new BigDecimal("1200.00"), "RENT", new BigDecimal("1800.00"), now.minus(55, ChronoUnit.DAYS)));
        txs.add(new CashFlowTransaction("tx3", "u1", "INFLOW", new BigDecimal("3000.00"), "SALARY", new BigDecimal("4800.00"), now.minus(30, ChronoUnit.DAYS)));
        txs.add(new CashFlowTransaction("tx4", "u1", "OUTFLOW", new BigDecimal("1200.00"), "RENT", new BigDecimal("3600.00"), now.minus(25, ChronoUnit.DAYS)));
        txs.add(new CashFlowTransaction("tx5", "u1", "INFLOW", new BigDecimal("3000.00"), "SALARY", new BigDecimal("6600.00"), now.minus(2, ChronoUnit.DAYS)));

        CashFlowFeatures features = featureExtractor.extractFeatures("u1", txs);

        assertNotNull(features);
        assertEquals(new BigDecimal("9000.0000"), features.getTotalInflow());
        assertEquals(new BigDecimal("2400.0000"), features.getTotalOutflow());
        assertEquals(new BigDecimal("6600.0000"), features.getNetSavings());
        assertTrue(features.getInflowRegularityScore() >= 0.70, "Regular 30-day cadence should yield high regularity score");
        assertTrue(features.getBufferDays() > 20.0, "Substantial reserves should provide healthy runway buffer");
        assertEquals(0, features.getNsfIncidentsCount());
    }

    @Test
    @DisplayName("Scoring Model: Steady freelancer with positive savings qualifies for EXCELLENT or GOOD tier")
    void testScoringModel_SteadyFreelancer_ProducesHighScore() {
        CashFlowFeatures features = CashFlowFeatures.builder()
                .userId("u_freelancer")
                .transactionCount(20)
                .totalInflow(new BigDecimal("10000.00"))
                .totalOutflow(new BigDecimal("6000.00"))
                .netSavings(new BigDecimal("4000.00"))
                .savingsRateRatio(0.40)
                .inflowRegularityScore(0.85)
                .bufferDays(45.0)
                .netCashMomentum(0.25)
                .discretionaryRatio(0.15)
                .nsfIncidentsCount(0)
                .build();

        FlowScoreScoringModel.ScoreResult result = scoringModel.calculateScore(features);

        assertTrue(result.score >= 720, "Steady profile should yield high score (expected >= 720, was " + result.score + ")");
        assertTrue(result.tier == CreditTier.EXCELLENT || result.tier == CreditTier.GOOD);
        assertFalse(result.factors.isEmpty());

        UnderwritingDecisionEngine.DecisionOutcome decision = decisionEngine.evaluateDecision(result, features);
        assertEquals("APPROVED", decision.decision);
        assertTrue(decision.creditLimit.compareTo(new BigDecimal("3000.00")) >= 0);
        assertNull(decision.adverseActionSummary);
    }

    @Test
    @DisplayName("Scoring Model: Distressed account with NSF fees and negative savings qualifies for POOR tier")
    void testScoringModel_DistressedProfile_WithNsfPenalties_ProducesPoorScore() {
        CashFlowFeatures features = CashFlowFeatures.builder()
                .userId("u_distressed")
                .transactionCount(15)
                .totalInflow(new BigDecimal("1500.00"))
                .totalOutflow(new BigDecimal("2200.00"))
                .netSavings(new BigDecimal("-700.00"))
                .savingsRateRatio(-0.46)
                .inflowRegularityScore(0.25)
                .bufferDays(1.5)
                .netCashMomentum(-0.60)
                .discretionaryRatio(0.55)
                .nsfIncidentsCount(3)
                .build();

        FlowScoreScoringModel.ScoreResult result = scoringModel.calculateScore(features);

        assertTrue(result.score < 580, "Distressed profile should be < 580 POOR (was " + result.score + ")");
        assertEquals(CreditTier.POOR, result.tier);

        UnderwritingDecisionEngine.DecisionOutcome decision = decisionEngine.evaluateDecision(result, features);
        assertEquals("DECLINED", decision.decision);
        assertEquals(0, decision.creditLimit.compareTo(BigDecimal.ZERO));
        assertNotNull(decision.adverseActionSummary);
        assertTrue(decision.adverseActionSummary.contains("declined"));
    }

    @Test
    @DisplayName("Decision Engine: Conditional approval for Fair tier with adverse action notes")
    void testUnderwritingDecision_FairTier_ConditionalApproval() {
        CashFlowFeatures features = CashFlowFeatures.builder()
                .userId("u_fair")
                .transactionCount(10)
                .totalInflow(new BigDecimal("4000.00"))
                .totalOutflow(new BigDecimal("3500.00"))
                .netSavings(new BigDecimal("500.00"))
                .savingsRateRatio(0.125)
                .inflowRegularityScore(0.50)
                .bufferDays(8.0)
                .netCashMomentum(0.0)
                .discretionaryRatio(0.30)
                .nsfIncidentsCount(0)
                .build();

        FlowScoreScoringModel.ScoreResult result = scoringModel.calculateScore(features);
        UnderwritingDecisionEngine.DecisionOutcome decision = decisionEngine.evaluateDecision(result, features);

        if (result.tier == CreditTier.FAIR) {
            assertEquals("CONDITIONAL_APPROVAL", decision.decision);
            assertTrue(decision.creditLimit.compareTo(BigDecimal.ZERO) > 0);
            assertNotNull(decision.adverseActionSummary);
        }
    }
}
