package com.paypulse.frontier.gate;

import com.paypulse.frontier.gate.model.CommerceEvent;
import com.paypulse.frontier.gate.model.CommerceLayer;
import com.paypulse.frontier.gate.model.RiskHoldEvaluation;
import com.paypulse.frontier.gate.service.FiveLayerCommerceDataPlane;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Five-Layer Agentic Commerce Data Plane & Dynamic Risk Hold Tests")
class FiveLayerDataPlaneTest {

    private final FiveLayerCommerceDataPlane dataPlane = new FiveLayerCommerceDataPlane();

    public FiveLayerDataPlaneTest() {
        ReflectionTestUtils.setField(dataPlane, "riskHoldThreshold", 0.75);
    }

    @Test
    @DisplayName("Should publish streaming telemetry across all 5 decoupled layers")
    void shouldPublishAcrossFiveLayers() {
        String gtxId = "GTX-DATA-001";
        String agentDid = "did:paypulse:agent:audit-bot";

        dataPlane.publishEvent(CommerceLayer.AGENT, gtxId, agentDid, "PROMPT_EVALUATED", "task=infra");
        dataPlane.publishEvent(CommerceLayer.IDENTITY, gtxId, agentDid, "CREDENTIAL_VERIFIED", "issuer=W3C");
        dataPlane.publishEvent(CommerceLayer.PROCESSOR, gtxId, agentDid, "ROUTE_SELECTED", "rail=FPS");
        dataPlane.publishEvent(CommerceLayer.RISK, gtxId, agentDid, "RISK_INSPECTED", "score=0.15");
        dataPlane.publishEvent(CommerceLayer.AUDIT, gtxId, agentDid, "RECEIPT_COMMITTED", "status=final");

        List<CommerceEvent> events = dataPlane.getEventsForGtx(gtxId);
        assertEquals(5, events.size(), "Must contain 1 event per layer");
        assertTrue(events.stream().anyMatch(e -> e.getLayer() == CommerceLayer.AGENT));
        assertTrue(events.stream().anyMatch(e -> e.getLayer() == CommerceLayer.AUDIT));
    }

    @Test
    @DisplayName("Should insert dynamic risk hold when risk factors exceed threshold (>0.75)")
    void shouldInsertDynamicRiskHoldOnHighRisk() {
        String gtxId = "GTX-RISK-HIGH-001";
        String agentDid = "did:paypulse:agent:rogue-bot";

        // High value ($8000), deep delegation chain (depth=5), new merchant, velocity surge
        RiskHoldEvaluation evaluation = dataPlane.evaluateRiskAndInsertHold(
                gtxId, agentDid, new BigDecimal("8000.00"), 5, true, true);

        assertTrue(evaluation.isHoldInserted(), "Dynamic risk hold must be inserted");
        assertEquals("HOLD_PENDING_APPROVAL", evaluation.getStatus());
        assertTrue(evaluation.getCompositeRiskScore() > 0.75);
        assertFalse(evaluation.getTriggerReasons().isEmpty());
    }

    @Test
    @DisplayName("Should clear low-risk transaction without inserting hold")
    void shouldClearLowRiskTransaction() {
        String gtxId = "GTX-RISK-LOW-002";
        String agentDid = "did:paypulse:agent:routine-bot";

        RiskHoldEvaluation evaluation = dataPlane.evaluateRiskAndInsertHold(
                gtxId, agentDid, new BigDecimal("50.00"), 1, false, false);

        assertFalse(evaluation.isHoldInserted());
        assertEquals("CLEARED", evaluation.getStatus());
        assertTrue(evaluation.getCompositeRiskScore() <= 0.75);
    }
}
