package com.paypulse.payment.issuing.b2b;

public enum B2bCardType {
    SINGLE_USE_BURNER("Single-Use Burner (Auto-terminates after 1 authorization)", true, false),
    MERCHANT_LOCKED_GHOST("Merchant-Locked Ghost Card (Strictly bound to 1 vendor descriptor)", false, true),
    RECURRING_SAAS_SUBSCRIPTION("Recurring SaaS Subscription (Monthly spend envelope)", false, false),
    DEPARTMENTAL_EXPENSE("Departmental General Expense (Multi-user team budget)", false, false);

    private final String description;
    private final boolean autoBurnOnAuth;
    private final boolean merchantLockMandatory;

    B2bCardType(String description, boolean autoBurnOnAuth, boolean merchantLockMandatory) {
        this.description = description;
        this.autoBurnOnAuth = autoBurnOnAuth;
        this.merchantLockMandatory = merchantLockMandatory;
    }

    public String getDescription() {
        return description;
    }

    public boolean isAutoBurnOnAuth() {
        return autoBurnOnAuth;
    }

    public boolean isMerchantLockMandatory() {
        return merchantLockMandatory;
    }
}
