package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.oracle.CrossRailLiquidityOracle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Real-Time Cross-Rail Liquidity Oracle Tests")
class CrossRailLiquidityOracleTest {

    private final CrossRailLiquidityOracle oracle = new CrossRailLiquidityOracle();

    @Test
    @DisplayName("Should retrieve active pool depths across RTGS, Fast Payment, DLT, and CLIP")
    void shouldRetrieveActivePoolDepths() {
        List<CrossRailLiquidityOracle.RailLiquidityMetric> pools = oracle.getAllPools();
        assertFalse(pools.isEmpty());
        assertTrue(pools.stream().anyMatch(p -> p.getCurrency().equals("USD") && p.getAvailableDepth().compareTo(BigDecimal.ZERO) > 0));
        assertTrue(pools.stream().anyMatch(p -> p.getCurrency().equals("INR") && p.getAvailableDepth().compareTo(BigDecimal.ZERO) > 0));
    }

    @Test
    @DisplayName("Should detect outlier price quotes (>0.5% deviation from median) and reject them")
    void shouldFilterPriceAnomalies() {
        long now = System.currentTimeMillis();
        List<CrossRailLiquidityOracle.OraclePriceQuote> quotes = List.of(
                new CrossRailLiquidityOracle.OraclePriceQuote("CHAINLINK_PRIMARY", new BigDecimal("86.25"), now, "SIG1"),
                new CrossRailLiquidityOracle.OraclePriceQuote("PYTH_LOW_LATENCY", new BigDecimal("86.24"), now, "SIG2"),
                new CrossRailLiquidityOracle.OraclePriceQuote("FIX_INTERBANK", new BigDecimal("86.26"), now, "SIG3"),
                new CrossRailLiquidityOracle.OraclePriceQuote("MANIPULATED_ANOMALOUS_FEED", new BigDecimal("98.50"), now, "SIG4") // > 14% deviation
        );

        CrossRailLiquidityOracle.ArbitrationResult result = oracle.arbitratePriceFeeds("USD-INR", quotes);

        assertTrue(result.isOutlierDetected(), "Outlier flag must be true");
        assertTrue(result.getRejectedFeeds().stream().anyMatch(f -> f.contains("MANIPULATED_ANOMALOUS_FEED")));
        assertEquals(3, result.getAcceptedFeeds().size());
        assertTrue(result.getArbitratedRate().compareTo(new BigDecimal("86.24")) >= 0);
        assertTrue(result.getArbitratedRate().compareTo(new BigDecimal("86.26")) <= 0);
    }
}
