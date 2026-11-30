package com.paypulse.frontier.sce.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetProfile {

    public enum AssetClass {
        FIAT,
        CBDC_WHOLESALE,
        CBDC_RETAIL,
        TOKENIZED_SECURITY,
        STABLECOIN
    }

    public enum FinalityRequirement {
        INSTANT_STOCHASTIC,
        ATOMIC_DETERMINISTIC,
        BATCH_DEFERRED
    }

    public enum Jurisdiction {
        RBI_INDIA,
        MAS_SINGAPORE,
        EU_MICA,
        US_FINCEN
    }

    private AssetClass assetClass;
    private String currency;
    private BigDecimal amount;
    private String corridor; // e.g. "INR-USD", "EUR-USD", "DOMESTIC-INR"
    private FinalityRequirement finalityRequirement;
    private long targetLatencyMs;
    private Jurisdiction counterpartyJurisdiction;
}
