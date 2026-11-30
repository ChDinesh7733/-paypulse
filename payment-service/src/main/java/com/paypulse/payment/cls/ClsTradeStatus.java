package com.paypulse.payment.cls;

/**
 * Lifecycle status of a CLS Foreign Exchange Trade Instruction.
 */
public enum ClsTradeStatus {
    SUBMITTED("Instruction submitted, awaiting counterparty match"),
    MATCHED("Dual-sided instructions matched and validated"),
    SETTLED_PVP("Settled with atomic Payment-versus-Payment finality"),
    REJECTED("Instruction rejected due to validation failure or mismatch"),
    COMPRESSED("Trade eliminated via multilateral portfolio compression"),
    SHORTFALL_HELD("Settlement held in escrow due to member pay-in shortfall");

    private final String description;

    ClsTradeStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
