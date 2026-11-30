package com.paypulse.payment.bnpl;

public enum BnplTrancheStatus {
    PENDING("Awaiting loan activation"),
    SCHEDULED("Scheduled for future automated deduction"),
    PAID("Installment successfully settled"),
    OVERDUE("Payment failed or grace period expired"),
    DUNNING_RETRY("In active waterfall retry recovery"),
    WRITTEN_OFF("Delinquency threshold breached, written off");

    private final String description;

    BnplTrancheStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
