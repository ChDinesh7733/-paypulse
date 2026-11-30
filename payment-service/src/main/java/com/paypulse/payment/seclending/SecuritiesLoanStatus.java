package com.paypulse.payment.seclending;

/**
 * Lifecycle status of an institutional securities loan under ISLA GMSLA.
 */
public enum SecuritiesLoanStatus {
    ACTIVE("Active securities loan under GMSLA agreement"),
    RECALLED("Recalled by beneficial owner/lender, awaiting T+2 return"),
    TERMINATED_RETURNED("Securities returned and collateral released via DvP"),
    MARGIN_CALLED("Collateralization fell below threshold, margin call issued"),
    BUY_IN_DEFAULT("Borrower failed to return on recall, open-market buy-in executed");

    private final String description;

    SecuritiesLoanStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
