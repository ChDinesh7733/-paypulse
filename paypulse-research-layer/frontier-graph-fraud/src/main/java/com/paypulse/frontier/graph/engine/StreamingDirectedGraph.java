package com.paypulse.frontier.graph.engine;

import com.paypulse.frontier.graph.model.GraphEdge;
import com.paypulse.frontier.graph.model.GraphNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * High-concurrency in-memory directed transaction graph with rolling TTL eviction.
 */
@Slf4j
@Component
public class StreamingDirectedGraph {

    // Adjacency Map: Source Account ID -> List of Outgoing Directed Edges
    private final Map<String, List<GraphEdge>> adjacencyMap = new ConcurrentHashMap<>();

    // Vertex Directory: Account ID -> GraphNode summary
    private final Map<String, GraphNode> nodeDirectory = new ConcurrentHashMap<>();

    public synchronized void addEdge(GraphEdge edge) {
        adjacencyMap.computeIfAbsent(edge.getSourceAccountId(), k -> new CopyOnWriteArrayList<>()).add(edge);

        // Update Source Node Stats
        nodeDirectory.compute(edge.getSourceAccountId(), (id, existing) -> {
            if (existing == null) {
                return GraphNode.builder()
                        .accountId(id)
                        .inDegree(0)
                        .outDegree(1)
                        .totalSent(edge.getAmount())
                        .totalReceived(BigDecimal.ZERO)
                        .firstSeenAt(edge.getTimestamp())
                        .lastSeenAt(edge.getTimestamp())
                        .build();
            } else {
                existing.setOutDegree(existing.getOutDegree() + 1);
                existing.setTotalSent(existing.getTotalSent().add(edge.getAmount()));
                existing.setLastSeenAt(edge.getTimestamp());
                return existing;
            }
        });

        // Update Target Node Stats
        nodeDirectory.compute(edge.getTargetAccountId(), (id, existing) -> {
            if (existing == null) {
                return GraphNode.builder()
                        .accountId(id)
                        .inDegree(1)
                        .outDegree(0)
                        .totalSent(BigDecimal.ZERO)
                        .totalReceived(edge.getAmount())
                        .firstSeenAt(edge.getTimestamp())
                        .lastSeenAt(edge.getTimestamp())
                        .build();
            } else {
                existing.setInDegree(existing.getInDegree() + 1);
                existing.setTotalReceived(existing.getTotalReceived().add(edge.getAmount()));
                existing.setLastSeenAt(edge.getTimestamp());
                return existing;
            }
        });
    }

    public List<GraphEdge> getOutgoingEdges(String accountId) {
        return adjacencyMap.getOrDefault(accountId, Collections.emptyList());
    }

    public void evictExpiredEdges(Duration maxAge) {
        Instant cutoff = Instant.now().minus(maxAge);
        int removedCount = 0;

        for (Map.Entry<String, List<GraphEdge>> entry : adjacencyMap.entrySet()) {
            List<GraphEdge> edges = entry.getValue();
            boolean changed = edges.removeIf(e -> e.getTimestamp().isBefore(cutoff));
            if (changed) removedCount++;
        }

        if (removedCount > 0) {
            log.debug("Evicted expired transaction edges older than {}", maxAge);
        }
    }

    public int getNodeCount() {
        return nodeDirectory.size();
    }

    public int getEdgeCount() {
        return adjacencyMap.values().stream().mapToInt(List::size).sum();
    }

    public Map<String, Object> getTopologySummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalNodes", getNodeCount());
        summary.put("totalActiveEdges", getEdgeCount());
        summary.put("accountsTracked", new ArrayList<>(nodeDirectory.keySet()));
        return summary;
    }

    public void clear() {
        adjacencyMap.clear();
        nodeDirectory.clear();
    }
}
