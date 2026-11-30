package com.paypulse.payment.openbanking;

/**
 * Open Banking PSD2 / FDX granular permission scopes.
 */
public enum ConsentScope {
    ACCOUNTS_READ("Enumerate customer deposit & credit accounts"),
    BALANCES_READ("Stream real-time available & current balances"),
    TRANSACTIONS_ENRICHED("Ingest and normalize historical transaction feeds"),
    PAYMENT_INITIATION("Single immediate payment initiation authorization");

    private final String description;

    ConsentScope(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
