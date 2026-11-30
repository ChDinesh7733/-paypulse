package com.paypulse.payment.microstructure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 49: HFT Market Microstructure & Order Flow Toxicity Engine Tests")
class MarketMicrostructureServiceTest {

    private MarketMicrostructureService microstructureService;

    @BeforeEach
    void setUp() {
        microstructureService = new MarketMicrostructureService();
    }

    @Test
    @DisplayName("1. Verify seeded baseline volume buckets and nominal liquid VPIN regime")
    void testInitialMicrostructureStateAndNominalVpin() {
        List<VolumeBucketRecord> buckets = microstructureService.getVolumeBuckets("USD/INR");
        assertEquals(MarketMicrostructureService.ROLLING_BUCKET_WINDOW_N, buckets.size(),
                "Must maintain rolling window of N volume buckets");

        MicrostructureMetrics metrics = microstructureService.computeMetrics("USD/INR");
        assertNotNull(metrics);
        assertEquals("USD/INR", metrics.symbol());
        assertTrue(metrics.vpin() > 0.0 && metrics.vpin() <= 0.30,
                "Seeded baseline VPIN must be nominal (<= 0.30), was: " + metrics.vpin());
        assertEquals(MicrostructureRegime.NOMINAL_LIQUID, metrics.toxicityRegime());
        assertEquals(1.2, metrics.bidAskSpreadBps(), 0.01, "Tight spread under liquid regime");
    }

    @Test
    @DisplayName("2. Volume-synchronized bucket forms when accumulated trade volume hits V = 10,000")
    void testVolumeSynchronizedBucketFormation() {
        String symbol = "USD/INR";
        int initialBucketCount = microstructureService.getVolumeBuckets(symbol).size();

        // Ingest trades totaling 10,000 volume: 6,000 buy + 4,000 sell
        microstructureService.processTradeTick(symbol, 83.46, 6_000.0, "BUY");
        microstructureService.processTradeTick(symbol, 83.47, 4_000.0, "SELL");

        List<VolumeBucketRecord> updatedBuckets = microstructureService.getVolumeBuckets(symbol);
        assertEquals(MarketMicrostructureService.ROLLING_BUCKET_WINDOW_N, updatedBuckets.size(),
                "Rolling window must be maintained at N buckets");

        VolumeBucketRecord latest = updatedBuckets.get(updatedBuckets.size() - 1);
        assertEquals(10_000.0, latest.totalVolume(), 0.01);
        assertEquals(6_000.0, latest.buyVolume(), 0.01);
        assertEquals(4_000.0, latest.sellVolume(), 0.01);
        assertEquals(2_000.0, latest.orderImbalance(), 0.01, "|6000 - 4000| = 2000");
    }

    @Test
    @DisplayName("3. Balanced order flow keeps VPIN low and maintains tight market maker spreads")
    void testBalancedFlowKeepsVpinLow() {
        String symbol = "EUR/USD";

        // Inject 5 balanced buckets (5,000 buy, 5,000 sell)
        for (int i = 0; i < 5; i++) {
            microstructureService.processTradeTick(symbol, 1.0850, 5_000.0, "BUY");
            microstructureService.processTradeTick(symbol, 1.0850, 5_000.0, "SELL");
        }

        MicrostructureMetrics metrics = microstructureService.computeMetrics(symbol);
        assertTrue(metrics.vpin() < 0.25, "Balanced order flow must suppress VPIN");
        assertEquals(MicrostructureRegime.NOMINAL_LIQUID, metrics.toxicityRegime());
        assertEquals(1.2, metrics.bidAskSpreadBps(), 0.01);
    }

    @Test
    @DisplayName("4. Informed toxic sweep escalates VPIN and shifts regime to severe toxicity")
    void testInformedToxicSweepEscalatesVpin() {
        String symbol = "USD/INR";
        double initialVpin = microstructureService.computeMetrics(symbol).vpin();

        // Inject informed toxic sweep (high imbalance directional trades)
        MicrostructureMetrics postSweepMetrics = microstructureService.simulateInformedToxicSweep(symbol, "BUY");

        assertTrue(postSweepMetrics.vpin() > initialVpin,
                "Informed sweep must significantly increase VPIN");
        assertTrue(postSweepMetrics.vpin() > 0.40,
                "VPIN should breach toxicity warning threshold (> 0.40), actual: " + postSweepMetrics.vpin());
        assertNotEquals(MicrostructureRegime.NOMINAL_LIQUID, postSweepMetrics.toxicityRegime(),
                "Toxicity regime must elevate above nominal");
    }

    @Test
    @DisplayName("5. Market maker dynamically widens spread to defend against toxic adverse selection")
    void testMarketMakerSpreadWideningUnderToxicity() {
        String symbol = "SPY";
        MicrostructureMetrics initial = microstructureService.computeMetrics(symbol);
        assertEquals(1.2, initial.bidAskSpreadBps(), 0.01);

        // Drive VPIN high through persistent one-sided flow
        for (int i = 0; i < 15; i++) {
            microstructureService.processTradeTick(symbol, 524.50 + i * 0.10, 9_900.0, "BUY");
            microstructureService.processTradeTick(symbol, 524.50 + i * 0.10, 100.0, "SELL");
        }

        MicrostructureMetrics highTox = microstructureService.computeMetrics(symbol);
        assertTrue(highTox.bidAskSpreadBps() > initial.bidAskSpreadBps(),
                "Market maker spread must widen to defend against toxic order flow");
        assertTrue(highTox.bidAskSpreadBps() >= 12.5,
                "Severe toxicity spread should widen to at least 12.5 bps");
        assertTrue(highTox.marketDepthUsd() < initial.marketDepthUsd(),
                "Market maker depth should retreat under toxic regime");
    }

    @Test
    @DisplayName("6. Predatory quote stuffing sniffer detects high message bursts with >98% cancel rate")
    void testPredatoryQuoteStuffingDetection() {
        PredatoryAlertRecord alert = microstructureService.simulatePredatoryAttack(
                "USD/INR",
                PredatoryHftPatternType.QUOTE_STUFFING,
                "DESK-ALGO-APEX-88"
        );

        assertNotNull(alert);
        assertEquals(PredatoryHftPatternType.QUOTE_STUFFING, alert.patternType());
        assertTrue(alert.confidenceScore() >= 0.90, "Confidence must be >= 0.90");
        assertTrue(alert.cancellationRatePercent() > 98.0, "Cancel rate must be > 98%");
        assertTrue(alert.burstRateMsgsPerSec() >= 500, "Burst rate should exceed 500 msgs/sec");
        assertEquals("DESK-ALGO-APEX-88", alert.culpritDeskId());
        assertTrue(alert.mitigationActionTaken().contains("QUARANTINED"));

        // Alert must be logged in sniffer registry
        List<PredatoryAlertRecord> alerts = microstructureService.getAlerts();
        assertFalse(alerts.isEmpty());
        assertEquals(alert.alertId(), alerts.get(0).alertId());
    }

    @Test
    @DisplayName("7. Predatory spoofing / layering sniffer detects phantom book depth manipulation")
    void testPredatorySpoofingLayeringDetection() {
        PredatoryAlertRecord alert = microstructureService.simulatePredatoryAttack(
                "EUR/USD",
                PredatoryHftPatternType.SPOOFING_LAYERING,
                "DESK-QUANT-SHADOW-12"
        );

        assertNotNull(alert);
        assertEquals(PredatoryHftPatternType.SPOOFING_LAYERING, alert.patternType());
        assertTrue(alert.confidenceScore() >= 0.90);
        assertTrue(alert.mitigationActionTaken().contains("SPREAD_WIDENED"));
    }

    @Test
    @DisplayName("8. Kyle's Lambda price impact regression produces positive sensitivity coefficient")
    void testKylesLambdaPriceImpactSensitivity() {
        MicrostructureMetrics metrics = microstructureService.computeMetrics("USD/INR");
        assertTrue(metrics.kylesLambda() > 0.0,
                "Kyle's lambda must be strictly positive, was: " + metrics.kylesLambda());
        assertTrue(metrics.kylesLambda() <= 0.25,
                "Kyle's lambda should be within realistic bounds (<= 0.25)");

        MicrostructureEngineStats stats = microstructureService.getStats();
        assertNotNull(stats);
        assertTrue(stats.totalTicksProcessed() > 0);
        assertTrue(stats.totalBucketsFormed() > 0);
    }
}
