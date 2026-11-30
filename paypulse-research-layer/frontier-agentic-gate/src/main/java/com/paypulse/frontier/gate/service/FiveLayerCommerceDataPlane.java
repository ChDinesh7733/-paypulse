package com.paypulse.frontier.gate.service;

import com.paypulse.frontier.gate.model.CommerceEvent;
import com.paypulse.frontier.gate.model.CommerceLayer;
import com.paypulse.frontier.gate.model.RiskHoldEvaluation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class FiveLayerCommerceDataPlane {

    @Value("${paypulse.frontier.agentic.risk-hold-threshold:0.75}")
    private double riskHoldThreshold;

    private final List<CommerceEvent> streamingEventStore = new CopyOnWriteArrayList<>();
    private final Map<String, RiskHoldEvaluation> riskEvaluations = new ConcurrentHashMap<>();

    /**
     * Publishes a real-time event to one of the 5 layers in the commerce data plane.
     */
    public CommerceEvent publishEvent(CommerceLayer layer, String gtxId, String agentDid, String action, String payload) {
        long now = System.currentTimeMillis();
        String eventId = "EVT-" + layer.name() + "-" + UUID.randomUUID().toString().substring(0, 8);
        String eventHash = computeSha256(String.format("%s|%s|%s|%s|%d", eventId, layer.name(), gtxId, action, now));

        CommerceEvent event = CommerceEvent.builder()
                .eventId(eventId)
                .layer(layer)
                .gtxId(gtxId)
                .agentDid(agentDid)
                .action(action)
                .payload(payload)
                .timestamp(now)
                .eventHash(eventHash)
                .build();

        streamingEventStore.add(event);
        log.info("[DATA-PLANE][{}] Published event {} for gtx {} (Action: {})", layer, eventId, gtxId, action);
        return event;
    }

    /**
     * Layer 4: Real-time risk hold evaluation.
     * Evaluates agent risk factors and dynamically inserts a hold before payment capture if threshold is exceeded.
     */
    public RiskHoldEvaluation evaluateRiskAndInsertHold(String gtxId, String agentDid, BigDecimal amount,
                                                       int delegationDepth, boolean isNewMerchant, boolean velocitySurge) {
        List<String> reasons = new ArrayList<>();
        double score = 0.10; // Baseline network risk

        // Factor 1: Delegation depth penalty
        if (delegationDepth > 2) {
            double depthPenalty = (delegationDepth - 2) * 0.18;
            score += depthPenalty;
            reasons.add(String.format("Deep agent delegation chain (depth=%d, penalty=+%.2f)", delegationDepth, depthPenalty));
        }

        // Factor 2: High value transaction
        if (amount != null && amount.compareTo(new BigDecimal("5000.00")) > 0) {
            score += 0.25;
            reasons.add("High-value autonomous transaction (> $5,000, penalty=+0.25)");
        }

        // Factor 3: Unfamiliar counterparty
        if (isNewMerchant) {
            score += 0.20;
            reasons.add("First-time merchant destination for agent (penalty=+0.20)");
        }

        // Factor 4: Velocity surge
        if (velocitySurge) {
            score += 0.30;
            reasons.add("Agentic burst velocity surge detected (penalty=+0.30)");
        }

        // Bound score between 0.00 and 1.00
        score = Math.min(1.00, Math.max(0.00, score));
        boolean holdInserted = score > riskHoldThreshold;
        String status = holdInserted ? "HOLD_PENDING_APPROVAL" : "CLEARED";

        RiskHoldEvaluation evaluation = RiskHoldEvaluation.builder()
                .gtxId(gtxId)
                .compositeRiskScore(Math.round(score * 100.0) / 100.0)
                .holdInserted(holdInserted)
                .status(status)
                .triggerReasons(reasons)
                .evaluationTimestamp(System.currentTimeMillis())
                .build();

        riskEvaluations.put(gtxId, evaluation);

        // Record in Risk Layer
        publishEvent(CommerceLayer.RISK, gtxId, agentDid,
                holdInserted ? "DYNAMIC_RISK_HOLD_INSERTED" : "RISK_INSPECTION_PASSED",
                "Score=" + evaluation.getCompositeRiskScore() + ", Status=" + status);

        if (holdInserted) {
            log.warn("[DATA-PLANE][RISK] Inserted dynamic risk hold for gtx {}. Score: {} > Threshold: {}",
                    gtxId, evaluation.getCompositeRiskScore(), riskHoldThreshold);
        }

        return evaluation;
    }

    public List<CommerceEvent> getEventsForGtx(String gtxId) {
        return streamingEventStore.stream()
                .filter(e -> Objects.equals(e.getGtxId(), gtxId))
                .toList();
    }

    public List<CommerceEvent> getAllRecentEvents() {
        return new ArrayList<>(streamingEventStore);
    }

    public RiskHoldEvaluation getRiskEvaluation(String gtxId) {
        return riskEvaluations.get(gtxId);
    }

    private String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
