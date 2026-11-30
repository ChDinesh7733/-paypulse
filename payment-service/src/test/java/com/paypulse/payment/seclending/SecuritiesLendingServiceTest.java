package com.paypulse.payment.seclending;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 46: Institutional Securities Lending & Collateral Optimization Engine Tests")
class SecuritiesLendingServiceTest {

    private SecuritiesLendingService service;

    @BeforeEach
    void setUp() {
        service = new SecuritiesLendingService();
        service.init();
    }

    @Test
    @DisplayName("1. Verify baseline securities loans seeding and GMSLA collateral ratios")
    void testInitialLoanSeedingAndCollateralRatio() {
        Collection<SecuritiesLoanRecord> loans = service.getLoans();
        assertEquals(4, loans.size());

        SecuritiesLoanRecord loan1 = service.getLoan("LOAN-1001");
        assertNotNull(loan1);
        assertEquals("US912828ZG62", loan1.isin());
        assertEquals(new BigDecimal("50000000.00"), loan1.notionalValueUsd());
        assertEquals(new BigDecimal("51000000.00"), loan1.collateralPledgedUsd());
        assertEquals(new BigDecimal("102.00"), loan1.collateralRatioPercent());
        assertEquals(SecuritiesLoanStatus.ACTIVE, loan1.status());
    }

    @Test
    @DisplayName("2. Test ACT/360 daily borrow fee and rebate accrual calculation")
    void testAct360BorrowFeeCalculation() {
        // $50,000,000 * (35 / 10,000) * (14 / 360) = 6,805.56
        BigDecimal notional = new BigDecimal("50000000.00");
        BigDecimal feeBps = new BigDecimal("35.00");
        BigDecimal accrued = SecuritiesLendingService.calculateAccruedFee(notional, feeBps, 14);

        assertEquals(new BigDecimal("6805.56"), accrued);
    }

    @Test
    @DisplayName("3. Test booking a new securities loan under GMSLA terms")
    void testBookNewSecuritiesLoanGmsla() {
        BookSecuritiesLoanRequest request = new BookSecuritiesLoanRequest(
                "LOAN-TEST-MSFT",
                "LND-CALPERS",
                "BRW-CITADEL",
                "US5949181045",
                "Microsoft Corporation Common Stock (MSFT)",
                50000L,
                new BigDecimal("420.00"),
                new BigDecimal("60.00"),
                SecuritiesCollateralType.CASH_USD,
                new BigDecimal("105.00")
        );

        SecuritiesLoanRecord booked = service.bookLoan(request);

        assertNotNull(booked);
        assertEquals("LOAN-TEST-MSFT", booked.loanId());
        // 50,000 * 420 = $21,000,000.00
        assertEquals(new BigDecimal("21000000.00"), booked.notionalValueUsd());
        // 21,000,000 * 105% = $22,050,000.00
        assertEquals(new BigDecimal("22050000.00"), booked.collateralPledgedUsd());
        assertEquals(SecuritiesLoanStatus.ACTIVE, booked.status());
    }

    @Test
    @DisplayName("4. Test Cheapest-to-Deliver (CTD) collateral optimization solver")
    void testCheapestToDeliverOptimizer() {
        CollateralOptimizationRequest req = new CollateralOptimizationRequest(
                new BigDecimal("10000000.00"),
                "BRW-GOLDMAN",
                false // Pure CTD without HQLA constraint
        );

        CollateralOptimizationResult result = service.optimizeCollateral(req);

        assertNotNull(result);
        assertEquals("OPTIMAL_SOLVED", result.optimizerStatus());
        assertEquals(new BigDecimal("10000000.00"), result.totalEffectiveCollateralUsd());
        assertEquals(new BigDecimal("45.0"), result.weightedOpportunityCostBps()); // US Treasury 45 bps
        assertEquals(1, result.allocations().size());
        assertEquals(SecuritiesCollateralType.US_TREASURY_HQLA1, result.allocations().get(0).collateralType());
    }

    @Test
    @DisplayName("5. Test CTD optimizer with Basel III Level 1 HQLA buffer preservation")
    void testCheapestToDeliverOptimizerWithHqlaPreservation() {
        CollateralOptimizationRequest req = new CollateralOptimizationRequest(
                new BigDecimal("10000000.00"),
                "BRW-GOLDMAN",
                true // Preserve Level 1 HQLA for bank LCR
        );

        CollateralOptimizationResult result = service.optimizeCollateral(req);

        assertNotNull(result);
        assertEquals("OPTIMAL_SOLVED", result.optimizerStatus());
        assertEquals(new BigDecimal("10000000.00"), result.level1HqlaPreservedUsd());
        assertEquals(2, result.allocations().size());
        // Level 2A Corporate bonds + Equities
        assertEquals(SecuritiesCollateralType.IG_CORP_BOND_HQLA2A, result.allocations().get(0).collateralType());
        assertEquals(SecuritiesCollateralType.EQUITY_BASKET, result.allocations().get(1).collateralType());
    }

    @Test
    @DisplayName("6. Test Mark-to-Market price shock triggering variation margin call")
    void testMarketPriceShockTriggeringMarginCall() {
        // Shock Apple stock price from $185 to $210 (pushing notional from $18.5M to $21M)
        // Collateral was $19,425,000 -> Ratio drops from 105% to 92.50% (< 102% minimum)
        List<SecuritiesLoanRecord> updated = service.applyMarketPriceShock("US0378331005", new BigDecimal("210.00"));

        assertFalse(updated.isEmpty());
        SecuritiesLoanRecord aapl = updated.get(0);
        assertEquals(new BigDecimal("210.00"), aapl.marketPriceUsd());
        assertEquals(new BigDecimal("92.50"), aapl.collateralRatioPercent());
        assertEquals(SecuritiesLoanStatus.MARGIN_CALLED, aapl.status());
    }

    @Test
    @DisplayName("7. Test automated securities recall (T+2 countdown) and DvP return")
    void testSecuritiesRecallAndDvpReturn() {
        // 1. Issue recall
        SecuritiesLoanRecord recalled = service.recallLoan("LOAN-1001");
        assertEquals(SecuritiesLoanStatus.RECALLED, recalled.status());
        assertEquals(LocalDate.now().plusDays(2), recalled.recallDueDate());

        // 2. Settle return
        SecuritiesLoanRecord returned = service.returnSecurities("LOAN-1001");
        assertEquals(SecuritiesLoanStatus.TERMINATED_RETURNED, returned.status());
        assertTrue(returned.accruedFeeUsd().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("8. Test recalled loan failure triggering open-market buy-in default")
    void testRecalledLoanFailureTriggersBuyInDefault() {
        // Recall LOAN-1003
        service.recallLoan("LOAN-1003");

        // Borrower fails to return -> Trigger buy-in
        SecuritiesLoanRecord buyIn = service.executeBuyIn("LOAN-1003");

        assertEquals(SecuritiesLoanStatus.BUY_IN_DEFAULT, buyIn.status());
        // 200 bps penalty added: 25,000,000 * 2% = $500,000
        assertTrue(buyIn.accruedFeeUsd().compareTo(new BigDecimal("500000.00")) >= 0);
    }
}
