package com.paypulse.payment.microstructure;

/**
 * Real-time microstructure risk and order flow toxicity metrics for a financial instrument.
 */
public record MicrostructureMetrics(
        String symbol,
        double currentPrice,
        double vpin,
        double kylesLambda,
        double orderFlowImbalance,
        MicrostructureRegime toxicityRegime,
        double bidAskSpreadBps,
        double marketDepthUsd,
        int activeRollingBucketsCount,
        long timestampEpochMs
) {}
