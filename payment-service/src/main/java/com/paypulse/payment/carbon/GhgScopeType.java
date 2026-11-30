package com.paypulse.payment.carbon;

/**
 * GHG Protocol Scope classification for corporate and transaction emissions.
 */
public enum GhgScopeType {
    SCOPE_1_DIRECT("Direct Emissions (Combustion, Fleet & Facility Operations)"),
    SCOPE_2_INDIRECT_ENERGY("Indirect Emissions (Purchased Electricity, Cloud Grid Power & Cooling)"),
    SCOPE_3_VALUE_CHAIN("Value Chain Emissions (Purchased Goods, Business Travel, Logistics & Freight)");

    private final String description;

    GhgScopeType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
