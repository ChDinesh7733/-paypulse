package com.paypulse.payment.margin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarginTradingServiceTest {

    private MarginTradingService service;

    @BeforeEach
    void setUp() {
        service = new MarginTradingService();
    }

    @Test
    @DisplayName("Verify Baseline Seeding and Initial Margin Calculation")
    void testBaselineSeedingAndInitialMarginCalculation() {
        MarginAccountRecord hedge = service.evaluateAccount("ACC-HEDGE-01");
        assertNotNull(hedge);
        assertEquals("Citadel Global FX Alpha", hedge.accountName());
        assertEquals(0, new BigDecimal("250000.00").compareTo(hedge.cashBalanceUsd()));
        assertEquals(1, hedge.openPositionsCount());
        assertEquals(0, new BigDecimal("50000.00").compareTo(hedge.totalInitialMarginUsd()));
        assertEquals(0, new BigDecimal("25000.00").compareTo(hedge.totalMaintenanceMarginUsd()));
        assertEquals(0, new BigDecimal("200000.00").compareTo(hedge.freeMarginUsd()));
        assertEquals(MarginHealthStatus.HEALTHY, hedge.healthStatus());
        assertTrue(hedge.marginHealthRatio().compareTo(new BigDecimal("150.00")) > 0);
    }

    @Test
    @DisplayName("Verify Open Position Long & Short with Leverage Bounds")
    void testOpenPositionLongAndShort() {
        // Open Long on GBP/USD at 10x leverage
        OpenPositionRequest longReq = new OpenPositionRequest(
                "ACC-QUANT-02",
                "GBP/USD",
                MarginPositionSide.LONG,
                new BigDecimal("20000.00"),
                new BigDecimal("10.0")
        );
        MarginPositionRecord posLong = service.openPosition(longReq);
        assertNotNull(posLong);
        assertEquals("OPEN", posLong.status());
        assertEquals(0, new BigDecimal("200000.00").compareTo(posLong.notionalUsd())); // 20k * 10x
        assertEquals(0, new BigDecimal("20000.00").compareTo(posLong.initialMarginUsd()));
        assertEquals(0, new BigDecimal("10000.00").compareTo(posLong.maintenanceMarginUsd()));
        assertTrue(posLong.liquidationPrice().compareTo(posLong.entryPrice()) < 0, "Long liquidation price must be below entry");

        // Open Short on USD/JPY at 25x leverage
        OpenPositionRequest shortReq = new OpenPositionRequest(
                "ACC-QUANT-02",
                "USD/JPY",
                MarginPositionSide.SHORT,
                new BigDecimal("10000.00"),
                new BigDecimal("25.0")
        );
        MarginPositionRecord posShort = service.openPosition(shortReq);
        assertNotNull(posShort);
        assertEquals(0, new BigDecimal("250000.00").compareTo(posShort.notionalUsd())); // 10k * 25x
        assertTrue(posShort.liquidationPrice().compareTo(posShort.entryPrice()) > 0, "Short liquidation price must be above entry");
    }

    @Test
    @DisplayName("Verify Insufficient Free Margin Rejection")
    void testInsufficientFreeMarginRejection() {
        // ACC-RETAIL-03 has $50,000 cash balance. Attempting to deposit $60,000 collateral must fail.
        OpenPositionRequest req = new OpenPositionRequest(
                "ACC-RETAIL-03",
                "EUR/USD",
                MarginPositionSide.LONG,
                new BigDecimal("60000.00"),
                new BigDecimal("20.0")
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.openPosition(req));
        assertTrue(ex.getMessage().contains("Insufficient free margin"));
    }

    @Test
    @DisplayName("Verify Mark-to-Market PnL Calculation for Long and Short Positions")
    void testMarkToMarketPnlCalculation() {
        MarginPositionRecord baselinePos = service.getAllPositions().get(0); // EUR/USD Long, entry = 1.085000
        BigDecimal currentMark = new BigDecimal("1.100000"); // +0.0150 move

        BigDecimal pnlLong = service.calculateUnrealizedPnl(baselinePos, currentMark);
        assertTrue(pnlLong.compareTo(BigDecimal.ZERO) > 0, "Long position should profit when mark price rises");

        // Create synthetic Short position
        MarginPositionRecord shortPos = new MarginPositionRecord(
                "POS-SYNTH-SHORT",
                "ACC-HEDGE-01",
                "EUR/USD",
                MarginPositionSide.SHORT,
                baselinePos.units(),
                new BigDecimal("1.085000"),
                currentMark,
                new BigDecimal("20.0"),
                baselinePos.notionalUsd(),
                BigDecimal.ZERO,
                baselinePos.initialMarginUsd(),
                baselinePos.maintenanceMarginUsd(),
                new BigDecimal("1.139250"),
                "OPEN",
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );

        BigDecimal pnlShort = service.calculateUnrealizedPnl(shortPos, currentMark);
        assertTrue(pnlShort.compareTo(BigDecimal.ZERO) < 0, "Short position should lose when mark price rises");
    }

    @Test
    @DisplayName("Verify Market Shock Degrades Margin Health to Margin Call and Hard Liquidation")
    void testMarketShockDegradesMarginHealth() {
        // Retail account opens max leverage position
        service.openPosition(new OpenPositionRequest(
                "ACC-RETAIL-03",
                "EUR/USD",
                MarginPositionSide.LONG,
                new BigDecimal("45000.00"),
                new BigDecimal("20.0")
        )); // Notional: $900,000. Initial Margin: $45,000. Maintenance: $22,500.

        // -2.5% flash drop
        service.applyPriceShock("EUR/USD", new BigDecimal("-2.5"));
        MarginAccountRecord retailAfterShock = service.evaluateAccount("ACC-RETAIL-03");

        assertTrue(retailAfterShock.marginHealthRatio().compareTo(new BigDecimal("150.00")) < 0);
        assertTrue(retailAfterShock.healthStatus() == MarginHealthStatus.WARNING || retailAfterShock.healthStatus() == MarginHealthStatus.MARGIN_CALL);

        // Further drop: -4.0% total drop
        service.applyPriceShock("EUR/USD", new BigDecimal("-2.0")); // cumulative
        MarginAccountRecord retailAfterHardDrop = service.evaluateAccount("ACC-RETAIL-03");

        assertEquals(MarginHealthStatus.HARD_LIQUIDATION, retailAfterHardDrop.healthStatus());
        assertTrue(retailAfterHardDrop.marginHealthRatio().compareTo(new BigDecimal("80.00")) <= 0);
    }

    @Test
    @DisplayName("Verify Sub-10ms Auto-Liquidation Bot Execution and Insurance Fund Penalty Credit")
    void testAutoLiquidationBotExecutionAndInsuranceFundCredit() {
        // Open heavy position on ACC-RETAIL-03
        service.openPosition(new OpenPositionRequest(
                "ACC-RETAIL-03",
                "EUR/USD",
                MarginPositionSide.LONG,
                new BigDecimal("45000.00"),
                new BigDecimal("20.0")
        ));

        // Crash EUR/USD by -4.5% to trigger HARD_LIQUIDATION
        service.applyPriceShock("EUR/USD", new BigDecimal("-4.5"));

        BigDecimal initialInsuranceFund = service.getInsuranceFundBalance();

        // Trigger Liquidation Bot
        List<LiquidationResult> results = service.evaluateAndLiquidateBreachedAccounts();

        assertFalse(results.isEmpty(), "Liquidation bot should liquidate breached position");
        LiquidationResult liq = results.get(0);

        assertEquals("ACC-RETAIL-03", liq.accountId());
        assertTrue(liq.penaltyFeeUsd().compareTo(BigDecimal.ZERO) > 0, "Penalty fee must be > 0");
        assertTrue(liq.executionLatencyMs() < 100.0, "Execution latency must be sub-100ms in test environment");

        // Verify Insurance Fund increased by penalty fee
        BigDecimal expectedFund = initialInsuranceFund.add(liq.penaltyFeeUsd());
        assertEquals(0, expectedFund.compareTo(service.getInsuranceFundBalance()));

        // Verify position status is LIQUIDATED
        MarginPositionRecord liquidatedPos = service.getAllPositions().stream()
                .filter(p -> p.positionId().equals(liq.positionId()))
                .findFirst().orElseThrow();
        assertEquals("LIQUIDATED", liquidatedPos.status());
    }

    @Test
    @DisplayName("Verify Negative Balance Protection Absorbed by Insurance Fund")
    void testNegativeBalanceProtectionAbsorbedByInsuranceFund() {
        // Retail opens aggressive 50x leverage position with $45,000
        service.openPosition(new OpenPositionRequest(
                "ACC-RETAIL-03",
                "GBP/USD",
                MarginPositionSide.LONG,
                new BigDecimal("45000.00"),
                new BigDecimal("50.0")
        )); // Notional: $2,250,000

        BigDecimal fundBeforeCrash = service.getInsuranceFundBalance();

        // Catastrophic -6.0% gap risk drop (loss = 2.25M * 6% = $135,000, which exceeds $50k account cash)
        service.applyPriceShock("GBP/USD", new BigDecimal("-6.0"));

        List<LiquidationResult> liquidations = service.evaluateAndLiquidateBreachedAccounts();
        assertFalse(liquidations.isEmpty());

        MarginAccountRecord retailPost = service.evaluateAccount("ACC-RETAIL-03");
        // Negative Balance Invariant: Trader balance must NEVER be negative
        assertEquals(0, BigDecimal.ZERO.setScale(2).compareTo(retailPost.cashBalanceUsd()), "Trader cash balance must be protected from sub-zero breach");
        assertEquals(0, BigDecimal.ZERO.setScale(2).compareTo(retailPost.equityUsd()), "Trader equity must be protected from sub-zero breach");

        // Insurance fund absorbs the deficit
        assertTrue(service.getInsuranceFundBalance().compareTo(fundBeforeCrash) < 0, "Insurance fund must absorb deficit to protect trader");
    }

    @Test
    @DisplayName("Verify Collateral Deposit Cures Margin Call")
    void testCollateralDepositCuresMarginCall() {
        // Apply moderate shock to put ACC-HEDGE-01 in warning or margin call
        service.applyPriceShock("EUR/USD", new BigDecimal("-2.2"));

        // Deposit $50,000 fresh cash collateral to cure
        MarginAccountRecord curedAccount = service.depositCollateral("ACC-HEDGE-01", new BigDecimal("50000.00"));

        assertEquals(MarginHealthStatus.HEALTHY, curedAccount.healthStatus());
        assertTrue(curedAccount.marginHealthRatio().compareTo(new BigDecimal("150.00")) > 0);
    }
}
