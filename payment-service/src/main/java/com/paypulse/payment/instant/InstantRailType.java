package com.paypulse.payment.instant;

/**
 * Global direct real-time instant payment clearing rails.
 */
public enum InstantRailType {
    FEDNOW_US("Federal Reserve FedNow Service", "FEDNOW", "USD", 500),
    UPI_INDIA("Unified Payments Interface (UPI 2.0)", "UPI", "INR", 350),
    SEPA_INSTANT_EU("SEPA Instant Credit Transfer (SCT Inst)", "SCT_INST", "EUR", 500),
    PIX_BRAZIL("Banco Central do Brasil Pix", "PIX", "BRL", 400);

    private final String description;
    private final String railCode;
    private final String defaultCurrency;
    private final int slaTargetMs;

    InstantRailType(String description, String railCode, String defaultCurrency, int slaTargetMs) {
        this.description = description;
        this.railCode = railCode;
        this.defaultCurrency = defaultCurrency;
        this.slaTargetMs = slaTargetMs;
    }

    public String getDescription() { return description; }
    public String getRailCode() { return railCode; }
    public String getDefaultCurrency() { return defaultCurrency; }
    public int getSlaTargetMs() { return slaTargetMs; }
}
