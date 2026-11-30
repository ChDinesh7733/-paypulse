package com.paypulse.payment.risk;

import java.math.BigDecimal;

/**
 * Macroeconomic and systemic shock stress scenarios for Basel III capital and liquidity stress testing.
 */
public enum StressScenario {
    BASELINE_NORMAL(
        "Baseline Normal Operating Conditions",
        "Standard multi-currency volatility (sigma = 12% annualized), normal deposit retention.",
        new BigDecimal("0.12"), // Volatility
        new BigDecimal("0.00"), // Asset price shock
        new BigDecimal("0.00")  // Deposit outflow shock
    ),
    GFC_2008_LEHMAN(
        "2008 Lehman Brothers Liquidity Freeze",
        "Asset prices plunge 35%, credit spreads widen +400bps, volatility spikes to 45%.",
        new BigDecimal("0.45"),
        new BigDecimal("-0.35"),
        new BigDecimal("-0.20")
    ),
    COVID_2020_MELTDOWN(
        "2020 COVID Market Crash & Flash Freeze",
        "Global financial markets plunge, cross-border settlement delay, volatility spikes to 60%.",
        new BigDecimal("0.60"),
        new BigDecimal("-0.28"),
        new BigDecimal("-0.15")
    ),
    SVB_2023_DEPOSIT_RUN(
        "2023 Silicon Valley Bank 42% Rapid Deposit Run",
        "Extreme digital banking run: 42% of uninsured customer deposits withdrawn within 24 hours.",
        new BigDecimal("0.30"),
        new BigDecimal("-0.18"),
        new BigDecimal("-0.42")
    );

    private final String title;
    private final String description;
    private final BigDecimal volatilityAnnualized;
    private final BigDecimal assetShockPercent;
    private final BigDecimal depositOutflowPercent;

    StressScenario(
        String title,
        String description,
        BigDecimal volatilityAnnualized,
        BigDecimal assetShockPercent,
        BigDecimal depositOutflowPercent
    ) {
        this.title = title;
        this.description = description;
        this.volatilityAnnualized = volatilityAnnualized;
        this.assetShockPercent = assetShockPercent;
        this.depositOutflowPercent = depositOutflowPercent;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getVolatilityAnnualized() { return volatilityAnnualized; }
    public BigDecimal getAssetShockPercent() { return assetShockPercent; }
    public BigDecimal getDepositOutflowPercent() { return depositOutflowPercent; }
}
