package com.paypulse.payment.microstructure;

/**
 * Summary telemetry and operational metrics for the HFT Microstructure Engine.
 */
public record MicrostructureEngineStats(
        long totalTicksProcessed,
        long totalBucketsFormed,
        double currentVpin,
        double currentKylesLambda,
        long activeAlertsCount,
        double toxicFlowMitigatedUsd,
        double averageSpreadBps,
        MicrostructureRegime activeRegime
) {}
