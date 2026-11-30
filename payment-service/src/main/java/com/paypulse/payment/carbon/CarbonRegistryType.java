package com.paypulse.payment.carbon;

/**
 * Global accredited carbon credit registries.
 */
public enum CarbonRegistryType {
    VERRA_VCS("Verra Verified Carbon Standard (VCS)", "VCS"),
    GOLD_STANDARD("Gold Standard for the Global Goals (GS4GG)", "GS"),
    PURO_EARTH("Puro.earth Engineered Removal Standard", "PURO"),
    AMERICAN_CARBON_REGISTRY("American Carbon Registry (ACR)", "ACR");

    private final String description;
    private final String code;

    CarbonRegistryType(String description, String code) {
        this.description = description;
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public String getCode() {
        return code;
    }
}
