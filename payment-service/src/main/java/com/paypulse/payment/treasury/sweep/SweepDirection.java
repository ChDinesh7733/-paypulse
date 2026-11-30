package com.paypulse.payment.treasury.sweep;

public enum SweepDirection {
    SWEEP_INTO_YIELD("Sweep Operating Surplus -> Yield Instrument"),
    RECALL_TO_OPERATING("Recall Liquidity -> Operating Settlement Cash");

    private final String description;

    SweepDirection(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
