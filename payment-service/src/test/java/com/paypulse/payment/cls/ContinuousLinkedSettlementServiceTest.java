package com.paypulse.payment.cls;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 45: Institutional FX Continuous Linked Settlement (CLS) & PVP Settlement Engine Tests")
class ContinuousLinkedSettlementServiceTest {

    private ContinuousLinkedSettlementService service;

    @BeforeEach
    void setUp() {
        service = new ContinuousLinkedSettlementService();
        service.init();
    }

    @Test
    @DisplayName("1. Verify Tier-1 settlement member banks and multi-currency accounts")
    void testInitialSettlementMembersSeeded() {
        Collection<ClsSettlementMember> members = service.getMembers();
        assertEquals(5, members.size());

        ClsSettlementMember jpm = service.getMember("MBR-JPM");
        assertNotNull(jpm);
        assertEquals("JPMorgan Chase Bank, N.A.", jpm.memberName());
        assertEquals("CHASUS33", jpm.bicCode());
        assertTrue(jpm.currencyBalances().containsKey("USD"));
        assertTrue(jpm.currencyBalances().containsKey("EUR"));
        assertEquals(new BigDecimal("500000000.00"), jpm.currencyBalances().get("USD"));
    }

    @Test
    @DisplayName("2. Test 4-way dual-sided trade instruction matching engine")
    void testDualSidedTradeInstructionMatching() {
        String today = LocalDate.now().toString();

        // Submit Leg 1: DB buys CHF 40,000,000, sells USD 44,000,000 to BARC
        service.submitInstruction(new SubmitClsInstructionRequest(
                "CLS-TEST-DB-01", "MBR-DB", "MBR-BARC",
                "CHF", new BigDecimal("40000000.00"),
                "USD", new BigDecimal("44000000.00"),
                today
        ));

        // Submit Leg 2: BARC buys USD 44,000,000, sells CHF 40,000,000 to DB
        ClsTradeInstruction matchedLeg = service.submitInstruction(new SubmitClsInstructionRequest(
                "CLS-TEST-BARC-01", "MBR-BARC", "MBR-DB",
                "USD", new BigDecimal("44000000.00"),
                "CHF", new BigDecimal("40000000.00"),
                today
        ));

        assertEquals(ClsTradeStatus.MATCHED, matchedLeg.status());
        assertEquals("CLS-TEST-DB-01", matchedLeg.matchedInstructionId());

        ClsTradeInstruction leg1 = service.getTrades().stream()
                .filter(t -> "CLS-TEST-DB-01".equals(t.instructionId()))
                .findFirst().orElseThrow();
        assertEquals(ClsTradeStatus.MATCHED, leg1.status());
        assertEquals("CLS-TEST-BARC-01", leg1.matchedInstructionId());
    }

    @Test
    @DisplayName("3. Verify BIS CPSS 35 Multilateral Netting zero-sum invariant")
    void testMultilateralNettingZeroSumInvariant() {
        List<ClsNetObligation> obligations = service.calculateNetObligations();
        assertFalse(obligations.isEmpty());

        // Group by currency and verify sum(netPosition) == 0.00
        Map<String, BigDecimal> sumPerCurrency = new java.util.HashMap<>();
        for (ClsNetObligation ob : obligations) {
            sumPerCurrency.merge(ob.currency(), ob.netPosition(), BigDecimal::add);
        }

        for (Map.Entry<String, BigDecimal> entry : sumPerCurrency.entrySet()) {
            assertEquals(0, entry.getValue().compareTo(BigDecimal.ZERO),
                    "Net position for currency " + entry.getKey() + " must sum to exactly zero (Zero-Sum Invariant). Actual: " + entry.getValue());
        }
    }

    @Test
    @DisplayName("4. Test multilateral portfolio trade compression (triOptima algorithm)")
    void testMultilateralTradeCompression() {
        TradeCompressionResult result = service.compressTrades();

        assertNotNull(result);
        assertEquals(3, result.tradesEliminated());
        assertTrue(result.reductionPercentage().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(result.preCompressionNotionalUsd().compareTo(result.postCompressionNotionalUsd()) > 0);

        // Verify compressed trades are marked COMPRESSED
        ClsTradeInstruction cir1 = service.getTrades().stream()
                .filter(t -> "CLS-CIR-01-A".equals(t.instructionId()))
                .findFirst().orElseThrow();
        assertEquals(ClsTradeStatus.COMPRESSED, cir1.status());
    }

    @Test
    @DisplayName("5. Test atomic Payment-versus-Payment (PVP) settlement execution")
    void testAtomicPvpSettlementExecution() {
        ClsSettlementMember jpmBefore = service.getMember("MBR-JPM");
        BigDecimal jpmUsdBefore = jpmBefore.currencyBalances().get("USD");
        BigDecimal jpmEurBefore = jpmBefore.currencyBalances().get("EUR");

        PvpSettlementBatchResult batch = service.settlePvpBatch();

        assertNotNull(batch);
        assertEquals("COMPLETED_PVP_ATOMIC", batch.status());
        assertTrue(batch.settledTradesCount() >= 2);
        assertTrue(batch.herstattRiskEliminatedUsd().compareTo(BigDecimal.ZERO) > 0);

        // Verify JPM EUR bought was credited, and USD sold was debited
        ClsSettlementMember jpmAfter = service.getMember("MBR-JPM");
        BigDecimal jpmUsdAfter = jpmAfter.currencyBalances().get("USD");
        BigDecimal jpmEurAfter = jpmAfter.currencyBalances().get("EUR");

        assertTrue(jpmEurAfter.compareTo(jpmEurBefore) > 0, "JPM EUR balance must increase after buying EUR");
        assertTrue(jpmUsdAfter.compareTo(jpmUsdBefore) < 0, "JPM USD balance must decrease after selling USD");
    }

    @Test
    @DisplayName("6. Hold trades in shortfall if member is underfunded (no partial settlement)")
    void testShortfallHeldWhenMemberUnderfunded() {
        String today = LocalDate.now().toString();

        // Drain member BARC's USD balance
        ClsSettlementMember barc = service.getMember("MBR-BARC");
        barc.currencyBalances().put("USD", BigDecimal.ZERO);

        // Submit trade where BARC sells USD 5,000,000 (which it lacks)
        service.submitInstruction(new SubmitClsInstructionRequest(
                "CLS-SHORT-01", "MBR-BARC", "MBR-HSBC",
                "EUR", new BigDecimal("4500000.00"),
                "USD", new BigDecimal("5000000.00"),
                today
        ));
        service.submitInstruction(new SubmitClsInstructionRequest(
                "CLS-SHORT-02", "MBR-HSBC", "MBR-BARC",
                "USD", new BigDecimal("5000000.00"),
                "EUR", new BigDecimal("4500000.00"),
                today
        ));

        // Settle batch
        service.settlePvpBatch();

        ClsTradeInstruction shortfall = service.getTrades().stream()
                .filter(t -> "CLS-SHORT-01".equals(t.instructionId()))
                .findFirst().orElseThrow();
        assertEquals(ClsTradeStatus.SHORTFALL_HELD, shortfall.status());
    }

    @Test
    @DisplayName("7. Test Bankhaus Herstatt default simulation: 100% principal protection")
    void testHerstattDefaultFailureSimulation() {
        HerstattSimulationReport report = service.simulateHerstattFailure();

        assertNotNull(report);
        assertEquals("HERSTATT_RISK_ELIMINATED", report.protectionStatus());
        assertEquals(new BigDecimal("54500000.00"), report.traditionalLossUsd());
        assertEquals(BigDecimal.ZERO, report.clsProtectedLossUsd());
        assertTrue(report.explanation().contains("100% principal"));
    }

    @Test
    @DisplayName("8. Test clearinghouse stats reporting and state reset")
    void testClearinghouseStatsAndReset() {
        Map<String, Object> stats = service.getClearinghouseStats();
        assertNotNull(stats);
        assertTrue((Long) stats.get("totalTradesCount") > 0);
        assertTrue((Long) stats.get("matchedTradesCount") > 0);

        service.reset();

        Map<String, Object> resetStats = service.getClearinghouseStats();
        assertEquals(5, resetStats.get("activeMembersCount"));
    }
}
