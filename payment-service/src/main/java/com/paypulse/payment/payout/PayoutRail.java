package com.paypulse.payment.payout;

/**
 * Payout clearing rails for merchant fund disbursements.
 */
public enum PayoutRail {
    VISA_DIRECT_OCT("Visa Direct Push-to-Card (OCT MTI 0200)", "Instant (< 30 sec)", 1.5, 0.50),
    MASTERCARD_SEND("Mastercard Send Payment Transfer", "Instant (< 30 sec)", 1.5, 0.50),
    FEDNOW_RTP("Federal Reserve FedNow Real-Time Rail", "Instant (< 5 sec)", 0.0, 0.25),
    STANDARD_ACH_T1("Standard NACHA ACH Batch", "Next Day (T+1)", 0.0, 0.00),
    SEPA_INSTANT("EBA SEPA Instant Credit Transfer", "Instant (< 10 sec)", 0.0, 0.20);

    private final String description;
    private final String settlementSla;
    private final double feePercentage;
    private final double flatFeeUsd;

    PayoutRail(String description, String settlementSla, double feePercentage, double flatFeeUsd) {
        this.description = description;
        this.settlementSla = settlementSla;
        this.feePercentage = feePercentage;
        this.flatFeeUsd = flatFeeUsd;
    }

    public String getDescription() {
        return description;
    }

    public String getSettlementSla() {
        return settlementSla;
    }

    public double getFeePercentage() {
        return feePercentage;
    }

    public double getFlatFeeUsd() {
        return flatFeeUsd;
    }
}
