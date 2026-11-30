package com.paypulse.payment.treasury.sweep;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TreasuryLiquiditySweepServiceTest {

    private TreasuryLiquiditySweepService sweepService;

    @BeforeEach
    void setUp() {
        sweepService = new TreasuryLiquiditySweepService();
    }

    @Test
    @DisplayName("Baseline portfolio starts with $50M capital, $10M surplus, and compliant Basel III LCR")
    void testBaselinePortfolioInitialization() {
        TreasuryPortfolioSnapshot snapshot = sweepService.getSnapshot();

        assertNotNull(snapshot);
        assertEquals(0, snapshot.totalTreasuryCapital().compareTo(new BigDecimal("50000000.00")));
        assertEquals(0, snapshot.operatingCashBalance().compareTo(new BigDecimal("25000000.00")));
        assertEquals(0, snapshot.targetOperatingBuffer().compareTo(new BigDecimal("15000000.00")));
        assertEquals(0, snapshot.surplusOperatingCash().compareTo(new BigDecimal("10000000.00")));
        assertEquals(0, snapshot.totalYieldAssets().compareTo(new BigDecimal("25000000.00")));
        assertTrue(snapshot.baselIiiLcrPercent().compareTo(new BigDecimal("100.00")) >= 0);
        assertTrue(snapshot.lcrCompliant());
        assertTrue(snapshot.projectedDailyInterest().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Autonomous EOD sweep sweeps all surplus cash into T-Bills and ON RRP, preserving target buffer")
    void testAutomatedEodSweepAllocatesSurplus() {
        List<SweepExecutionResult> results = sweepService.executeAutomatedEodSweep();

        assertFalse(results.isEmpty());
        assertEquals(2, results.size()); // 60% T-Bills, 40% Fed ON RRP

        TreasuryPortfolioSnapshot postSnapshot = sweepService.getSnapshot();
        // Operating cash should now match target buffer exactly ($15M)
        assertEquals(0, postSnapshot.operatingCashBalance().compareTo(new BigDecimal("15000000.00")));
        assertEquals(0, postSnapshot.surplusOperatingCash().compareTo(BigDecimal.ZERO));
        // Yield assets should now be $35M
        assertEquals(0, postSnapshot.totalYieldAssets().compareTo(new BigDecimal("35000000.00")));
        // Total capital invariant conserved
        assertEquals(0, postSnapshot.totalTreasuryCapital().compareTo(new BigDecimal("50000000.00")));
        // T-Bills increased from $7M by $6M to $13M
        assertEquals(0, postSnapshot.instrumentAllocations().get(YieldInstrument.US_TBILL_4WEEK).compareTo(new BigDecimal("13000000.00")));
        // ON RRP increased from $15M by $4M to $19M
        assertEquals(0, postSnapshot.instrumentAllocations().get(YieldInstrument.FED_ON_RRP).compareTo(new BigDecimal("19000000.00")));
    }

    @Test
    @DisplayName("Manual sweep and recall preserves zero-float conservation invariant exactly")
    void testManualSweepAndRecallConservationInvariant() {
        // Sweep $3,000,000 into Govt MMF
        SweepExecutionResult sweepRes = sweepService.executeSweep(new SweepExecutionRequest(
            YieldInstrument.GOVT_MMF_TRIPARTY,
            SweepDirection.SWEEP_INTO_YIELD,
            new BigDecimal("3000000.00"),
            "Discretionary MMF deposit"
        ));

        assertEquals(0, sweepRes.newOperatingCash().compareTo(new BigDecimal("22000000.00")));
        assertEquals(0, sweepRes.newInstrumentBalance().compareTo(new BigDecimal("6000000.00")));

        // Recall $1,500,000 back to operating
        SweepExecutionResult recallRes = sweepService.executeSweep(new SweepExecutionRequest(
            YieldInstrument.GOVT_MMF_TRIPARTY,
            SweepDirection.RECALL_TO_OPERATING,
            new BigDecimal("1500000.00"),
            "Discretionary MMF redemption"
        ));

        assertEquals(0, recallRes.newOperatingCash().compareTo(new BigDecimal("23500000.00")));
        assertEquals(0, recallRes.newInstrumentBalance().compareTo(new BigDecimal("4500000.00")));

        TreasuryPortfolioSnapshot snapshot = sweepService.getSnapshot();
        BigDecimal sum = snapshot.operatingCashBalance().add(snapshot.totalYieldAssets());
        assertEquals(0, sum.compareTo(snapshot.totalTreasuryCapital()));
    }

    @Test
    @DisplayName("Emergency settlement surge triggers autonomous dynamic recall from Fed ON RRP to prevent overdraft")
    void testEmergencySettlementSurgeTriggersDynamicRecall() {
        // First run EOD sweep to bring operating cash to buffer ($15M)
        sweepService.executeAutomatedEodSweep();

        // Simulate an intraday outbound settlement outflow of $8M
        SweepExecutionResult recallResult = sweepService.simulateEmergencySettlementSurgeAndRecall(new BigDecimal("8000000.00"));

        assertNotNull(recallResult);
        assertEquals(SweepDirection.RECALL_TO_OPERATING, recallResult.direction());
        assertEquals(YieldInstrument.FED_ON_RRP, recallResult.instrument());
        assertEquals(0, recallResult.amount().compareTo(new BigDecimal("8000000.00")));

        // Operating buffer should be replenished back to $15M
        TreasuryPortfolioSnapshot snapshot = sweepService.getSnapshot();
        assertEquals(0, snapshot.operatingCashBalance().compareTo(new BigDecimal("15000000.00")));
    }

    @Test
    @DisplayName("Daily projected interest follows standard 360-day money-market compounding formula")
    void testDailyAccruedInterestConvention() {
        TreasuryPortfolioSnapshot snapshot = sweepService.getSnapshot();

        // Total yield assets: $25M
        // Fed ON RRP ($15M @ 5.30%) = 15,000,000 * 0.0530 / 360 = $2,208.33
        // T-Bills ($7M @ 5.38%) = 7,000,000 * 0.0538 / 360 = $1,046.11
        // Govt MMF ($3M @ 5.25%) = 3,000,000 * 0.0525 / 360 = $437.50
        // Expected Daily Sum approx $3,691.94
        BigDecimal daily = snapshot.projectedDailyInterest();
        assertTrue(daily.compareTo(new BigDecimal("3600.00")) > 0);
        assertTrue(daily.compareTo(new BigDecimal("3800.00")) < 0);

        BigDecimal annual = snapshot.projectedAnnualInterest();
        assertTrue(annual.compareTo(new BigDecimal("1300000.00")) > 0); // > $1.3M/yr
    }
}
