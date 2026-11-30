package com.paypulse.payment.seclending;

import java.math.BigDecimal;

/**
 * Eligible collateral categories under ISLA GMSLA and Basel III HQLA rules.
 */
public enum SecuritiesCollateralType {
    CASH_USD("USD Cash Collateral", new BigDecimal("0.0"), 525, "CASH"),
    US_TREASURY_HQLA1("US Treasury Bills/Bonds (Level 1 HQLA)", new BigDecimal("2.0"), 45, "LEVEL_1_HQLA"),
    GERMAN_BUND_HQLA1("German Bund Sovereign Debt (Level 1 HQLA)", new BigDecimal("2.5"), 50, "LEVEL_1_HQLA"),
    IG_CORP_BOND_HQLA2A("Investment Grade Corporate Bonds (Level 2A HQLA)", new BigDecimal("8.0"), 95, "LEVEL_2A_HQLA"),
    EQUITY_BASKET("Main Index Equity Basket (Non-HQLA)", new BigDecimal("15.0"), 180, "NON_HQLA");

    private final String description;
    private final BigDecimal haircutPercent;
    private final int annualOpportunityCostBps;
    private final String hqlaClassification;

    SecuritiesCollateralType(String description, BigDecimal haircutPercent, int annualOpportunityCostBps, String hqlaClassification) {
        this.description = description;
        this.haircutPercent = haircutPercent;
        this.annualOpportunityCostBps = annualOpportunityCostBps;
        this.hqlaClassification = hqlaClassification;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getHaircutPercent() {
        return haircutPercent;
    }

    public int getAnnualOpportunityCostBps() {
        return annualOpportunityCostBps;
    }

    public String getHqlaClassification() {
        return hqlaClassification;
    }
}
