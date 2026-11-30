package com.paypulse.payment.tax;

public enum TaxJurisdiction {
    IRS_US_1099K("United States Internal Revenue Service (IRC § 6050W / § 3406)", "USD", 2400),
    INDIA_IT_194O("India Income Tax Dept - E-Commerce TDS (Section 194-O)", "INR", 100),
    EU_VAT_OSS("European Union One-Stop-Shop VAT Directive", "EUR", 0);

    private final String description;
    private final String defaultCurrency;
    private final int defaultBackupRateBps; // basis points (2400 = 24.00%)

    TaxJurisdiction(String description, String defaultCurrency, int defaultBackupRateBps) {
        this.description = description;
        this.defaultCurrency = defaultCurrency;
        this.defaultBackupRateBps = defaultBackupRateBps;
    }

    public String getDescription() {
        return description;
    }

    public String getDefaultCurrency() {
        return defaultCurrency;
    }

    public int getDefaultBackupRateBps() {
        return defaultBackupRateBps;
    }
}
