package com.paypulse.payment.simm;

/**
 * Prime brokerage synthetic contract derivative types.
 */
public enum SyntheticContractType {
    TOTAL_RETURN_SWAP_EQUITY("Synthetic Equity Total Return Swap (TRS)"),
    NON_DELIVERABLE_FORWARD_FX("Cross-Border FX Non-Deliverable Forward (NDF)"),
    SOFR_INTEREST_RATE_SWAP("Synthetic Benchmark SOFR Fixed-Floating Swap"),
    SYNTHETIC_BASKET("Custom Multi-Asset Algorithmic Synthetic Basket");

    private final String description;

    SyntheticContractType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
