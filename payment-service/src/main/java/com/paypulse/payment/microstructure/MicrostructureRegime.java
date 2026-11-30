package com.paypulse.payment.microstructure;

/**
 * Market microstructure liquidity and toxicity regimes based on VPIN and Kyle's lambda.
 */
public enum MicrostructureRegime {
    NOMINAL_LIQUID("Nominal Liquid", "Balanced retail and institutional order flow with minimal adverse selection (VPIN <= 0.30)"),
    MODERATE_TOXICITY("Moderate Toxicity", "Elevated directional order flow imbalance; market makers widen spreads moderately (0.30 < VPIN <= 0.50)"),
    SEVERE_TOXICITY_ALERT("Severe Toxicity Alert", "Significant informed toxic flow; high risk of adverse selection and liquidity withdrawal (0.50 < VPIN <= 0.70)"),
    FLASH_CRASH_RISK("Flash Crash Warning", "Extreme one-sided toxic sweep; order book exhaustion and cascading volatility impending (VPIN > 0.70)");

    private final String displayName;
    private final String description;

    MicrostructureRegime(String displayName, String description) {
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
