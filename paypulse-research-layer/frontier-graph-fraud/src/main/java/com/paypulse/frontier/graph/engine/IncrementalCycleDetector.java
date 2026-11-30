package com.paypulse.frontier.graph.engine;

import com.paypulse.frontier.graph.model.DetectedCycle;
import com.paypulse.frontier.graph.model.FraudRingVerdict;
import com.paypulse.frontier.graph.model.GraphEdge;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * In-stream incremental cycle mining engine.
 * Detects circular money routing (mule rings) as new transactions arrive.
 */
@Slf4j
@Component
public class IncrementalCycleDetector {

    @Value("${frontier.graph.max-cycle-depth:6}")
    private int maxCycleDepth;

    @Value("${frontier.graph.risk-threshold-quarantine:0.80}")
    private double quarantineThreshold;

    public Optional<DetectedCycle> detectCycle(StreamingDirectedGraph graph, GraphEdge newEdge) {
        String start = newEdge.getTargetAccountId();
        String destination = newEdge.getSourceAccountId();

        // Search for path from target back to source: target ~> source
        List<GraphEdge> pathEdges = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(destination); // Don't allow looping back to destination early

        boolean pathFound = dfsFindPath(graph, start, destination, visited, pathEdges, 0, maxCycleDepth - 1);

        if (!pathFound) {
            return Optional.empty();
        }

        // Cycle closed: newEdge (source -> target) followed by pathEdges (target -> ... -> source)
        List<GraphEdge> fullCycleEdges = new ArrayList<>();
        fullCycleEdges.add(newEdge);
        fullCycleEdges.addAll(pathEdges);

        List<String> orderedAccounts = new ArrayList<>();
        orderedAccounts.add(newEdge.getSourceAccountId());
        for (GraphEdge e : fullCycleEdges) {
            orderedAccounts.add(e.getTargetAccountId());
        }

        // Compute cycle metrics
        BigDecimal min = fullCycleEdges.stream().map(GraphEdge::getAmount).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal max = fullCycleEdges.stream().map(GraphEdge::getAmount).max(BigDecimal::compareTo).orElse(BigDecimal.ONE);
        BigDecimal sum = fullCycleEdges.stream().map(GraphEdge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        double symmetry = max.compareTo(BigDecimal.ZERO) > 0 ?
                min.divide(max, 4, RoundingMode.HALF_UP).doubleValue() : 0.0;

        Instant earliest = fullCycleEdges.stream().map(GraphEdge::getTimestamp).min(Instant::compareTo).orElse(Instant.now());
        Instant latest = fullCycleEdges.stream().map(GraphEdge::getTimestamp).max(Instant::compareTo).orElse(Instant.now());
        long durationSec = Math.max(0, Duration.between(earliest, latest).getSeconds());

        String cycleId = "ring_" + UUID.randomUUID().toString().substring(0, 8);

        DetectedCycle cycle = DetectedCycle.builder()
                .cycleId(cycleId)
                .orderedAccounts(orderedAccounts)
                .hopCount(fullCycleEdges.size())
                .closingTransactionId(newEdge.getTransactionId())
                .edges(fullCycleEdges)
                .minAmount(min)
                .maxAmount(max)
                .totalVolume(sum)
                .recirculationRatio(symmetry)
                .durationSeconds(durationSec)
                .build();

        log.warn("Detected circular fraud ring [{}]: Hops={}, Accounts={}, Symmetry={}%",
                cycleId, cycle.getHopCount(), orderedAccounts, String.format("%.2f", symmetry * 100));

        return Optional.of(cycle);
    }

    private boolean dfsFindPath(
            StreamingDirectedGraph graph,
            String current,
            String destination,
            Set<String> visited,
            List<GraphEdge> currentPath,
            int currentDepth,
            int maxDepth
    ) {
        if (current.equals(destination)) {
            return true;
        }
        if (currentDepth >= maxDepth) {
            return false;
        }

        visited.add(current);

        for (GraphEdge edge : graph.getOutgoingEdges(current)) {
            String next = edge.getTargetAccountId();

            if (next.equals(destination)) {
                currentPath.add(edge);
                return true;
            }

            if (!visited.contains(next)) {
                currentPath.add(edge);
                if (dfsFindPath(graph, next, destination, visited, currentPath, currentDepth + 1, maxDepth)) {
                    return true;
                }
                currentPath.remove(currentPath.size() - 1);
            }
        }

        visited.remove(current);
        return false;
    }

    public double calculateRiskScore(DetectedCycle cycle) {
        double score = 0.30; // Base score for cycle existence

        // 1. Hop Tightness (tight rings 3-4 hops are classic mule rings)
        if (cycle.getHopCount() == 3) {
            score += 0.30;
        } else if (cycle.getHopCount() == 4) {
            score += 0.25;
        } else if (cycle.getHopCount() == 5) {
            score += 0.15;
        } else {
            score += 0.05;
        }

        // 2. High Recirculation Symmetry (clean capital recycling)
        if (cycle.getRecirculationRatio() >= 0.90) {
            score += 0.30;
        } else if (cycle.getRecirculationRatio() >= 0.75) {
            score += 0.15;
        }

        // 3. Temporal Velocity (completed in under 30 minutes)
        if (cycle.getDurationSeconds() <= 1800) {
            score += 0.10;
        }

        return BigDecimal.valueOf(Math.min(1.00, score))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public FraudRingVerdict.RingSeverity determineSeverity(double score) {
        if (score >= 0.85) return FraudRingVerdict.RingSeverity.CRITICAL;
        if (score >= 0.70) return FraudRingVerdict.RingSeverity.HIGH_RISK;
        if (score >= 0.50) return FraudRingVerdict.RingSeverity.SUSPICIOUS;
        return FraudRingVerdict.RingSeverity.NORMAL;
    }

    public FraudRingVerdict.RecommendedAction determineAction(double score) {
        if (score >= quarantineThreshold) {
            return FraudRingVerdict.RecommendedAction.QUARANTINE_PAYMENT;
        }
        if (score >= 0.50) {
            return FraudRingVerdict.RecommendedAction.ALERT_COMPLIANCE;
        }
        return FraudRingVerdict.RecommendedAction.ALLOW;
    }
}
