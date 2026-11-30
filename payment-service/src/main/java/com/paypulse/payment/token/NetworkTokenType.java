package com.paypulse.payment.token;

/**
 * Types of EMVCo Network Tokens supported by the platform.
 */
public enum NetworkTokenType {
    APPLE_PAY_DPAN("Apple Pay Device Account Number", "40010030273", "iOS Secure Enclave provisioned token"),
    GOOGLE_PAY_DPAN("Google Pay Device Account Number", "40010075011", "Android StrongBox / Cloud token"),
    CARD_ON_FILE_NETWORK_TOKEN("Merchant Card-on-File Network Token", "40010088921", "E-commerce persistent network token"),
    ECOMMERCE_CLICK_TO_PAY("EMVCo Click to Pay Token", "40010099412", "Unified Click to Pay checkout token");

    private final String description;
    private final String defaultTrid; // Token Requestor ID registered with Visa/Mastercard
    private final String securityDomain;

    NetworkTokenType(String description, String defaultTrid, String securityDomain) {
        this.description = description;
        this.defaultTrid = defaultTrid;
        this.securityDomain = securityDomain;
    }

    public String getDescription() { return description; }
    public String getDefaultTrid() { return defaultTrid; }
    public String getSecurityDomain() { return securityDomain; }
}
