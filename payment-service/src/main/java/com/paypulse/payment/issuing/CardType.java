package com.paypulse.payment.issuing;

/**
 * Card issuing form factors and authorization modes.
 */
public enum CardType {
    VIRTUAL_SINGLE_USE("Virtual Single-Use Burner Card"),
    VIRTUAL_RECURRING("Virtual Recurring Subscription Card"),
    PHYSICAL_CORPORATE_FLEET("Physical Corporate Fleet Card");

    private final String description;

    CardType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
