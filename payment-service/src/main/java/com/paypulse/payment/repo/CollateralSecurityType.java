package com.paypulse.payment.repo;

/**
 * Regulatory Basel III HQLA classification and eligible collateral types for SIFMA GMRA Repurchase Agreements.
 */
public enum CollateralSecurityType {
    /** Level 1 HQLA (0-1Y Maturity) - Standard 2.0% Regulatory Haircut */
    US_TREASURY_BILL,

    /** Level 1 HQLA (5-10Y Maturity) - Standard 3.0% Regulatory Haircut */
    US_TREASURY_BOND_10Y,

    /** Level 1 HQLA (AAA Sovereign Sovereign Debt) - Standard 2.5% Regulatory Haircut */
    GERMAN_BUND,

    /** Level 2A HQLA (Investment Grade Corporate Bonds) - Standard 6.0% Regulatory Haircut */
    AAA_CORPORATE_BOND,

    /** Level 2B HQLA (High-Yield / Structured Credit) - Standard 12.0% Regulatory Haircut */
    HIGH_YIELD_BOND
}
