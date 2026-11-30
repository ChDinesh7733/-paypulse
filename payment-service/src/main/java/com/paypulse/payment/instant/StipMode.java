package com.paypulse.payment.instant;

/**
 * Clearing execution path: Direct participant authorization vs Central Switch Stand-In Processing.
 */
public enum StipMode {
    DIRECT_BANK_AUTHORIZATION("Direct Participant Bank Authorized", "Direct round-trip core banking execution within SLA threshold."),
    STIP_STAND_IN_ACTIVE("Central Switch Stand-In Processing (STIP)", "Bank latency exceeded 300ms SLA or degraded; central switch authorized against liquidity reserve.");

    private final String displayName;
    private final String explanation;

    StipMode(String displayName, String explanation) {
        this.displayName = displayName;
        this.explanation = explanation;
    }

    public String getDisplayName() { return displayName; }
    public String getExplanation() { return explanation; }
}
