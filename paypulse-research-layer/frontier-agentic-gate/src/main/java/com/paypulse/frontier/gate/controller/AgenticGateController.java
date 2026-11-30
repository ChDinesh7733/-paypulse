package com.paypulse.frontier.gate.controller;

import com.paypulse.frontier.gate.model.*;
import com.paypulse.frontier.gate.service.FiveLayerCommerceDataPlane;
import com.paypulse.frontier.gate.service.ProofOfTaskExecutionVerifier;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1/agentic")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Agentic Payment Gate & 5-Layer Data Plane", description = "HTTP 402 Payment Challenges, Proof of Task Execution (PoTE) and Streaming Commerce Telemetry")
@CrossOrigin(origins = "*")
public class AgenticGateController {

    private final ProofOfTaskExecutionVerifier poteVerifier;
    private final FiveLayerCommerceDataPlane dataPlane;

    @PostMapping("/challenge")
    @Operation(summary = "Generate an HTTP 402 payment challenge for an autonomous agent", description = "Emits WWW-Authenticate challenge specifying required settlement bounds and nonces.")
    public ResponseEntity<AgentChallenge> createChallenge(
            @RequestParam(defaultValue = "/api/v1/agentic/fulfillment/execute") String resourceUri,
            @RequestParam(defaultValue = "10.00") BigDecimal amount,
            @RequestParam(defaultValue = "USD") String currency) {

        long now = System.currentTimeMillis();
        String challengeId = "CHALLENGE-" + UUID.randomUUID().toString().substring(0, 8);
        AgentChallenge challenge = AgentChallenge.builder()
                .challengeId(challengeId)
                .realm("PayPulseAgenticCommerce")
                .resourceUri(resourceUri)
                .requiredAmount(amount)
                .currency(currency)
                .issuedTimestamp(now)
                .expiryTimestamp(now + 60000)
                .nonce(UUID.randomUUID().toString())
                .build();

        return ResponseEntity.ok(challenge);
    }

    @PostMapping("/verify-pote")
    @Operation(summary = "Verify Proof of Task Execution (PoTE) / A-JWT token", description = "Validates input prompt hash, tool execution outputs, delegation depth, and spending limits.")
    public ResponseEntity<Map<String, Object>> verifyPoTe(
            @RequestBody ProofOfTaskExecution pote,
            @RequestParam(required = false) String rawInputContext,
            @RequestParam(required = false) String rawToolOutputs) {

        ProofOfTaskExecutionVerifier.PoTeValidationResult result =
                poteVerifier.verifyPoTe(pote, rawInputContext, rawToolOutputs);

        return ResponseEntity.ok(Map.of(
                "poteId", pote.getPoteId(),
                "agentDid", pote.getAgentDid(),
                "valid", result.isValid(),
                "reason", result.getRejectionReason(),
                "digest", pote.computeDigest()
        ));
    }

    @PostMapping("/data-plane/stream")
    @Operation(summary = "Publish event and evaluate real-time risk hold", description = "Streams telemetry across the 5 layers and evaluates whether to insert dynamic hold before capture.")
    public ResponseEntity<RiskHoldEvaluation> streamAndEvaluateRisk(
            @RequestParam String gtxId,
            @RequestParam String agentDid,
            @RequestParam BigDecimal amount,
            @RequestParam(defaultValue = "1") int delegationDepth,
            @RequestParam(defaultValue = "false") boolean isNewMerchant,
            @RequestParam(defaultValue = "false") boolean velocitySurge) {

        // Layer 1: Agent Event
        dataPlane.publishEvent(CommerceLayer.AGENT, gtxId, agentDid, "TASK_DISPATCH", "Amount=" + amount);
        // Layer 2: Identity Event
        dataPlane.publishEvent(CommerceLayer.IDENTITY, gtxId, agentDid, "DID_RESOLVED", "Depth=" + delegationDepth);
        // Layer 3: Processor Event
        dataPlane.publishEvent(CommerceLayer.PROCESSOR, gtxId, agentDid, "RESERVE_HOLD_REQUESTED", "Amount=" + amount);

        // Layer 4: Evaluate Risk & Insert Hold if needed
        RiskHoldEvaluation riskEval = dataPlane.evaluateRiskAndInsertHold(
                gtxId, agentDid, amount, delegationDepth, isNewMerchant, velocitySurge);

        // Layer 5: Audit Event
        dataPlane.publishEvent(CommerceLayer.AUDIT, gtxId, agentDid, "RISK_DECISION_COMMITTED",
                "Status=" + riskEval.getStatus() + ", Hold=" + riskEval.isHoldInserted());

        return ResponseEntity.ok(riskEval);
    }

    @PostMapping("/fulfillment/execute")
    @Operation(summary = "Execute protected fulfillment task", description = "Gated endpoint requiring valid HTTP 402 payment authorization header.")
    public ResponseEntity<Map<String, Object>> executeFulfillment(
            @RequestBody Map<String, Object> taskPayload) {
        return ResponseEntity.ok(Map.of(
                "status", "FULFILLMENT_COMPLETED",
                "message", "Service payload successfully delivered to agent.",
                "taskId", UUID.randomUUID().toString(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    @GetMapping("/data-plane/telemetry")
    @Operation(summary = "Retrieve real-time 5-layer commerce telemetry events", description = "Returns active streaming event log across Agent, Identity, Processor, Risk, and Audit layers.")
    public ResponseEntity<List<CommerceEvent>> getTelemetry() {
        return ResponseEntity.ok(dataPlane.getAllRecentEvents());
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "frontier-agentic-gate",
                "port", "8103",
                "gateStandard", "HTTP-402-PoTE-5LayerDataPlane"
        ));
    }
}
