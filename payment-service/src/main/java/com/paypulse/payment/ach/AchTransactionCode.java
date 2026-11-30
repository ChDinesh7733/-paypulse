package com.paypulse.payment.ach;

public enum AchTransactionCode {
    CHECKING_CREDIT("22", "Demand Deposit / Checking Credit (Deposit)"),
    CHECKING_DEBIT("27", "Demand Deposit / Checking Debit (Withdrawal)"),
    SAVINGS_CREDIT("32", "Savings Account Credit (Deposit)"),
    SAVINGS_DEBIT("37", "Savings Account Debit (Withdrawal)"),
    PRENOTE_CHECKING_CREDIT("23", "Automated Prenote Checking Credit ($0.00 Verification)"),
    PRENOTE_CHECKING_DEBIT("28", "Automated Prenote Checking Debit ($0.00 Verification)");

    private final String code;
    private final String description;

    AchTransactionCode(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public boolean isDebit() {
        return this == CHECKING_DEBIT || this == SAVINGS_DEBIT || this == PRENOTE_CHECKING_DEBIT;
    }

    public boolean isPrenote() {
        return this == PRENOTE_CHECKING_CREDIT || this == PRENOTE_CHECKING_DEBIT;
    }
}
