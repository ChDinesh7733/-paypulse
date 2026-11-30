package com.paypulse.frontier.graph.engine;

import com.paypulse.frontier.graph.model.DetectedCycle;
import com.paypulse.frontier.graph.model.FraudRingVerdict;
import com.paypulse.frontier.graph.model.GraphEdge;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Incremental Cycle Mining & Ring Detection Tests")
class IncrementalCycleDetectorTest {

    private StreamingDirectedGraph graph;
    private IncrementalCycleDetector detector;

    @BeforeEach
    void setUp() {
        graph = new StreamingDirectedGraph();
        detector = new IncrementalCycleDetector();
        ReflectionTestUtils.setField(detector, "maxCycleDepth", 6);
        ReflectionTestUtils.setField(detector, "quarantineThreshold", 0.80);
    }

    @Test
    @DisplayName("Should return empty when incoming transaction does not close a cycle")
    void testAcyclicTransfers_NoCycle() {
        // Leg 1: A -> B
        graph.addEdge(createEdge("e1", "acc_a", "acc_b", new BigDecimal("1000.00")));
        // Leg 2: B -> C
        graph.addEdge(createEdge("e2", "acc_b", "acc_c", new BigDecimal("980.00")));

        // New Edge: C -> D (Acyclic progression)
        GraphEdge newEdge = createEdge("e3", "acc_c", "acc_d", new BigDecimal("950.00"));

        Optional<DetectedCycle> cycleOpt = detector.detectCycle(graph, newEdge);
        assertTrue(cycleOpt.isEmpty(), "Acyclic transfer should not trigger cycle detection");
    }

    @Test
    @DisplayName("Should detect closed circular ring and compute metrics accurately")
    void testCircularTransfer_DetectsMuleRing() {
        // Build 3-hop chain: A -> B -> C
        graph.addEdge(createEdge("e1", "acc_a", "acc_b", new BigDecimal("50000.00")));
        graph.addEdge(createEdge("e2", "acc_b", "acc_c", new BigDecimal("49500.00")));

        // Closing Edge: C -> A
        GraphEdge closingEdge = createEdge("e3", "acc_c", "acc_a", new BigDecimal("49000.00"));

        Optional<DetectedCycle> cycleOpt = detector.detectCycle(graph, closingEdge);

        assertTrue(cycleOpt.isPresent(), "Cycle must be detected when C -> A arrives");
        DetectedCycle cycle = cycleOpt.get();

        assertEquals(3, cycle.getHopCount());
        assertEquals("acc_c", cycle.getOrderedAccounts().get(0));
        assertEquals("acc_a", cycle.getOrderedAccounts().get(1));
        assertEquals("acc_b", cycle.getOrderedAccounts().get(2));
        assertEquals("acc_c", cycle.getOrderedAccounts().get(3));

        // High recirculation symmetry: 49,000 / 50,000 = 0.98
        assertTrue(cycle.getRecirculationRatio() >= 0.95);

        // Risk score should be high/critical
        double riskScore = detector.calculateRiskScore(cycle);
        assertTrue(riskScore >= 0.80, "Tight 3-hop ring with 98% symmetry must score >= 0.80");
        assertEquals(FraudRingVerdict.RecommendedAction.QUARANTINE_PAYMENT, detector.determineAction(riskScore));
    }

    @Test
    @DisplayName("Should respect max depth limit and avoid detecting loops longer than threshold")
    void testDepthBoundedSearch() {
        ReflectionTestUtils.setField(detector, "maxCycleDepth", 3); // Max depth 3

        // Build a 5-hop chain: A -> B -> C -> D -> E
        graph.addEdge(createEdge("e1", "acc_1", "acc_2", new BigDecimal("100.00")));
        graph.addEdge(createEdge("e2", "acc_2", "acc_3", new BigDecimal("100.00")));
        graph.addEdge(createEdge("e3", "acc_3", "acc_4", new BigDecimal("100.00")));
        graph.addEdge(createEdge("e4", "acc_4", "acc_5", new BigDecimal("100.00")));

        // Closing Edge: acc_5 -> acc_1 (5 hops, exceeds max depth 3)
        GraphEdge closingEdge = createEdge("e5", "acc_5", "acc_1", new BigDecimal("100.00"));

        Optional<DetectedCycle> cycleOpt = detector.detectCycle(graph, closingEdge);
        assertTrue(cycleOpt.isEmpty(), "Cycles exceeding maxCycleDepth must be ignored");
    }

    private GraphEdge createEdge(String id, String src, String dst, BigDecimal amount) {
        return GraphEdge.builder()
                .edgeId(id)
                .transactionId("tx_" + id)
                .sourceAccountId(src)
                .targetAccountId(dst)
                .amount(amount)
                .currency("INR")
                .timestamp(Instant.now())
                .build();
    }
}
