package com.paypulse.payment.arbitrage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 29: Algorithmic Triangular FX Arbitrage Unit Tests")
class TriangularFxArbitrageServiceTest {

    private TriangularFxArbitrageService arbitrageService;

    @BeforeEach
    void setUp() {
        arbitrageService = new TriangularFxArbitrageService();
    }

    @Test
    @DisplayName("Should detect negative-weight cycle (USD -> EUR -> GBP -> USD) with positive net yield")
    void testBellmanFordDetectsNegativeCycle() {
        List<ArbitrageCycleOpportunity> opps = arbitrageService.scanForArbitrageCycles();

        assertNotNull(opps);
        assertFalse(opps.isEmpty(), "Bellman-Ford should detect active triangular arbitrage");
        ArbitrageCycleOpportunity opp = opps.get(0);

        assertTrue(opp.grossMultiplier() > 1.0, "Gross multiplier must be strictly greater than 1.0");
        assertTrue(opp.netProfitBps() > 10.0, "Net yield should be positive after fees (expected ~27 bps)");
        assertTrue(opp.estimatedProfitUsd().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(opp.path().size() >= 3);
        assertEquals(opp.path().get(0), opp.path().get(opp.path().size() - 1), "Path must be a closed cycle");
    }

    @Test
    @DisplayName("Should execute atomic 3-leg triangular arbitrage settlement with positive ledger profit")
    void testAtomicExecutionPositiveProfit() {
        BigDecimal capital = new BigDecimal("2500000.00"); // $2.5M institutional ticket

        TriangularExecutionResult result = arbitrageService.executeTriangularArbitrage(capital);

        assertNotNull(result);
        assertTrue(result.executionId().startsWith("arb_exec_"));
        assertEquals(capital, result.initialCapitalUsd());
        assertTrue(result.finalCapitalUsd().compareTo(capital) > 0, "Final capital must exceed initial capital");
        assertTrue(result.netArbitrageProfitUsd().compareTo(BigDecimal.ZERO) > 0, "Net profit must be positive");
        assertTrue(result.netGainBps() > 0);
        assertEquals(3, result.legsExecuted().size(), "Must execute exactly 3 triangular legs");
        assertTrue(result.atomicBatchHash().startsWith("0x"));
        assertTrue(result.executionLatencyMs() >= 0);
    }

    @Test
    @DisplayName("Should return zero arbitrage opportunities when FX rates are in market equilibrium")
    void testEquilibriumMarketNoArbitrage() {
        // Set up perfectly consistent non-arbitrage quotes
        Instant now = Instant.now();
        TriangularFxArbitrageService eqService = new TriangularFxArbitrageService();
        eqService.clearQuotes();
        eqService.addQuote("USD", "EUR", new BigDecimal("0.9000"), 5.0, new BigDecimal("10000000"), now);
        eqService.addQuote("EUR", "GBP", new BigDecimal("0.8500"), 5.0, new BigDecimal("10000000"), now);
        eqService.addQuote("GBP", "USD", new BigDecimal("1.3071"), 5.0, new BigDecimal("10000000"), now); // 0.90 * 0.85 * 1.3071 = 0.9999 < 1.0

        List<ArbitrageCycleOpportunity> opps = eqService.scanForArbitrageCycles();
        assertTrue(opps.isEmpty(), "No negative weight cycle should exist in equilibrium");
    }

    @Test
    @DisplayName("Should suppress arbitrage execution when trading fees exceed the pricing discrepancy")
    void testHighFeesDampenArbitrage() {
        Instant now = Instant.now();
        TriangularFxArbitrageService highFeeService = new TriangularFxArbitrageService();
        highFeeService.clearQuotes();
        // Rate has +30 bps discrepancy, but fee is 50 bps per leg (150 bps total drag)
        highFeeService.addQuote("USD", "EUR", new BigDecimal("0.9250"), 50.0, new BigDecimal("10000000"), now);
        highFeeService.addQuote("EUR", "GBP", new BigDecimal("0.8620"), 50.0, new BigDecimal("10000000"), now);
        highFeeService.addQuote("GBP", "USD", new BigDecimal("1.2580"), 50.0, new BigDecimal("10000000"), now);

        List<ArbitrageCycleOpportunity> opps = highFeeService.scanForArbitrageCycles();
        assertTrue(opps.isEmpty(), "Arbitrage opportunity should be eliminated by high trading fees");
    }
}
