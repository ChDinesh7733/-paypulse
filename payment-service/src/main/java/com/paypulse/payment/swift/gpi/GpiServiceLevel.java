package com.paypulse.payment.swift.gpi;

public enum GpiServiceLevel {
    G001_STANDARD_GPI("G001", "Standard SWIFT gpi (End-to-End Tracking, Same-Day Credit, Fee Transparency)"),
    G002_INSTANT_GPI("G002", "SWIFT gpi Instant (Sub-30 Second Cross-Border Domestic Instant Integration)"),
    G004_GPI_PREVAL("G004", "SWIFT Pre-Validation (Account & Name Verification prior to Execution)");

    private final String code;
    private final String description;

    GpiServiceLevel(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }
}
