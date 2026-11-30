package com.paypulse.payment.zkp;

/**
 * Institutional Verifiable Credential types supported by PayPulse ZKP Engine.
 * Enables counterparties to selectively disclose regulatory compliance without exposing raw PII.
 */
public enum ZkCredentialType {
    ACCREDITED_INVESTOR_STATUS(
            "Accredited Investor Status",
            "Verified net worth >= $1,000,000 or annual income >= $200,000 without revealing financial statements"
    ),
    LEGAL_AGE_THRESHOLD(
            "Legal Age Threshold",
            "Verified age >= 21 years without disclosing date of birth or government identity documents"
    ),
    SANCTIONS_FREE_ATTESTATION(
            "Sanctions-Free Screening Attestation",
            "Verified zero hits across OFAC, UN, EU, and PEP databases without exposing passport or tax numbers"
    ),
    TAX_RESIDENCY_JURISDICTION(
            "Tax Residency Compliance",
            "Verified tax residency within FATCA / CRS compliant G7 jurisdiction without disclosing Tax ID / SSN"
    ),
    AML_SOURCE_OF_FUNDS_SCORE(
            "AML Clean Funds Provenance",
            "Verified clean liquidity provenance score >= 85/100 without disclosing banking counterparty history"
    );

    private final String displayName;
    private final String description;

    ZkCredentialType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
