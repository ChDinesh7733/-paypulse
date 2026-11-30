package com.paypulse.payment.carbon;

import java.math.BigDecimal;

/**
 * Verified carbon project inventory batch.
 */
public record CarbonProjectBatch(
        String projectId,
        String projectName,
        CarbonRegistryType registry,
        CarbonProjectType projectType,
        int vintageYear,
        BigDecimal availableTonnes,
        BigDecimal retiredTonnes,
        BigDecimal pricePerTonneUsd,
        int permanenceYears,
        String countryCode
) {}
