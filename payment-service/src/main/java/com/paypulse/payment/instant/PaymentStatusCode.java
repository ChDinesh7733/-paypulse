package com.paypulse.payment.instant;

/**
 * ISO 20022 and Instant Clearing Transaction Status Codes.
 */
public enum PaymentStatusCode {
    ACSC("Accepted Settlement Completed", "Final settlement on central clearing rail books completed in real-time."),
    ACCP("Accepted Customer Profile", "Pre-settlement checks passed, awaiting clearing execution."),
    RJCT("Rejected", "Payment failed risk, limit, or regulatory check."),
    PDNG_STIP("Pending Stand-In Authorization", "Core banking delayed or timed out; authorized via STIP switch buffer.");

    private final String title;
    private final String description;

    PaymentStatusCode(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
}
