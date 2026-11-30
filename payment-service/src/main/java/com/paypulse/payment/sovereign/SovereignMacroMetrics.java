package com.paypulse.payment.sovereign;

/**
 * High-level macroeconomic indicators and macroprudential capital requirements.
 */
public record SovereignMacroMetrics(
        double policyRatePercent,
        double discountWindowRatePercent,
        double reverseRepoRatePercent,
        double inflationRatePercent,
        double outputGapPercent,
        double totalSystemLiquidityUsd,
        double systemicVulnerabilityIndex,
        double creditGdpGapPercent,
        double ccybBufferPercent,
        double minimumCet1RequirementPercent,
        CentralBankPolicyStance policyStance,
        long timestampEpochMs
) {}
