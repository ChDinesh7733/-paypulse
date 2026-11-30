package com.paypulse.payment.dispute.scheme;

/**
 * Global card scheme dispute networks.
 */
public enum SchemeNetwork {
    VISA_VROL("Visa Resolve Online (VROL)", "VISA"),
    MASTERCARD_MASTERCOM("Mastercard MasterCom Dispute Administration", "MASTERCARD"),
    RUPAY_DMS("RuPay Dispute Management System", "RUPAY"),
    AMEX_DISPUTE("American Express Dispute Network", "AMEX");

    private final String description;
    private final String networkCode;

    SchemeNetwork(String description, String networkCode) {
        this.description = description;
        this.networkCode = networkCode;
    }

    public String getDescription() {
        return description;
    }

    public String getNetworkCode() {
        return networkCode;
    }
}
