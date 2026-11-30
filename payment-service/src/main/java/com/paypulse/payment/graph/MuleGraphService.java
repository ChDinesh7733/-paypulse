package com.paypulse.payment.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Real-Time Continuous AML Behavioral Graph & Multi-Hop Smurfing Detection Engine.
 * Detects circular wash trading loops (A -> B -> C -> A), fan-in mule aggregation hubs,
 * and synthetic identity device fingerprint clustering.
 */
@Service
public class MuleGraphService {

    private static final Logger log = LoggerFactory.getLogger(MuleGraphService.class);

    private final Map<String, GraphNode> nodes = new ConcurrentHashMap<>();
    private final List<GraphEdge> edges = new CopyOnWriteArrayList<>();

    public MuleGraphService() {
        seedInitialRealisticGraph();
    }

    /**
     * Seeds initial graph with legitimate nodes and a realistic money mule smurfing ring.
     */
    public void seedInitialRealisticGraph() {
        nodes.clear();
        edges.clear();
        Instant now = Instant.now();

        // Legitimate Nodes
        addNode(new GraphNode("node_alice_01", "WALLET", "Alice (Tech Exec)", 12, false, now.minusSeconds(86400 * 30), "fp_apple_m3_a1", "192.168.1.10"));
        addNode(new GraphNode("node_bob_02", "WALLET", "Bob (Consultant)", 18, false, now.minusSeconds(86400 * 45), "fp_dell_xps_b2", "192.168.1.15"));
        addNode(new GraphNode("node_citadel_03", "MERCHANT", "Citadel Liquidity Hub", 5, false, now.minusSeconds(86400 * 180), "fp_srv_aws_c3", "54.210.88.1"));

        // Mule Ring 1: Circular Wash Ring (A -> B -> C -> D -> A)
        addNode(new GraphNode("mule_alpha_10", "WALLET", "Mule Alpha (Ghost Account)", 85, false, now.minusSeconds(3600), "fp_canvas_bot_99", "185.220.101.5"));
        addNode(new GraphNode("mule_bravo_11", "WALLET", "Mule Bravo (Proxy Shell)", 82, false, now.minusSeconds(3400), "fp_canvas_bot_99", "185.220.101.5"));
        addNode(new GraphNode("mule_charlie_12", "WALLET", "Mule Charlie (Smurf Node)", 88, false, now.minusSeconds(3200), "fp_canvas_bot_99", "185.220.101.5"));
        addNode(new GraphNode("mule_delta_13", "WALLET", "Mule Delta (Hop Layer)", 80, false, now.minusSeconds(3000), "fp_canvas_bot_99", "185.220.101.5"));

        // Mule Ring 2: Fan-In Cashout Hub
        addNode(new GraphNode("smurf_in_20", "WALLET", "Smurf Inflow 1", 75, false, now.minusSeconds(1800), "fp_android_smurf_01", "104.244.72.11"));
        addNode(new GraphNode("smurf_in_21", "WALLET", "Smurf Inflow 2", 78, false, now.minusSeconds(1700), "fp_android_smurf_02", "104.244.72.12"));
        addNode(new GraphNode("smurf_in_22", "WALLET", "Smurf Inflow 3", 72, false, now.minusSeconds(1600), "fp_android_smurf_03", "104.244.72.13"));
        addNode(new GraphNode("hub_cashout_99", "MERCHANT", "Shadow OTC Cashout Hub", 96, false, now.minusSeconds(1200), "fp_tor_exit_node", "198.51.100.99"));

        // Legitimate Edge
        addEdge(new GraphEdge("edge_legit_01", "node_alice_01", "node_citadel_03", new BigDecimal("1250.00"), now.minusSeconds(7200), "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_legit_02", "node_bob_02", "node_citadel_03", new BigDecimal("840.00"), now.minusSeconds(5400), "UPI", "FINANCIAL_TRANSFER"));

        // Circular Ring Edges: Alpha -> Bravo -> Charlie -> Delta -> Alpha ($4,900 smurfing)
        addEdge(new GraphEdge("edge_mule_10", "mule_alpha_10", "mule_bravo_11", new BigDecimal("4900.00"), now.minusSeconds(3000), "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_mule_11", "mule_bravo_11", "mule_charlie_12", new BigDecimal("4850.00"), now.minusSeconds(2700), "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_mule_12", "mule_charlie_12", "mule_delta_13", new BigDecimal("4800.00"), now.minusSeconds(2400), "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_mule_13", "mule_delta_13", "mule_alpha_10", new BigDecimal("4750.00"), now.minusSeconds(2100), "FEDNOW", "FINANCIAL_TRANSFER"));

        // Fan-In Aggregation Hub Edges: Smurfs -> Cashout Hub
        addEdge(new GraphEdge("edge_smurf_20", "smurf_in_20", "hub_cashout_99", new BigDecimal("2800.00"), now.minusSeconds(1500), "UPI", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_smurf_21", "smurf_in_21", "hub_cashout_99", new BigDecimal("2900.00"), now.minusSeconds(1400), "UPI", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("edge_smurf_22", "smurf_in_22", "hub_cashout_99", new BigDecimal("2850.00"), now.minusSeconds(1300), "UPI", "FINANCIAL_TRANSFER"));
    }

    public void addNode(GraphNode node) {
        nodes.put(node.nodeId(), node);
    }

    public void addEdge(GraphEdge edge) {
        edges.add(edge);
    }

    /**
     * Executes multi-hop graph algorithms to detect circular wash trading, fan-in aggregation hubs,
     * and synthetic identity device clustering.
     */
    public List<MuleDetectionResult> detectMuleRings() {
        List<MuleDetectionResult> results = new ArrayList<>();

        // 1. Detect Circular Loops (BFS cycle search for path length between 3 and 6 hops)
        results.addAll(detectCircularWashTrading());

        // 2. Detect Fan-In Aggregation Hubs
        results.addAll(detectFanInAggregationHubs());

        // 3. Detect Device Fingerprint Synthetic Identity Clustering
        results.addAll(detectDeviceClustering());

        log.info("Graph AML scan complete. Identified {} high-risk mule/smurfing clusters.", results.size());
        return results;
    }

    private List<MuleDetectionResult> detectCircularWashTrading() {
        List<MuleDetectionResult> loops = new ArrayList<>();
        Map<String, List<String>> adj = new HashMap<>();
        Map<String, BigDecimal> edgeAmounts = new HashMap<>();

        for (GraphEdge e : edges) {
            adj.computeIfAbsent(e.sourceNodeId(), k -> new ArrayList<>()).add(e.targetNodeId());
            edgeAmounts.put(e.sourceNodeId() + "->" + e.targetNodeId(), e.amountUsd());
        }

        Set<String> visitedCycles = new HashSet<>();

        for (String startNode : nodes.keySet()) {
            Queue<List<String>> queue = new LinkedList<>();
            queue.add(List.of(startNode));

            while (!queue.isEmpty()) {
                List<String> path = queue.poll();
                if (path.size() > 5) continue; // limit depth to 5 hops

                String current = path.get(path.size() - 1);
                List<String> neighbors = adj.getOrDefault(current, Collections.emptyList());

                for (String neighbor : neighbors) {
                    if (neighbor.equals(startNode) && path.size() >= 3) {
                        // Found closed loop: start -> ... -> start
                        List<String> cycleSorted = new ArrayList<>(path);
                        Collections.sort(cycleSorted);
                        String cycleKey = String.join("-", cycleSorted);

                        if (!visitedCycles.contains(cycleKey)) {
                            visitedCycles.add(cycleKey);

                            BigDecimal totalVol = BigDecimal.ZERO;
                            for (int i = 0; i < path.size(); i++) {
                                String from = path.get(i);
                                String to = (i == path.size() - 1) ? startNode : path.get(i + 1);
                                totalVol = totalVol.add(edgeAmounts.getOrDefault(from + "->" + to, BigDecimal.ZERO));
                            }

                            List<String> fullHop = new ArrayList<>(path);
                            fullHop.add(startNode);

                            loops.add(new MuleDetectionResult(
                                "RING-LOOP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                                MuleRingPattern.CIRCULAR_WASH_ROUNDTRIP,
                                94,
                                new ArrayList<>(path),
                                fullHop,
                                totalVol,
                                "QUARANTINE_RING",
                                "Detected closed multi-hop wash trading loop (" + path.size() + " hops) laundering $" + totalVol + " with circular round-trip topology.",
                                Instant.now()
                            ));
                        }
                    } else if (!path.contains(neighbor)) {
                        List<String> newPath = new ArrayList<>(path);
                        newPath.add(neighbor);
                        queue.add(newPath);
                    }
                }
            }
        }
        return loops;
    }

    private List<MuleDetectionResult> detectFanInAggregationHubs() {
        List<MuleDetectionResult> hubs = new ArrayList<>();
        Map<String, Set<String>> inSources = new HashMap<>();
        Map<String, BigDecimal> inVolume = new HashMap<>();

        for (GraphEdge e : edges) {
            inSources.computeIfAbsent(e.targetNodeId(), k -> new HashSet<>()).add(e.sourceNodeId());
            inVolume.merge(e.targetNodeId(), e.amountUsd(), BigDecimal::add);
        }

        for (Map.Entry<String, Set<String>> entry : inSources.entrySet()) {
            String targetNodeId = entry.getKey();
            Set<String> sources = entry.getValue();

            // If 3 or more distinct sources concentrate funds into 1 target hub
            if (sources.size() >= 3) {
                BigDecimal totalVol = inVolume.getOrDefault(targetNodeId, BigDecimal.ZERO);
                List<String> involved = new ArrayList<>(sources);
                involved.add(targetNodeId);

                hubs.add(new MuleDetectionResult(
                    "HUB-FANIN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                    MuleRingPattern.FAN_IN_AGGREGATION,
                    88,
                    involved,
                    involved,
                    totalVol,
                    "QUARANTINE_RING",
                    "Fan-in concentration detected: " + sources.size() + " distinct mule accounts rapidly aggregating $" + totalVol + " into target hub [" + targetNodeId + "].",
                    Instant.now()
                ));
            }
        }
        return hubs;
    }

    private List<MuleDetectionResult> detectDeviceClustering() {
        List<MuleDetectionResult> clusters = new ArrayList<>();
        Map<String, List<String>> deviceToNodes = new HashMap<>();

        for (GraphNode node : nodes.values()) {
            if (node.deviceFingerprint() != null && !node.deviceFingerprint().isBlank() && !node.deviceFingerprint().startsWith("fp_srv_")) {
                deviceToNodes.computeIfAbsent(node.deviceFingerprint(), k -> new ArrayList<>()).add(node.nodeId());
            }
        }

        for (Map.Entry<String, List<String>> entry : deviceToNodes.entrySet()) {
            String fp = entry.getKey();
            List<String> nodeIds = entry.getValue();

            if (nodeIds.size() >= 3) {
                clusters.add(new MuleDetectionResult(
                    "CLUSTER-DEVICE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                    MuleRingPattern.DEVICE_FINGERPRINT_CLUSTERING,
                    96,
                    nodeIds,
                    nodeIds,
                    BigDecimal.ZERO,
                    "QUARANTINE_RING",
                    "Synthetic identity collision: " + nodeIds.size() + " distinct accounts sharing identical hardware fingerprint [" + fp + "].",
                    Instant.now()
                ));
            }
        }
        return clusters;
    }

    /**
     * Quarantines a specific node and freezes funds in AML escrow.
     */
    public boolean quarantineNode(String nodeId) {
        GraphNode existing = nodes.get(nodeId);
        if (existing == null) return false;

        GraphNode updated = new GraphNode(
            existing.nodeId(),
            existing.entityType(),
            existing.label(),
            99, // Max risk
            true, // Quarantined
            existing.firstSeen(),
            existing.deviceFingerprint(),
            existing.ipAddress()
        );
        nodes.put(nodeId, updated);
        log.warn("MULE GRAPH QUARANTINE: Entity [{}] locked and frozen in escrow.", nodeId);
        return true;
    }

    /**
     * Quarantines an entire identified mule cluster.
     */
    public int quarantineCluster(List<String> nodeIds) {
        int count = 0;
        for (String id : nodeIds) {
            if (quarantineNode(id)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Dynamically injects a new 4-hop synthetic smurfing ring for live interactive demo.
     */
    public String injectSyntheticSmurfingAttack() {
        Instant now = Instant.now();
        String tag = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String n1 = "synth_smurf_" + tag + "_01";
        String n2 = "synth_smurf_" + tag + "_02";
        String n3 = "synth_smurf_" + tag + "_03";
        String n4 = "synth_smurf_" + tag + "_04";
        String fp = "fp_burst_bot_" + tag;

        addNode(new GraphNode(n1, "WALLET", "Synth Bot " + tag + "-1", 89, false, now, fp, "198.51.100.40"));
        addNode(new GraphNode(n2, "WALLET", "Synth Bot " + tag + "-2", 87, false, now, fp, "198.51.100.41"));
        addNode(new GraphNode(n3, "WALLET", "Synth Bot " + tag + "-3", 91, false, now, fp, "198.51.100.42"));
        addNode(new GraphNode(n4, "WALLET", "Synth Bot " + tag + "-4", 93, false, now, fp, "198.51.100.43"));

        addEdge(new GraphEdge("e_syn_" + tag + "_1", n1, n2, new BigDecimal("3800.00"), now, "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("e_syn_" + tag + "_2", n2, n3, new BigDecimal("3750.00"), now, "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("e_syn_" + tag + "_3", n3, n4, new BigDecimal("3700.00"), now, "FEDNOW", "FINANCIAL_TRANSFER"));
        addEdge(new GraphEdge("e_syn_" + tag + "_4", n4, n1, new BigDecimal("3650.00"), now, "FEDNOW", "FINANCIAL_TRANSFER"));

        return tag;
    }

    public Map<String, Object> getTopology() {
        Map<String, Object> topo = new LinkedHashMap<>();
        topo.put("nodes", new ArrayList<>(nodes.values()));
        topo.put("edges", new ArrayList<>(edges));
        topo.put("totalNodes", nodes.size());
        topo.put("totalEdges", edges.size());

        long quarantined = nodes.values().stream().filter(GraphNode::isQuarantined).count();
        topo.put("quarantinedCount", quarantined);

        BigDecimal totalVol = edges.stream().map(GraphEdge::amountUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
        topo.put("totalVolumeUsd", totalVol);
        return topo;
    }
}
