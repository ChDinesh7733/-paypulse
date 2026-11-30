package com.paypulse.frontier.graph.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.graph.engine.IncrementalCycleDetector;
import com.paypulse.frontier.graph.engine.StreamingDirectedGraph;
import com.paypulse.frontier.graph.entity.FraudRingEntity;
import com.paypulse.frontier.graph.entity.GraphScanAuditEntity;
import com.paypulse.frontier.graph.entity.QuarantinedAccountEntity;
import com.paypulse.frontier.graph.model.*;
import com.paypulse.frontier.graph.repository.FraudRingRepository;
import com.paypulse.frontier.graph.repository.GraphScanAuditRepository;
import com.paypulse.frontier.graph.repository.QuarantinedAccountRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GraphFraudService {

    private final StreamingDirectedGraph graph;
    private final IncrementalCycleDetector cycleDetector;
    private final FraudRingRepository ringRepository;
    private final GraphScanAuditRepository auditRepository;
    private final QuarantinedAccountRepository quarantinedRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public FraudRingVerdict evaluateStreamPayment(StreamingPaymentEvent event) {
        long start = System.nanoTime();

        // 1. Check if source account is currently quarantined
        if (quarantinedRepository.existsByAccountIdAndStatus(event.getSourceAccountId(), "FROZEN")) {
            log.warn("Payment rejected: Source account [{}] is FROZEN in quarantine.", event.getSourceAccountId());
            return buildVerdict(event.getTransactionId(), false, 1.00,
                    FraudRingVerdict.RingSeverity.CRITICAL,
                    FraudRingVerdict.RecommendedAction.QUARANTINE_PAYMENT,
                    null, start);
        }

        GraphEdge newEdge = GraphEdge.builder()
                .edgeId("edge_" + UUID.randomUUID().toString().substring(0, 8))
                .transactionId(event.getTransactionId())
                .sourceAccountId(event.getSourceAccountId())
                .targetAccountId(event.getTargetAccountId())
                .amount(event.getAmount())
                .currency(event.getCurrency())
                .timestamp(event.getTimestamp() != null ? event.getTimestamp() : Instant.now())
                .build();

        // 2. In-stream cycle mining before committing edge
        Optional<DetectedCycle> detectedCycleOpt = cycleDetector.detectCycle(graph, newEdge);

        boolean ringDetected = detectedCycleOpt.isPresent();
        double riskScore = 0.05;
        FraudRingVerdict.RingSeverity severity = FraudRingVerdict.RingSeverity.NORMAL;
        FraudRingVerdict.RecommendedAction action = FraudRingVerdict.RecommendedAction.ALLOW;
        DetectedCycle cycle = null;
        String ringId = null;

        if (ringDetected) {
            cycle = detectedCycleOpt.get();
            ringId = cycle.getCycleId();
            riskScore = cycleDetector.calculateRiskScore(cycle);
            severity = cycleDetector.determineSeverity(riskScore);
            action = cycleDetector.determineAction(riskScore);

            // Persist Fraud Ring Entity
            try {
                String pathJson = objectMapper.writeValueAsString(cycle.getOrderedAccounts());
                FraudRingEntity ringEntity = FraudRingEntity.builder()
                        .ringId(cycle.getCycleId())
                        .cyclePathJson(pathJson)
                        .hopCount(cycle.getHopCount())
                        .totalVolume(cycle.getTotalVolume())
                        .recirculationRatio(cycle.getRecirculationRatio())
                        .durationSeconds(cycle.getDurationSeconds())
                        .riskScore(riskScore)
                        .severity(severity.name())
                        .actionTaken(action.name())
                        .detectedAt(Instant.now())
                        .build();
                ringRepository.save(ringEntity);
            } catch (Exception e) {
                log.error("Failed to serialize fraud ring path: {}", e.getMessage());
            }

            // If Quarantine action triggered, freeze all involved accounts
            if (action == FraudRingVerdict.RecommendedAction.QUARANTINE_PAYMENT) {
                log.error("QUARANTINE TRIGGERED: Freezing all {} accounts in ring [{}]",
                        cycle.getOrderedAccounts().size(), cycle.getCycleId());
                for (String acc : cycle.getOrderedAccounts()) {
                    if (!quarantinedRepository.existsById(acc)) {
                        quarantinedRepository.save(QuarantinedAccountEntity.builder()
                                .accountId(acc)
                                .associatedRingId(cycle.getCycleId())
                                .quarantinedAt(Instant.now())
                                .status("FROZEN")
                                .build());
                    }
                }
            }
        }

        // Commit edge to the sliding-window graph
        graph.addEdge(newEdge);

        return buildVerdict(event.getTransactionId(), ringDetected, riskScore, severity, action, cycle, start);
    }

    private FraudRingVerdict buildVerdict(
            String txId,
            boolean ringDetected,
            double riskScore,
            FraudRingVerdict.RingSeverity severity,
            FraudRingVerdict.RecommendedAction action,
            DetectedCycle cycle,
            long startNano
    ) {
        double elapsedMs = (System.nanoTime() - startNano) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        FraudRingVerdict verdict = FraudRingVerdict.builder()
                .transactionId(txId)
                .ringDetected(ringDetected)
                .riskScore(riskScore)
                .severity(severity)
                .action(action)
                .detectedCycle(cycle)
                .evaluationLatencyMs(elapsedMs)
                .evaluatedAt(Instant.now())
                .build();

        // Audit Record
        auditRepository.save(GraphScanAuditEntity.builder()
                .scanId(UUID.randomUUID().toString())
                .transactionId(txId)
                .sourceAccount(cycle != null && !cycle.getOrderedAccounts().isEmpty() ? cycle.getOrderedAccounts().get(0) : "STREAM")
                .targetAccount(cycle != null && cycle.getOrderedAccounts().size() > 1 ? cycle.getOrderedAccounts().get(1) : "STREAM")
                .amount(cycle != null ? cycle.getTotalVolume() : BigDecimal.ZERO)
                .cycleDetected(ringDetected)
                .ringId(cycle != null ? cycle.getCycleId() : null)
                .scanLatencyMs(elapsedMs)
                .scannedAt(Instant.now())
                .build());

        return verdict;
    }

    @Transactional
    public void unfreezeAccount(String accountId) {
        quarantinedRepository.findById(accountId).ifPresent(entity -> {
            entity.setStatus("CLEARED");
            quarantinedRepository.save(entity);
            log.info("Compliance analyst CLEARED quarantined account [{}]", accountId);
        });
    }

    public Map<String, Object> getGraphTopology() {
        return graph.getTopologySummary();
    }

    public List<FraudRingEntity> getAllRings() {
        return ringRepository.findTop20ByOrderByDetectedAtDesc();
    }

    public Optional<FraudRingEntity> getRingById(String ringId) {
        return ringRepository.findById(ringId);
    }

    public List<GraphScanAuditEntity> getRecentAudits() {
        return auditRepository.findTop20ByOrderByScannedAtDesc();
    }

    public List<QuarantinedAccountEntity> getQuarantinedAccounts() {
        return quarantinedRepository.findAll();
    }

    @PostConstruct
    public void seedCanonicalFraudRing() {
        if (ringRepository.count() > 0) return;
        log.info("Seeding canonical synthetic Mule Ring (A -> B -> C -> D -> A)...");

        // Leg 1: A -> B (₹50,000)
        evaluateStreamPayment(StreamingPaymentEvent.builder()
                .transactionId("tx_seed_mule_leg_1")
                .sourceAccountId("acc_mule_alpha")
                .targetAccountId("acc_mule_bravo")
                .currency("INR")
                .amount(new BigDecimal("50000.00"))
                .build());

        // Leg 2: B -> C (₹49,500)
        evaluateStreamPayment(StreamingPaymentEvent.builder()
                .transactionId("tx_seed_mule_leg_2")
                .sourceAccountId("acc_mule_bravo")
                .targetAccountId("acc_mule_charlie")
                .currency("INR")
                .amount(new BigDecimal("49500.00"))
                .build());

        // Leg 3: C -> D (₹49,000)
        evaluateStreamPayment(StreamingPaymentEvent.builder()
                .transactionId("tx_seed_mule_leg_3")
                .sourceAccountId("acc_mule_charlie")
                .targetAccountId("acc_mule_delta")
                .currency("INR")
                .amount(new BigDecimal("49000.00"))
                .build());

        // Leg 4: D -> A (₹48,800) -- CLOSES THE MULE RING!
        FraudRingVerdict verdict = evaluateStreamPayment(StreamingPaymentEvent.builder()
                .transactionId("tx_seed_mule_leg_4_close")
                .sourceAccountId("acc_mule_delta")
                .targetAccountId("acc_mule_alpha")
                .currency("INR")
                .amount(new BigDecimal("48800.00"))
                .build());

        log.info("Canonical Mule Ring closed! Verdict: ringDetected={}, riskScore={}, action={}",
                verdict.isRingDetected(), verdict.getRiskScore(), verdict.getAction());
    }
}
