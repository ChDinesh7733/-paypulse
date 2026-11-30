package com.paypulse.payment.simm;

import java.math.BigDecimal;

/**
 * BCBS-IOSCO ISDA SIMM Asset Classes and regulatory risk weights.
 */
public enum SimmAssetClass {
    INTEREST_RATE("Interest Rate Swaps & Curves", new BigDecimal("0.052"), new BigDecimal("0.50")),
    FOREIGN_EXCHANGE("FX Forwards & Options", new BigDecimal("0.075"), new BigDecimal("0.60")),
    EQUITY("Equities & Total Return Swaps", new BigDecimal("0.160"), new BigDecimal("0.65")),
    COMMODITY("Commodity Derivatives", new BigDecimal("0.200"), new BigDecimal("0.40")),
    CREDIT("Credit Default Swaps & Indices", new BigDecimal("0.110"), new BigDecimal("0.50"));

    private final String description;
    private final BigDecimal regulatoryRiskWeight;
    private final BigDecimal intraClassCorrelation;

    SimmAssetClass(String description, BigDecimal regulatoryRiskWeight, BigDecimal intraClassCorrelation) {
        this.description = description;
        this.regulatoryRiskWeight = regulatoryRiskWeight;
        this.intraClassCorrelation = intraClassCorrelation;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getRegulatoryRiskWeight() {
        return regulatoryRiskWeight;
    }

    public BigDecimal getIntraClassCorrelation() {
        return intraClassCorrelation;
    }
}
