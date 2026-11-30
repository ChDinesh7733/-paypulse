package com.paypulse.payment.ach;

public enum AchReturnCode {
    R01("R01", "Insufficient Funds (NSF)", true, "Available balance below debit amount; eligible for up to 2 automated re-presents within 180 days"),
    R02("R02", "Account Closed", false, "Previously active account has been formally closed by customer or bank; re-present prohibited"),
    R03("R03", "No Account / Unable to Locate Account", false, "Account number does not correspond to an open account at receiving DFI"),
    R04("R04", "Invalid Account Number Structure", false, "Account number fails receiving bank digit checksum or length validation"),
    R07("R07", "Authorization Revoked by Customer", false, "Customer revoked debit authorization; all recurring schedules must cease immediately"),
    R08("R08", "Payment Stopped", false, "Customer placed a formal stop-payment order with the receiving bank"),
    R10("R10", "Customer Advises Not Authorized / Unauthorized Debit", false, "Consumer executed Written Statement of Unauthorized Debit (WSUD); potential $25 penalty"),
    R20("R20", "Non-Transaction Account", false, "ACH debit restricted on account type (e.g. certificates of deposit or loan accounts)"),
    R29("R29", "Corporate Customer Advises Not Authorized", false, "Corporate receiver revoked or did not authorize debit entry under CCD rules");

    private final String code;
    private final String reason;
    private final boolean retryEligible;
    private final String description;

    AchReturnCode(String code, String reason, boolean retryEligible, String description) {
        this.code = code;
        this.reason = reason;
        this.retryEligible = retryEligible;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getReason() {
        return reason;
    }

    public boolean isRetryEligible() {
        return retryEligible;
    }

    public String getDescription() {
        return description;
    }
}
