package com.paypulse.payment.token;

/**
 * Lifecycle states of an EMVCo Network Token.
 */
public enum TokenLifecycleState {
    PROVISIONED("Token provisioned, awaiting activation"),
    ACTIVE("Token active for authorization and cryptogram verification"),
    SUSPENDED("Token temporarily suspended by cardholder or issuer"),
    DELETED("Token permanently terminated and purged from wallet");

    private final String description;

    TokenLifecycleState(String description) {
        this.description = description;
    }

    public String getDescription() { return description; }
}
