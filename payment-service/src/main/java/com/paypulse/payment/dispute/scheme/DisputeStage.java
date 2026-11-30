package com.paypulse.payment.dispute.scheme;

/**
 * Sequential arbitration stages in the scheme dispute lifecycle.
 */
public enum DisputeStage {
    INQUIRY_PRE_DISPUTE("Inquiry / Pre-Dispute Deflection Alert"),
    FIRST_CHARGEBACK("First Chargeback (Provisional Escrow Debit)"),
    REPRESENTMENT_SUBMITTED("Representment Evidence Submitted to Scheme"),
    PRE_ARBITRATION("Pre-Arbitration / Issuer Rebuttal Review"),
    SCHEME_ARBITRATION("Scheme Arbitration Committee In Review"),
    RESOLVED_MERCHANT_WON("Resolved: Merchant Won (Liability Reversed, Funds Restored)"),
    RESOLVED_ISSUER_WON("Resolved: Issuer Won (Chargeback Upheld, Escrow Forfeited)");

    private final String stageLabel;

    DisputeStage(String stageLabel) {
        this.stageLabel = stageLabel;
    }

    public String getStageLabel() {
        return stageLabel;
    }
}
