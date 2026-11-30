package com.paypulse.payment.repo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TriPartyRepoServiceTest {

    private TriPartyRepoService service;

    @BeforeEach
    void setUp() {
        service = new TriPartyRepoService();
    }

    @Test
    @DisplayName("Verify Baseline Seeding and ACT/360 Interest Accrual")
    void testBaselineSeedingAndAccruedInterest() {
        List<RepoTradeRecord> trades = service.getAllTrades();
        assertEquals(2, trades.size());

        RepoTradeRecord trade1 = service.getTrade("REPO-TRD-1001").orElseThrow();
        assertEquals("Citadel Global FX / Primary Dealer", trade1.borrowerParty());
        assertEquals("BlackRock Cash Management MMF", trade1.lenderParty());
        assertEquals(0, new BigDecimal("10000000.00").compareTo(trade1.cashAmountUsd()));
        assertEquals(7, trade1.termDays());
        assertEquals(0, new BigDecimal("5.30").compareTo(trade1.repoRatePercent()));

        // ACT/360 Interest: 10,000,000 * 0.0530 * (7 / 360) = $10,305.55
        assertEquals(0, new BigDecimal("10305.55").compareTo(trade1.accruedInterestUsd()));
        assertEquals(0, new BigDecimal("10010305.55").compareTo(trade1.repurchasePriceUsd()));

        assertEquals(RepoTradeStatus.ACTIVE, trade1.status());
        assertTrue(trade1.totalValueAfterHaircutUsd().compareTo(trade1.cashAmountUsd()) > 0);
        assertTrue(trade1.marginCoverageRatio().compareTo(new BigDecimal("100.00")) > 0);
    }

    @Test
    @DisplayName("Verify Regulatory Haircut Assignment across Basel III HQLA Tiers")
    void testRegulatoryHaircutAssignmentAcrossTiers() {
        assertEquals(0, new BigDecimal("2.00").compareTo(TriPartyRepoService.getRegulatoryHaircutPercent(CollateralSecurityType.US_TREASURY_BILL)));
        assertEquals(0, new BigDecimal("3.00").compareTo(TriPartyRepoService.getRegulatoryHaircutPercent(CollateralSecurityType.US_TREASURY_BOND_10Y)));
        assertEquals(0, new BigDecimal("2.50").compareTo(TriPartyRepoService.getRegulatoryHaircutPercent(CollateralSecurityType.GERMAN_BUND)));
        assertEquals(0, new BigDecimal("6.00").compareTo(TriPartyRepoService.getRegulatoryHaircutPercent(CollateralSecurityType.AAA_CORPORATE_BOND)));
        assertEquals(0, new BigDecimal("12.00").compareTo(TriPartyRepoService.getRegulatoryHaircutPercent(CollateralSecurityType.HIGH_YIELD_BOND)));
    }

    @Test
    @DisplayName("Verify Book Trade with Sufficient Collateral Coverage")
    void testBookTradeWithSufficientCollateral() {
        BookRepoTradeRequest req = new BookRepoTradeRequest(
                "Goldman Sachs Prime Brokerage",
                "Fidelity Government MMF",
                new BigDecimal("5000000.00"),
                new BigDecimal("5.20"),
                14,
                List.of(
                        new CollateralItemInput("US912828ZG62", "US Treasury 4.25% 10Y", CollateralSecurityType.US_TREASURY_BOND_10Y, new BigDecimal("5500000.00"), new BigDecimal("99.00"))
                )
        );

        RepoTradeRecord trade = service.bookTrade(req);
        assertNotNull(trade);
        assertEquals(RepoTradeStatus.ACTIVE, trade.status());
        assertTrue(trade.totalValueAfterHaircutUsd().compareTo(trade.cashAmountUsd()) >= 0);
        assertTrue(trade.marginCoverageRatio().compareTo(new BigDecimal("100.00")) >= 0);
    }

    @Test
    @DisplayName("Verify Pre-Trade Insufficient Collateral Rejection")
    void testPreTradeInsufficientCollateralRejection() {
        // Attempt to borrow $10,000,000 with only $5,000,000 collateral
        BookRepoTradeRequest req = new BookRepoTradeRequest(
                "Apex Arbitrage",
                "State Street MMF",
                new BigDecimal("10000000.00"),
                new BigDecimal("5.20"),
                7,
                List.of(
                        new CollateralItemInput("US912828ZG62", "US Treasury 4.25% 10Y", CollateralSecurityType.US_TREASURY_BOND_10Y, new BigDecimal("5000000.00"), new BigDecimal("98.00"))
                )
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.bookTrade(req));
        assertTrue(ex.getMessage().contains("Insufficient collateral"));
    }

    @Test
    @DisplayName("Verify Collateral Price Shock Triggers SIFMA GMRA Variation Margin Call")
    void testCollateralPriceShockTriggersMarginCall() {
        // Drop US Treasury 10Y bond clean price by -4.0%
        List<RepoTradeRecord> affected = service.applyCollateralPriceShock("US912828ZG62", new BigDecimal("4.0"));
        assertFalse(affected.isEmpty());

        RepoTradeRecord trade1 = service.getTrade("REPO-TRD-1001").orElseThrow();
        assertEquals(RepoTradeStatus.MARGIN_CALL, trade1.status());
        assertTrue(trade1.totalValueAfterHaircutUsd().compareTo(trade1.cashAmountUsd()) < 0);
        assertTrue(trade1.marginDeficitUsd().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(trade1.marginCoverageRatio().compareTo(new BigDecimal("100.00")) < 0);
    }

    @Test
    @DisplayName("Verify Pledging Collateral Top-Up Cures Margin Call")
    void testPledgeTopUpCollateralCuresMarginCall() {
        // 1. Shock price to trigger margin call
        service.applyCollateralPriceShock("US912828ZG62", new BigDecimal("4.0"));
        RepoTradeRecord tradeBefore = service.getTrade("REPO-TRD-1001").orElseThrow();
        assertEquals(RepoTradeStatus.MARGIN_CALL, tradeBefore.status());

        // 2. Pledge +$500,000 US Treasury Bill top-up
        CollateralItemInput topUp = new CollateralItemInput(
                "US912797HC12",
                "US Treasury Bill 3M Top-Up",
                CollateralSecurityType.US_TREASURY_BILL,
                new BigDecimal("500000.00"),
                new BigDecimal("99.20")
        );

        RepoTradeRecord tradeAfter = service.pledgeTopUpCollateral(new MarginTopUpRequest("REPO-TRD-1001", topUp));

        // 3. Status must revert to ACTIVE and deficit must reset to 0
        assertEquals(RepoTradeStatus.ACTIVE, tradeAfter.status());
        assertEquals(0, BigDecimal.ZERO.setScale(2).compareTo(tradeAfter.marginDeficitUsd()));
        assertTrue(tradeAfter.marginCoverageRatio().compareTo(new BigDecimal("100.00")) >= 0);
        assertEquals(3, tradeAfter.pledgedCollateral().size());
    }

    @Test
    @DisplayName("Verify Atomic Delivery-versus-Payment (DvP) Maturity Settlement")
    void testAtomicDvpMaturitySettlement() {
        RepoTradeRecord trade = service.settleMaturity("REPO-TRD-1001");
        assertNotNull(trade);
        assertEquals(RepoTradeStatus.MATURED_SETTLED, trade.status());
        assertNotNull(trade.settledAtEpochMs());
        assertEquals(0, BigDecimal.ZERO.setScale(2).compareTo(trade.marginDeficitUsd()));
    }

    @Test
    @DisplayName("Verify Cannot Settle an Already Matured Trade")
    void testCannotSettleAlreadyMaturedTrade() {
        service.settleMaturity("REPO-TRD-1001");
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.settleMaturity("REPO-TRD-1001"));
        assertTrue(ex.getMessage().contains("already settled"));
    }
}
