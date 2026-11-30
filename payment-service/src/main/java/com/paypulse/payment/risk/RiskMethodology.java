package com.paypulse.payment.risk;

/**
 * Methodologies for computing Value-at-Risk (VaR).
 */
public enum RiskMethodology {
    PARAMETRIC("Parametric Variance-Covariance", "Analytical normal distribution model (Z * sigma * sqrt(t))"),
    HISTORICAL_SIMULATION("Historical Simulation", "Non-parametric empirical loss distribution across 250 daily return vectors"),
    MONTE_CARLO("Monte Carlo Stochastic Simulation", "10,000 Geometric Brownian Motion stochastic simulation paths");

    private final String title;
    private final String description;

    RiskMethodology(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
}
