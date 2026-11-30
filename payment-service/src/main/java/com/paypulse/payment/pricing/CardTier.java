package com.paypulse.payment.pricing;

import java.math.BigDecimal;

/**
 * Card product tiers with distinct interchange rates, regulatory regimes, and scheme assessments.
 */
public enum CardTier {
    US_REGULATED_DEBIT_DURBIN(
        "US Regulated Debit (Durbin Amendment Capped)",
        "Dodd-Frank §1075 statutory cap applies: $0.21 + 0.05% + $0.01 fraud adjustment.",
        true,
        new BigDecimal("0.0005"), // 0.05%
        new BigDecimal("0.22"),   // $0.21 + $0.01
        new BigDecimal("0.0013"), // Scheme assessment: 0.13%
        new BigDecimal("0.0020"), // Processor markup: 0.20%
        new BigDecimal("0.05")    // Processor fixed: $0.05
    ),
    US_EXEMPT_DEBIT(
        "US Exempt Community Bank Debit",
        "Community banks with assets < $10B exempt from Durbin statutory cap.",
        false,
        new BigDecimal("0.0105"), // 1.05%
        new BigDecimal("0.15"),   // $0.15
        new BigDecimal("0.0014"), // Scheme assessment: 0.14%
        new BigDecimal("0.0020"), // Processor markup: 0.20%
        new BigDecimal("0.05")
    ),
    US_CONSUMER_CREDIT(
        "US Consumer Rewards Credit",
        "Standard Visa Signature / Mastercard World consumer credit interchange.",
        false,
        new BigDecimal("0.0185"), // 1.85%
        new BigDecimal("0.10"),   // $0.10
        new BigDecimal("0.0015"), // Scheme assessment: 0.15%
        new BigDecimal("0.0025"), // Processor markup: 0.25%
        new BigDecimal("0.05")
    ),
    US_COMMERCIAL_CORPORATE(
        "US Corporate / Commercial Purchasing Card",
        "Level 3 corporate credit card interchange with enhanced purchasing data.",
        false,
        new BigDecimal("0.0265"), // 2.65%
        new BigDecimal("0.10"),   // $0.10
        new BigDecimal("0.0015"), // Scheme assessment: 0.15%
        new BigDecimal("0.0030"), // Processor markup: 0.30%
        new BigDecimal("0.05")
    ),
    INTERNATIONAL_CROSS_BORDER(
        "International Cross-Border Card",
        "Card issued outside US with cross-border scheme markup and currency conversion.",
        false,
        new BigDecimal("0.0230"), // 2.30%
        new BigDecimal("0.15"),   // $0.15
        new BigDecimal("0.0090"), // Cross-border scheme assessment: 0.90%
        new BigDecimal("0.0035"), // Processor markup: 0.35%
        new BigDecimal("0.05")
    );

    private final String displayName;
    private final String description;
    private final boolean durbinRegulated;
    private final BigDecimal interchangeVariableRate;
    private final BigDecimal interchangeFixedFee;
    private final BigDecimal schemeAssessmentRate;
    private final BigDecimal processorMarkupRate;
    private final BigDecimal processorFixedFee;

    CardTier(
        String displayName,
        String description,
        boolean durbinRegulated,
        BigDecimal interchangeVariableRate,
        BigDecimal interchangeFixedFee,
        BigDecimal schemeAssessmentRate,
        BigDecimal processorMarkupRate,
        BigDecimal processorFixedFee
    ) {
        this.displayName = displayName;
        this.description = description;
        this.durbinRegulated = durbinRegulated;
        this.interchangeVariableRate = interchangeVariableRate;
        this.interchangeFixedFee = interchangeFixedFee;
        this.schemeAssessmentRate = schemeAssessmentRate;
        this.processorMarkupRate = processorMarkupRate;
        this.processorFixedFee = processorFixedFee;
    }

    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public boolean isDurbinRegulated() { return durbinRegulated; }
    public BigDecimal getInterchangeVariableRate() { return interchangeVariableRate; }
    public BigDecimal getInterchangeFixedFee() { return interchangeFixedFee; }
    public BigDecimal getSchemeAssessmentRate() { return schemeAssessmentRate; }
    public BigDecimal getProcessorMarkupRate() { return processorMarkupRate; }
    public BigDecimal getProcessorFixedFee() { return processorFixedFee; }
}
