package com.paypulse.payment.sovereign;

/**
 * Monetary policy stances adopted by the Autonomous Central Bank Sovereign AI.
 */
public enum CentralBankPolicyStance {
    HAWKISH_TIGHTENING(
            "Hawkish Tightening",
            "Inflation exceeding target (π > 2.0%); raising policy rate and absorbing interbank liquidity via ON RRP"
    ),
    NEUTRAL_EQUILIBRIUM(
            "Neutral Equilibrium",
            "Economy at natural real interest rate r* and target inflation; standing corridor in passive liquidity mode"
    ),
    DOVISH_EXPANSION(
            "Dovish Expansion",
            "Output gap negative or deflationary pressure; lowering policy rate and injecting central bank reserve liquidity"
    ),
    EMERGENCY_LOLR_STABILIZATION(
            "Emergency LOLR Intervention",
            "Asymmetric liquidity shock or bank-run detected; activating standing Discount Window lending against Level 1 HQLA"
    );

    private final String displayName;
    private final String description;

    CentralBankPolicyStance(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
