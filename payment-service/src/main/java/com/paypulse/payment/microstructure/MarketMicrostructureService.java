package com.paypulse.payment.microstructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Institutional High-Frequency Trading (HFT) Market Microstructure & Order Flow Toxicity Engine.
 * Implements:
 * 1. Easley-López de Prado-O'Hara Volume-Synchronized Probability of Toxicity (VPIN)
 * 2. Kyle's Lambda (λ) Price Impact Regression Model
 * 3. Order Flow Imbalance (OFI)
 * 4. Predatory HFT Sniffer (Quote Stuffing, Spoofing/Layering, Momentum Ignition)
 * 5. Autonomous Market Maker Spread Widening Defense
 */
@Service
public class MarketMicrostructureService {

    private static final Logger log = LoggerFactory.getLogger(MarketMicrostructureService.class);

    public static final double BUCKET_VOLUME_V = 10_000.0; // Constant volume V per bucket
    public static final int ROLLING_BUCKET_WINDOW_N = 20;  // Rolling N buckets for VPIN

    private final Map<String, List<VolumeBucketRecord>> symbolBucketsMap = new ConcurrentHashMap<>();
    private final Map<String, CurrentBucketAccumulator> currentBucketMap = new ConcurrentHashMap<>();
    private final Map<String, Double> lastPriceMap = new ConcurrentHashMap<>();
    private final List<PredatoryAlertRecord> alertLogs = new CopyOnWriteArrayList<>();

    private final AtomicLong totalTicksProcessed = new AtomicLong(0);
    private final AtomicLong totalBucketsFormed = new AtomicLong(0);
    private final AtomicLong toxicFlowMitigatedUsd = new AtomicLong(0);

    public MarketMicrostructureService() {
        seedBaselineMarketState();
    }

    public synchronized void seedBaselineMarketState() {
        symbolBucketsMap.clear();
        currentBucketMap.clear();
        lastPriceMap.clear();
        alertLogs.clear();
        totalTicksProcessed.set(0);
        totalBucketsFormed.set(0);
        toxicFlowMitigatedUsd.set(0);

        // Seed USD/INR Baseline (Liquid, balanced flow)
        seedSymbolBaseline("USD/INR", 83.45, 0.22);

        // Seed EUR/USD Baseline (Highly liquid FX pair)
        seedSymbolBaseline("EUR/USD", 1.0850, 0.18);

        // Seed SPY Index Basket
        seedSymbolBaseline("SPY", 524.30, 0.24);

        log.info("MarketMicrostructureService: Seeded baseline market microstructure state for USD/INR, EUR/USD, SPY");
    }

    private void seedSymbolBaseline(String symbol, double basePrice, double targetVpin) {
        lastPriceMap.put(symbol, basePrice);
        currentBucketMap.put(symbol, new CurrentBucketAccumulator());

        List<VolumeBucketRecord> buckets = new CopyOnWriteArrayList<>();
        long now = System.currentTimeMillis();

        // Seed N rolling buckets with slight buy/sell fluctuations matching targetVpin
        for (int i = 0; i < ROLLING_BUCKET_WINDOW_N; i++) {
            long bucketIdx = totalBucketsFormed.incrementAndGet();
            double imbalanceFactor = targetVpin * (0.85 + (i % 5) * 0.07);
            double buyVol = (BUCKET_VOLUME_V / 2.0) + (BUCKET_VOLUME_V / 2.0) * imbalanceFactor;
            double sellVol = BUCKET_VOLUME_V - buyVol;
            double imbalance = Math.abs(buyVol - sellVol);
            double vwap = basePrice + ((i % 4) - 2) * 0.02;

            buckets.add(new VolumeBucketRecord(
                    bucketIdx,
                    symbol,
                    now - (ROLLING_BUCKET_WINDOW_N - i) * 15_000L,
                    BUCKET_VOLUME_V,
                    Math.round(buyVol * 100.0) / 100.0,
                    Math.round(sellVol * 100.0) / 100.0,
                    Math.round(imbalance * 100.0) / 100.0,
                    Math.round((imbalance / BUCKET_VOLUME_V) * 10000.0) / 10000.0,
                    vwap
            ));
            totalTicksProcessed.addAndGet(45);
        }
        symbolBucketsMap.put(symbol, buckets);
    }

    /**
     * Ingest a trade tick and partition into volume-synchronized buckets.
     */
    public synchronized MicrostructureMetrics processTradeTick(
            String symbol,
            double price,
            double volume,
            String side // "BUY", "SELL", or null for tick-rule derivation
    ) {
        totalTicksProcessed.incrementAndGet();

        double prevPrice = lastPriceMap.getOrDefault(symbol, price);
        lastPriceMap.put(symbol, price);

        boolean isBuy;
        if (side != null && side.equalsIgnoreCase("BUY")) {
            isBuy = true;
        } else if (side != null && side.equalsIgnoreCase("SELL")) {
            isBuy = false;
        } else {
            // Tick rule: price uptick -> BUY; downtick -> SELL
            isBuy = price >= prevPrice;
        }

        CurrentBucketAccumulator accum = currentBucketMap.computeIfAbsent(symbol, k -> new CurrentBucketAccumulator());
        List<VolumeBucketRecord> buckets = symbolBucketsMap.computeIfAbsent(symbol, k -> new CopyOnWriteArrayList<>());

        double remainingVolume = volume;
        while (remainingVolume > 0) {
            double currentTotal = accum.buyVolume + accum.sellVolume;
            double capacityLeft = BUCKET_VOLUME_V - currentTotal;
            double fill = Math.min(remainingVolume, capacityLeft);

            if (isBuy) {
                accum.buyVolume += fill;
            } else {
                accum.sellVolume += fill;
            }
            accum.volumeWeightedSum += (fill * price);
            remainingVolume -= fill;

            // Check if bucket is full
            if (accum.buyVolume + accum.sellVolume >= BUCKET_VOLUME_V) {
                long bucketIdx = totalBucketsFormed.incrementAndGet();
                double totalV = accum.buyVolume + accum.sellVolume;
                double imbalance = Math.abs(accum.buyVolume - accum.sellVolume);
                double vwap = accum.volumeWeightedSum / totalV;

                VolumeBucketRecord fullBucket = new VolumeBucketRecord(
                        bucketIdx,
                        symbol,
                        System.currentTimeMillis(),
                        totalV,
                        Math.round(accum.buyVolume * 100.0) / 100.0,
                        Math.round(accum.sellVolume * 100.0) / 100.0,
                        Math.round(imbalance * 100.0) / 100.0,
                        Math.round((imbalance / totalV) * 10000.0) / 10000.0,
                        Math.round(vwap * 10000.0) / 10000.0
                );

                buckets.add(fullBucket);
                if (buckets.size() > ROLLING_BUCKET_WINDOW_N) {
                    buckets.remove(0); // Maintain rolling window of N buckets
                }

                // Reset accumulator for next bucket
                accum.reset();
            }
        }

        return computeMetrics(symbol);
    }

    /**
     * Compute current VPIN, Kyle's Lambda, OFI, and Market Maker spread response.
     */
    public MicrostructureMetrics computeMetrics(String symbol) {
        List<VolumeBucketRecord> buckets = symbolBucketsMap.getOrDefault(symbol, List.of());
        double currentPrice = lastPriceMap.getOrDefault(symbol, 100.0);

        if (buckets.isEmpty()) {
            return new MicrostructureMetrics(
                    symbol, currentPrice, 0.0, 0.001, 0.0,
                    MicrostructureRegime.NOMINAL_LIQUID, 1.2, 50_000_000.0, 0, System.currentTimeMillis()
            );
        }

        // 1. Calculate VPIN: (sum of |V_b - V_s|) / (N * V)
        double totalImbalance = buckets.stream().mapToDouble(VolumeBucketRecord::orderImbalance).sum();
        double totalVolume = buckets.size() * BUCKET_VOLUME_V;
        double vpin = totalVolume > 0 ? (totalImbalance / totalVolume) : 0.0;
        vpin = Math.min(1.0, Math.max(0.0, Math.round(vpin * 10000.0) / 10000.0));

        // 2. Kyle's Lambda (λ): Price impact per 10k shares = Cov(ΔP, Q_net) / Var(Q_net)
        double kylesLambda = calculateKylesLambda(buckets);

        // 3. Order Flow Imbalance (OFI): Net queue directional bias
        double ofi = buckets.stream().mapToDouble(b -> b.buyVolume() - b.sellVolume()).sum();

        // 4. Regime & Defensive Market Maker Spread Policy
        MicrostructureRegime regime;
        double spreadBps;
        double marketDepthUsd;

        if (vpin <= 0.30) {
            regime = MicrostructureRegime.NOMINAL_LIQUID;
            spreadBps = 1.2;
            marketDepthUsd = 50_000_000.0;
        } else if (vpin <= 0.50) {
            regime = MicrostructureRegime.MODERATE_TOXICITY;
            spreadBps = 3.8;
            marketDepthUsd = 25_000_000.0;
        } else if (vpin <= 0.70) {
            regime = MicrostructureRegime.SEVERE_TOXICITY_ALERT;
            spreadBps = 12.5;
            marketDepthUsd = 8_000_000.0;
            toxicFlowMitigatedUsd.addAndGet(250_000);
        } else {
            regime = MicrostructureRegime.FLASH_CRASH_RISK;
            spreadBps = 35.0; // Defensive quote withdrawal & widening
            marketDepthUsd = 2_000_000.0;
            toxicFlowMitigatedUsd.addAndGet(1_200_000);
        }

        return new MicrostructureMetrics(
                symbol,
                currentPrice,
                vpin,
                kylesLambda,
                Math.round(ofi * 100.0) / 100.0,
                regime,
                spreadBps,
                marketDepthUsd,
                buckets.size(),
                System.currentTimeMillis()
        );
    }

    private double calculateKylesLambda(List<VolumeBucketRecord> buckets) {
        if (buckets.size() < 2) return 0.0025;

        double sumDeltaP = 0.0;
        double sumNetQ = 0.0;
        int n = buckets.size() - 1;

        double[] deltaP = new double[n];
        double[] netQ = new double[n];

        for (int i = 0; i < n; i++) {
            deltaP[i] = buckets.get(i + 1).vwapPrice() - buckets.get(i).vwapPrice();
            netQ[i] = (buckets.get(i).buyVolume() - buckets.get(i).sellVolume()) / 1_000.0; // in 1k share units
            sumDeltaP += deltaP[i];
            sumNetQ += netQ[i];
        }

        double meanDeltaP = sumDeltaP / n;
        double meanNetQ = sumNetQ / n;

        double cov = 0.0;
        double var = 0.0;
        for (int i = 0; i < n; i++) {
            cov += (netQ[i] - meanNetQ) * (deltaP[i] - meanDeltaP);
            var += Math.pow(netQ[i] - meanNetQ, 2);
        }

        if (var <= 1e-9) return 0.0035;
        double lambda = Math.abs(cov / var);
        return Math.min(0.25, Math.max(0.0005, Math.round(lambda * 10000.0) / 10000.0));
    }

    /**
     * Simulate an informed toxic sweep or predatory algorithmic attack.
     */
    public synchronized PredatoryAlertRecord simulatePredatoryAttack(
            String symbol,
            PredatoryHftPatternType patternType,
            String culpritDeskId
    ) {
        String alertId = "HFT-ALERT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long now = System.currentTimeMillis();
        double currentPrice = lastPriceMap.getOrDefault(symbol, 100.0);

        PredatoryAlertRecord alert;
        switch (patternType) {
            case QUOTE_STUFFING -> {
                // Ingest rapid burst of quotes with 99.4% cancellation rate
                alert = new PredatoryAlertRecord(
                        alertId,
                        symbol,
                        PredatoryHftPatternType.QUOTE_STUFFING,
                        culpritDeskId != null ? culpritDeskId : "DESK-ALGO-APEX-88",
                        0.98,
                        99.4,
                        620, // 620 msgs/sec burst
                        "MATCHING_ENGINE_RATE_LIMITED_AND_DESK_QUARANTINED",
                        now
                );
            }
            case SPOOFING_LAYERING -> {
                // Large phantom bids posted then cancelled immediately before a market sell
                alert = new PredatoryAlertRecord(
                        alertId,
                        symbol,
                        PredatoryHftPatternType.SPOOFING_LAYERING,
                        culpritDeskId != null ? culpritDeskId : "DESK-QUANT-SHADOW-12",
                        0.95,
                        97.8,
                        140,
                        "NON_BONA_FIDE_DEPTH_STRIPPED_SPREAD_WIDENED_15BPS",
                        now
                );
                // Trigger a directional shift in order book
                processTradeTick(symbol, currentPrice - 0.08, 15_000.0, "SELL");
            }
            case MOMENTUM_IGNITION -> {
                // Aggressive aggressive market buys sweeping depth
                alert = new PredatoryAlertRecord(
                        alertId,
                        symbol,
                        PredatoryHftPatternType.MOMENTUM_IGNITION,
                        culpritDeskId != null ? culpritDeskId : "DESK-HFT-SPEEDRUN-99",
                        0.92,
                        45.0,
                        380,
                        "CIRCUIT_BAND_ACTIVATED_MOMENTUM_CAPPED",
                        now
                );
                processTradeTick(symbol, currentPrice + 0.15, 25_000.0, "BUY");
                processTradeTick(symbol, currentPrice + 0.28, 30_000.0, "BUY");
            }
            default -> {
                alert = new PredatoryAlertRecord(
                        alertId,
                        symbol,
                        PredatoryHftPatternType.LATENCY_ARBITRAGE_SNIPE,
                        culpritDeskId != null ? culpritDeskId : "DESK-DARK-SNIPER-01",
                        0.89,
                        12.0,
                        85,
                        "SPEED_BUMP_IEX_350US_APPLIED",
                        now
                );
            }
        }

        alertLogs.add(0, alert);
        toxicFlowMitigatedUsd.addAndGet(500_000);
        log.warn("MarketMicrostructureService: Predatory alert triggered: {} ({}) on {}",
                alert.alertId(), alert.patternType(), symbol);
        return alert;
    }

    /**
     * Inject an informed toxic sweep: 5 consecutive one-sided buckets to drive VPIN > 0.65.
     */
    public synchronized MicrostructureMetrics simulateInformedToxicSweep(String symbol, String side) {
        double currentPrice = lastPriceMap.getOrDefault(symbol, 100.0);
        boolean isBuy = side == null || side.equalsIgnoreCase("BUY");

        for (int i = 0; i < 6; i++) {
            double priceStep = isBuy ? (currentPrice + (i + 1) * 0.05) : (currentPrice - (i + 1) * 0.05);
            // 9,500 units on toxic side, 500 on opposite side per bucket
            processTradeTick(symbol, priceStep, 9_500.0, isBuy ? "BUY" : "SELL");
            processTradeTick(symbol, priceStep, 500.0, isBuy ? "SELL" : "BUY");
        }

        log.info("MarketMicrostructureService: Injected informed toxic sweep on {}, VPIN escalated", symbol);
        return computeMetrics(symbol);
    }

    public List<VolumeBucketRecord> getVolumeBuckets(String symbol) {
        return new ArrayList<>(symbolBucketsMap.getOrDefault(symbol, List.of()));
    }

    public List<PredatoryAlertRecord> getAlerts() {
        return new ArrayList<>(alertLogs);
    }

    public MicrostructureEngineStats getStats() {
        MicrostructureMetrics metrics = computeMetrics("USD/INR");
        return new MicrostructureEngineStats(
                totalTicksProcessed.get(),
                totalBucketsFormed.get(),
                metrics.vpin(),
                metrics.kylesLambda(),
                alertLogs.size(),
                toxicFlowMitigatedUsd.get(),
                metrics.bidAskSpreadBps(),
                metrics.toxicityRegime()
        );
    }

    private static class CurrentBucketAccumulator {
        double buyVolume = 0.0;
        double sellVolume = 0.0;
        double volumeWeightedSum = 0.0;

        void reset() {
            buyVolume = 0.0;
            sellVolume = 0.0;
            volumeWeightedSum = 0.0;
        }
    }
}
