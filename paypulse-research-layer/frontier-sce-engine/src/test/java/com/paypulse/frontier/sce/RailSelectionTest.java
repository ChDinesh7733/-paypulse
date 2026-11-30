package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.model.AssetProfile;
import com.paypulse.frontier.sce.model.RailType;
import com.paypulse.frontier.sce.service.SceEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("SCE Asset-Profile-Aware Rail Selection Engine Tests")
class RailSelectionTest {

    private final SceEngineService sceService = new SceEngineService(null, null, null);

    @Test
    @DisplayName("Tokenized securities and wholesale CBDC must select DLT Programmable rail")
    void shouldSelectDltForTokenizedAssets() {
        AssetProfile profile = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.TOKENIZED_SECURITY)
                .currency("USD")
                .amount(new BigDecimal("1000000.00"))
                .finalityRequirement(AssetProfile.FinalityRequirement.ATOMIC_DETERMINISTIC)
                .build();

        RailType selected = sceService.selectOptimalRail(profile, null);
        assertEquals(RailType.DLT_PROGRAMMABLE_CBDC, selected);
    }

    @Test
    @DisplayName("High value wholesale institutional fiat must select RTGS")
    void shouldSelectRtgsForHighValueFiat() {
        AssetProfile profileInr = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.FIAT)
                .currency("INR")
                .amount(new BigDecimal("2500000.00")) // > 2,00,000 INR
                .corridor("DOMESTIC-INR")
                .build();

        RailType selectedInr = sceService.selectOptimalRail(profileInr, null);
        assertEquals(RailType.RTGS_INSTITUTIONAL, selectedInr);

        AssetProfile profileUsd = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.FIAT)
                .currency("USD")
                .amount(new BigDecimal("250000.00")) // > 100,000 USD
                .corridor("DOMESTIC-USD")
                .build();

        RailType selectedUsd = sceService.selectOptimalRail(profileUsd, null);
        assertEquals(RailType.RTGS_INSTITUTIONAL, selectedUsd);
    }

    @Test
    @DisplayName("Cross-border sovereign atomic corridors must select Bridgeless CLIP")
    void shouldSelectClipForCrossBorderAtomicCorridors() {
        AssetProfile profile = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.FIAT)
                .currency("USD")
                .amount(new BigDecimal("50000.00"))
                .corridor("USD-SGD")
                .finalityRequirement(AssetProfile.FinalityRequirement.ATOMIC_DETERMINISTIC)
                .build();

        RailType selected = sceService.selectOptimalRail(profile, null);
        assertEquals(RailType.BRIDGELESS_CLIP_LEDGER, selected);
    }

    @Test
    @DisplayName("Retail sub-second transactions must select Fast Payment System")
    void shouldSelectFastPaymentForRetail() {
        AssetProfile profile = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.FIAT)
                .currency("INR")
                .amount(new BigDecimal("500.00"))
                .corridor("DOMESTIC-INR")
                .finalityRequirement(AssetProfile.FinalityRequirement.INSTANT_STOCHASTIC)
                .build();

        RailType selected = sceService.selectOptimalRail(profile, null);
        assertEquals(RailType.FAST_PAYMENT_SYSTEM, selected);
    }
}
