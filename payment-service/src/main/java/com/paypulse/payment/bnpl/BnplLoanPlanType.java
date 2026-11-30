package com.paypulse.payment.bnpl;

import java.math.BigDecimal;

public enum BnplLoanPlanType {
    PAY_IN_4("Pay in 4 (0% APR)", 4, 14, new BigDecimal("0.00"), "25% down payment immediately, 3 bi-weekly installments"),
    MONTHLY_6_MONTHS("6-Month Fixed APR Financing", 6, 30, new BigDecimal("14.99"), "6 equal monthly amortized installments at 14.99% APR"),
    MONTHLY_12_MONTHS("12-Month Fixed APR Financing", 12, 30, new BigDecimal("19.99"), "12 equal monthly amortized installments at 19.99% APR"),
    MONTHLY_24_MONTHS("24-Month Long-Term Financing", 24, 30, new BigDecimal("21.99"), "24 equal monthly amortized installments at 21.99% APR");

    private final String displayName;
    private final int totalTranches;
    private final int cadenceDays;
    private final BigDecimal annualPercentageRate;
    private final String description;

    BnplLoanPlanType(String displayName, int totalTranches, int cadenceDays, BigDecimal annualPercentageRate, String description) {
        this.displayName = displayName;
        this.totalTranches = totalTranches;
        this.cadenceDays = cadenceDays;
        this.annualPercentageRate = annualPercentageRate;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getTotalTranches() {
        return totalTranches;
    }

    public int getCadenceDays() {
        return cadenceDays;
    }

    public BigDecimal getAnnualPercentageRate() {
        return annualPercentageRate;
    }

    public String getDescription() {
        return description;
    }
}
