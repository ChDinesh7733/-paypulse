package com.paypulse.payment.sovereign;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 50 (Grand Finale): Autonomous AI Liquidity Sovereign & Central Bank Macro-Stabilization Engine Tests")
class SovereignMacroStabilizationServiceTest {

    private SovereignMacroStabilizationService sovereignService;

    @BeforeEach
    void setUp() {
        sovereignService = new SovereignMacroStabilizationService();
    }

    @Test
    @DisplayName("1. Verify baseline Taylor (1993) monetary policy interest rate derivation and corridor bounds")
    void testInitialMacroeconomicStateAndTaylorRule() {
        TaylorRuleCalculationResult taylor = sovereignService.computeTaylorRule();
        assertNotNull(taylor);

        // Inflation = 3.20%, Output Gap = 0.80%
        // i_t = 2.0 + 3.20 + 0.5*(3.20 - 2.0) + 0.5*(0.80) = 5.20 + 0.60 + 0.40 = 6.20%
        assertEquals(3.20, taylor.currentInflationPercent(), 0.01);
        assertEquals(0.80, taylor.outputGapPercent(), 0.01);
        assertEquals(6.20, taylor.recommendedPolicyRatePercent(), 0.01);

        // Corridor Bounds
        assertEquals(6.45, taylor.discountWindowRatePercent(), 0.01, "Ceiling: i_t + 25 bps");
        assertEquals(6.00, taylor.reverseRepoRatePercent(), 0.01, "Floor: i_t - 20 bps");
        assertEquals(CentralBankPolicyStance.HAWKISH_TIGHTENING, taylor.policyStance());
    }

    @Test
    @DisplayName("2. Verify standing interest rate corridor invariant: ON RRP < Policy Rate < Discount Window")
    void testStandingInterestRateCorridorInvariant() {
        TaylorRuleCalculationResult taylor = sovereignService.computeTaylorRule();

        assertTrue(taylor.reverseRepoRatePercent() < taylor.recommendedPolicyRatePercent(),
                "Overnight Reverse Repo rate must form the floor below the policy rate");
        assertTrue(taylor.recommendedPolicyRatePercent() < taylor.discountWindowRatePercent(),
                "Discount Window lending rate must form the ceiling above the policy rate");

        double corridorWidth = taylor.discountWindowRatePercent() - taylor.reverseRepoRatePercent();
        assertEquals(0.45, corridorWidth, 0.01, "Corridor width must be exactly 45 bps (0.45%)");
    }

    @Test
    @DisplayName("3. Verify Basel III dynamic Countercyclical Capital Buffer (CCyB) calculation")
    void testBaselIiiDynamicCountercyclicalCapitalBuffer() {
        // Initial Credit/GDP Gap = 3.60%
        // CCyB = min(2.5%, 0.25 * (3.60 - 2.0)) = 0.25 * 1.60 = 0.40%
        double ccyb = sovereignService.computeCcybBuffer();
        assertEquals(0.40, ccyb, 0.01);

        SovereignMacroMetrics metrics = sovereignService.getMacroMetrics();
        // Total Min CET1 = 4.5% (Base) + 2.5% (CCB) + 0.40% (CCyB) = 7.40%
        assertEquals(7.40, metrics.minimumCet1RequirementPercent(), 0.01);
    }

    @Test
    @DisplayName("4. Hawkish policy tightening response under high inflation stagflation shock")
    void testHawkishRateHikeUnderStagflationShock() {
        MacroeconomicShockRequest shock = new MacroeconomicShockRequest(5.50, -0.60, 4.20);
        sovereignService.applyMacroShock(shock);

        TaylorRuleCalculationResult taylor = sovereignService.computeTaylorRule();
        // i_t = 2.0 + 5.50 + 0.5*(5.50 - 2.0) + 0.5*(-0.60) = 7.50 + 1.75 - 0.30 = 8.95%
        assertEquals(8.95, taylor.recommendedPolicyRatePercent(), 0.01);
        assertEquals(CentralBankPolicyStance.HAWKISH_TIGHTENING, taylor.policyStance());
        assertTrue(taylor.recommendedPolicyRatePercent() > 6.20, "Rate must hike aggressively to curb inflation");
    }

    @Test
    @DisplayName("5. Dovish policy expansion response under deflationary credit freeze shock")
    void testDovishRateCutUnderDeflationaryCreditFreeze() {
        MacroeconomicShockRequest shock = new MacroeconomicShockRequest(0.80, -2.40, 1.00);
        sovereignService.applyMacroShock(shock);

        TaylorRuleCalculationResult taylor = sovereignService.computeTaylorRule();
        // i_t = 2.0 + 0.80 + 0.5*(0.80 - 2.0) + 0.5*(-2.40) = 2.80 - 0.60 - 1.20 = 1.00%
        assertEquals(1.00, taylor.recommendedPolicyRatePercent(), 0.01);
        assertEquals(CentralBankPolicyStance.DOVISH_EXPANSION, taylor.policyStance());

        // CCyB should be 0.0% when credit gap <= 2.0%
        assertEquals(0.0, sovereignService.computeCcybBuffer(), 0.01);
    }

    @Test
    @DisplayName("6. Autonomous AI Lender-of-Last-Resort (LOLR) halts interbank bank-run contagion with $0 loss")
    void testInterbankContagionDefenseHaltsDominoBankRun() {
        // Trigger 35% deposit run on Citigroup
        ContagionSimulationReport report = sovereignService.simulateBankRunContagion("BANK-C", 35.0);

        assertNotNull(report);
        assertEquals("BANK-C", report.initialShockBankId());
        assertEquals(35.0, report.initialDepositRunPercent(), 0.01);

        // Without AI intervention, cascading domino defaults occur
        assertTrue(report.dominoDefaultCountWithoutAi() >= 1,
                "Unmitigated shock must trigger domino defaults");
        assertTrue(report.systemicLossWithoutInterventionUsd() > 0,
                "Unmitigated shock must cause systemic financial loss");

        // With PayPulse AI Sovereign LOLR intervention: 100% cascade averted!
        assertEquals(0, report.dominoDefaultCountWithAi(), "AI intervention must achieve 0 domino defaults");
        assertEquals(0.0, report.systemicLossWithAiInterventionUsd(), 0.01,
                "AI intervention must guarantee strictly $0.00 systemic loss");
        assertTrue(report.cascadeAverted(), "Cascade must be successfully averted");
        assertTrue(report.liquidityInjectedByLolrUsd() > 0, "LOLR must inject emergency liquidity");
    }

    @Test
    @DisplayName("7. Shocked bank maintains solvency through collateralized discount window facility")
    void testInterbankMemberBankCollateralAndEmergencyLiquidity() {
        sovereignService.simulateBankRunContagion("BANK-C", 25.0);

        List<InterbankMemberBankRecord> banks = sovereignService.getMemberBanks();
        InterbankMemberBankRecord citi = banks.stream()
                .filter(b -> b.bankId().equals("BANK-C"))
                .findFirst()
                .orElseThrow();

        assertTrue(citi.isSolvent(), "Bank must remain solvent under LOLR backing");
        assertTrue(citi.emergencyLiquidityDrawnUsd() > 0, "Emergency liquidity drawn must be recorded");
        assertEquals(25.0, citi.depositRunPercent(), 0.01);
    }

    @Test
    @DisplayName("8. Systemic Vulnerability Index (SVI) scales dynamically within bounds [0.05, 1.0]")
    void testSystemicVulnerabilityIndexBounds() {
        SovereignMacroMetrics baseline = sovereignService.getMacroMetrics();
        assertTrue(baseline.systemicVulnerabilityIndex() >= 0.05 && baseline.systemicVulnerabilityIndex() <= 1.0);

        // Apply severe stagflation shock
        sovereignService.applyMacroShock(new MacroeconomicShockRequest(7.50, 2.0, 5.0));
        SovereignMacroMetrics stressed = sovereignService.getMacroMetrics();
        assertTrue(stressed.systemicVulnerabilityIndex() > baseline.systemicVulnerabilityIndex(),
                "SVI must increase under severe macroeconomic stress");
    }
}
