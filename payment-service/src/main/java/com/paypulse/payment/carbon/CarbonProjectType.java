package com.paypulse.payment.carbon;

/**
 * Types of accredited carbon offset and carbon removal methodologies.
 */
public enum CarbonProjectType {
    DIRECT_AIR_CAPTURE("Technological Direct Air Capture & Basalt Mineralization"),
    MANGROVE_BLUE_CARBON("Coastal Mangrove & Tidal Wetland Sequestration"),
    BIOCHAR_REMOVAL("High-Temperature Biomass Pyrolysis Soil Sequestration"),
    RENEWABLE_GRID("Utility-Scale Renewable Wind & Solar Displacement");

    private final String description;

    CarbonProjectType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
