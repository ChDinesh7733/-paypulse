package com.paypulse.payment.issuing.b2b;

public enum B2bCardStatus {
    ACTIVE("Card active for authorization"),
    FROZEN("Card temporarily locked by finance admin"),
    BURNED_TERMINATED("Card permanently destroyed after single-use execution"),
    EXPIRED("Card passed validity date");

    private final String description;

    B2bCardStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public boolean isAuthorizable() {
        return this == ACTIVE;
    }
}
