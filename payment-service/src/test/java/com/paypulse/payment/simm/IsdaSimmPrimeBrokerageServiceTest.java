package com.paypulse.payment.simm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 47: Institutional Cross-Asset Synthetic Prime Brokerage & ISDA SIMM Engine Tests")
class IsdaSimmPrimeBrokerageServiceTest {

    private IsdaSimmPrimeBrokerageService service;

    @BeforeEach
    void setUp() {
        service = new IsdaSimmPrimeBrokerageService();
        service.init();
    }

    @Test
    @DisplayName("1. Verify baseline synthetic positions seeding & delta sensitivity extraction")
    void testInitialPositionsSeeded() {
        Collection<SyntheticPositionRecord> positions = service.getPositions();
        assertEquals(5, positions.size());

        SyntheticPositionRecord spx = positions.stream()
                .filter(p -> "POS-SPX-01".equals(p.positionId()))
                .findFirst().orElseThrow();

        assertEquals("HEDGE-CITADEL-ALPHA", spx.accountId());
        assertEquals(SimmAssetClass.EQUITY, spx.assetClass());
        assertEquals("LONG", spx.direction());
        assertEquals(new BigDecimal("100000000.00"), spx.notionalUsd());
        assertEquals(new BigDecimal("100000000.00"), spx.deltaSensitivityUsd());
    }

    @Test
    @DisplayName("2. Test ISDA SIMM correlation netting discount invariant (Net IM < Gross Margin)")
    void testSimmCorrelationNettingInvariant() {
        SimmMarginRequirement citadel = service.calculateSimmMargin("HEDGE-CITADEL-ALPHA");

        assertNotNull(citadel);
        assertTrue(citadel.grossUnnettedMarginUsd().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(citadel.simmNetInitialMarginUsd().compareTo(BigDecimal.ZERO) > 0);
        // Core Invariant: Net IM must be strictly less than Gross Unnetted Margin
        assertTrue(citadel.simmNetInitialMarginUsd().compareTo(citadel.grossUnnettedMarginUsd()) < 0,
                "ISDA SIMM Net IM must be strictly lower than Gross Margin due to correlation offset");
        assertTrue(citadel.nettingBenefitUsd().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("3. Verify hedged equity relative value book achieves >= 40% margin netting reduction")
    void testEquityHedgedBookAchievesOverFortyPercentDiscount() {
        // Citadel is Long $100M S&P 500 TRS, Short $80M QQQ Tech Basket with rho = 0.65
        SimmMarginRequirement citadel = service.calculateSimmMargin("HEDGE-CITADEL-ALPHA");

        assertNotNull(citadel);
        assertTrue(citadel.nettingDiscountPercent().compareTo(new BigDecimal("40.00")) >= 0,
                "Correlation netting discount must be >= 40.0%. Actual: " + citadel.nettingDiscountPercent() + "%");
        assertEquals("HEALTHY", citadel.marginHealthStatus());
    }

    @Test
    @DisplayName("4. Test cross-asset multi-curve IRS curve netting (10Y vs 2Y SOFR curve steepener)")
    void testCrossAssetMultiCurveIrsNetting() {
        SimmMarginRequirement millennium = service.calculateSimmMargin("HEDGE-MILLENNIUM-MACRO");

        assertNotNull(millennium);
        assertTrue(millennium.simmNetInitialMarginUsd().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(millennium.nettingBenefitUsd().compareTo(BigDecimal.ZERO) > 0);
        assertEquals("HEALTHY", millennium.marginHealthStatus());
    }

    @Test
    @DisplayName("5. Test booking a new synthetic equity TRS position")
    void testOpenNewSyntheticEquityTrsPosition() {
        OpenSyntheticPositionRequest req = new OpenSyntheticPositionRequest(
                "POS-TEST-NVDA",
                "HEDGE-POINT72-QUANT",
                SyntheticContractType.TOTAL_RETURN_SWAP_EQUITY,
                SimmAssetClass.EQUITY,
                "NVDA-TRS",
                "LONG",
                new BigDecimal("30000000.00"),
                new BigDecimal("120.00")
        );

        SyntheticPositionRecord booked = service.openPosition(req);

        assertNotNull(booked);
        assertEquals("POS-TEST-NVDA", booked.positionId());
        assertEquals("HEDGE-POINT72-QUANT", booked.accountId());
        assertEquals(new BigDecimal("30000000.00"), booked.deltaSensitivityUsd());

        SimmMarginRequirement point72 = service.calculateSimmMargin("HEDGE-POINT72-QUANT");
        // 30M * 16% = 4.8M
        assertEquals(new BigDecimal("4800000.00"), point72.simmNetInitialMarginUsd());
    }

    @Test
    @DisplayName("6. Test Mark-to-Market price shock adjusting unrealized PnL and variation margin")
    void testMarkToMarketPriceShockCalculatesPnl() {
        // Shock SPX from 5000 to 5200 (+4.0%)
        // Return = (5200 - 5000) / 5000 = +0.04 -> PnL = $100M * 0.04 = $4,000,000.00
        List<SyntheticPositionRecord> updated = service.applyPriceShock("SPX-500-TRS", new BigDecimal("5200.00"));

        assertFalse(updated.isEmpty());
        SyntheticPositionRecord spx = updated.get(0);
        assertEquals(new BigDecimal("5200.0000"), spx.currentPrice());
        assertEquals(new BigDecimal("4000000.00"), spx.unrealizedPnlUsd());
    }

    @Test
    @DisplayName("7. Test severe market shock triggering variation margin deficit and margin call")
    void testMarginCallTriggeredOnDeficit() {
        // Crash SPX by 40% from 5000 to 3000 -> Loss of $40,000,000.00 on Long $100M TRS
        service.applyPriceShock("SPX-500-TRS", new BigDecimal("3000.00"));

        SimmMarginRequirement citadel = service.calculateSimmMargin("HEDGE-CITADEL-ALPHA");
        assertTrue(citadel.variationMarginUsd().compareTo(BigDecimal.ZERO) > 0);
        // Pledged collateral ($25M) is less than total requirement ($12M + $40M = $52M)
        assertTrue(citadel.marginHealthStatus().contains("MARGIN_CALL") || citadel.marginHealthStatus().contains("DEFICIT"));
    }

    @Test
    @DisplayName("8. Test desk stats reporting and state reset")
    void testClearinghouseStatsAndReset() {
        Map<String, Object> stats = service.getPrimeStats();
        assertNotNull(stats);
        assertTrue(((BigDecimal) stats.get("totalSyntheticNotionalUsd")).compareTo(BigDecimal.ZERO) > 0);
        assertTrue(((BigDecimal) stats.get("overallNettingDiscountPercent")).compareTo(BigDecimal.ZERO) > 0);

        service.reset();
        Map<String, Object> resetStats = service.getPrimeStats();
        assertEquals(5, resetStats.get("totalPositionsCount"));
    }
}
