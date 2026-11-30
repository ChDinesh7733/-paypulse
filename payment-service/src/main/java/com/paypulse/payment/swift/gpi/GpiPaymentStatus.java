package com.paypulse.payment.swift.gpi;

public enum GpiPaymentStatus {
    ACCP_INITIATED("ACCP", "Accepted Customer Profile / Payment Initiated at Originating Bank", false),
    ACSP_IN_TRANSIT("ACSP", "Accepted Settlement in Process / Transiting Intermediary Correspondent", false),
    ACSC_SETTLEMENT_COMPLETED("ACSC", "Accepted Settlement Completed / Credited to Beneficiary with Same-Day Value", true),
    RJCT_REJECTED("RJCT", "Payment Instruction Rejected by Intermediary or Compliance Sanctions", true);

    private final String isoCode;
    private final String description;
    private final boolean terminalState;

    GpiPaymentStatus(String isoCode, String description, boolean terminalState) {
        this.isoCode = isoCode;
        this.description = description;
        this.terminalState = terminalState;
    }

    public String getIsoCode() {
        return isoCode;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTerminalState() {
        return terminalState;
    }
}
