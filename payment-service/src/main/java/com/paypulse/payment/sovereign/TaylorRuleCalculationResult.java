package com.paypulse.payment.sovereign;

/**
 * Result of the Taylor (1993) monetary policy interest rate derivation and policy corridor.
 */
public record TaylorRuleCalculationResult(
        double currentInflationPercent,
        double targetInflationPercent,
        double outputGapPercent,
        double neutralRatePercent,
        double recommendedPolicyRatePercent,
        double discountWindowRatePercent,
        double reverseRepoRatePercent,
        CentralBankPolicyStance policyStance,
        String formulaDescription
) {}
