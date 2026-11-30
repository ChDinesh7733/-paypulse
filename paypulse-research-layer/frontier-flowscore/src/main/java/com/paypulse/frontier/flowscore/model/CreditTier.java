package com.paypulse.frontier.flowscore.model;

/**
 * Standardized credit risk tiers corresponding to alternative cash-flow underwriting scores.
 */
public enum CreditTier {
    EXCELLENT(750, 850, "Low default probability; highest credit limit eligibility"),
    GOOD(670, 749, "Stable cash flow with manageable volatility; standard credit lines"),
    FAIR(580, 669, "Moderate cash-flow volatility or limited buffer; conditional credit with monitoring"),
    POOR(300, 579, "Severe cash-flow depletion, negative momentum, or frequent NSF incidents; declined");

    private final int minScore;
    private final int maxScore;
    private final String description;

    CreditTier(int minScore, int maxScore, String description) {
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.description = description;
    }

    public int getMinScore() {
        return minScore;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public String getDescription() {
        return description;
    }

    public static CreditTier fromScore(int score) {
        int bounded = Math.max(300, Math.min(850, score));
        if (bounded >= 750) return EXCELLENT;
        if (bounded >= 670) return GOOD;
        if (bounded >= 580) return FAIR;
        return POOR;
    }
}
