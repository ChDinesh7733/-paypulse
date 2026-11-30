package com.paypulse.payment.dispute.scheme;

/**
 * Standard Reason Codes across Visa and Mastercard schemes.
 */
public enum DisputeReasonCode {
    VISA_10_4_FRAUD_CARD_ABSENT(
            "10.4",
            "Other Fraud: Card-Absent Environment",
            SchemeNetwork.VISA_VROL,
            true // Eligible for Compelling Evidence 3.0 deflection
    ),
    VISA_13_1_MERCHANDISE_NOT_RECEIVED(
            "13.1",
            "Merchandise / Services Not Received",
            SchemeNetwork.VISA_VROL,
            false
    ),
    MC_4837_NO_CARDHOLDER_AUTH(
            "4837",
            "No Cardholder Authorization",
            SchemeNetwork.MASTERCARD_MASTERCOM,
            true // Eligible for MasterCom First-Party Trust deflection
    ),
    MC_4853_CARDHOLDER_DISPUTE(
            "4853",
            "Cardholder Dispute - Defective/Not as Described",
            SchemeNetwork.MASTERCARD_MASTERCOM,
            false
    );

    private final String code;
    private final String title;
    private final SchemeNetwork network;
    private final boolean ce30Eligible;

    DisputeReasonCode(String code, String title, SchemeNetwork network, boolean ce30Eligible) {
        this.code = code;
        this.title = title;
        this.network = network;
        this.ce30Eligible = ce30Eligible;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public SchemeNetwork getNetwork() {
        return network;
    }

    public boolean isCe30Eligible() {
        return ce30Eligible;
    }
}
