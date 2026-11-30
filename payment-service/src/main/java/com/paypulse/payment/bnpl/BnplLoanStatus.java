package com.paypulse.payment.bnpl;

public enum BnplLoanStatus {
    SUBMITTED("Submitted for automated underwriting"),
    APPROVED("Underwriting approved, pending down payment capture"),
    ACTIVE("Loan actively serviced with scheduled tranches"),
    DELINQUENT("One or more tranches past due date under active dunning"),
    PAID_OFF("All principal, interest, and fees fully settled"),
    DEFAULTED_WRITTEN_OFF("90+ days past due; moved to bad-debt reserve"),
    REJECTED_UNDERWRITING("Declined due to risk score or DTI policy breach");

    private final String description;

    BnplLoanStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
