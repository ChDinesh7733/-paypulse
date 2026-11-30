package com.paypulse.payment.microstructure;

/**
 * An Easley-López de Prado-O'Hara volume-synchronized bucket (τ).
 * Accumulates trades until reaching constant volume threshold V, recording directional imbalance.
 */
public record VolumeBucketRecord(
        long bucketIndex,
        String symbol,
        long timestampEpochMs,
        double totalVolume,
        double buyVolume,
        double sellVolume,
        double orderImbalance,
        double imbalanceRatio,
        double vwapPrice
) {}
