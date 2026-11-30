package com.paypulse.payment.tax;

public enum TinVerificationStatus {
    VERIFIED_W9("W-9 Form Verified & TIN Matched via IRS e-Services", 0),
    UNVERIFIED_MISSING_TIN("Missing Form W-9 / No TIN Provided", 2400),
    B_NOTICE_MISMATCH("IRS CP2100 / CP2100A Notice: TIN and Legal Name Mismatch", 2400),
    INDIA_PAN_VALID("PAN Validated via NSDL / Protean", 100),
    INDIA_PAN_MISSING("PAN Missing / Inoperative (Higher Section 206AA TDS)", 500);

    private final String description;
    private final int statutoryRateBps;

    TinVerificationStatus(String description, int statutoryRateBps) {
        this.description = description;
        this.statutoryRateBps = statutoryRateBps;
    }

    public String getDescription() {
        return description;
    }

    public int getStatutoryRateBps() {
        return statutoryRateBps;
    }

    public boolean isBackupWithholdingMandatory() {
        return statutoryRateBps > 100;
    }
}
