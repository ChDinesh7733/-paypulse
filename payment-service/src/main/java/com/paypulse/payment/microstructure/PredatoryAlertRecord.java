package com.paypulse.payment.microstructure;

/**
 * Audit record of a detected predatory high-frequency trading behavior.
 */
public record PredatoryAlertRecord(
        String alertId,
        String symbol,
        PredatoryHftPatternType patternType,
        String culpritDeskId,
        double confidenceScore,
        double cancellationRatePercent,
        int burstRateMsgsPerSec,
        String mitigationActionTaken,
        long timestampEpochMs
) {}
