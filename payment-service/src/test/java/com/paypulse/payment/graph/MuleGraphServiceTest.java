package com.paypulse.payment.graph;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MuleGraphServiceTest {

    private MuleGraphService graphService;

    @BeforeEach
    void setUp() {
        graphService = new MuleGraphService();
    }

    @Test
    @DisplayName("BFS cycle detection discovers circular 4-hop wash trading loop (Alpha -> Bravo -> Charlie -> Delta -> Alpha)")
    void testCircularWashDetection() {
        List<MuleDetectionResult> rings = graphService.detectMuleRings();

        MuleDetectionResult circularLoop = rings.stream()
            .filter(r -> r.pattern() == MuleRingPattern.CIRCULAR_WASH_ROUNDTRIP)
            .findFirst()
            .orElse(null);

        assertThat(circularLoop).isNotNull();
        assertThat(circularLoop.confidenceScore()).isGreaterThanOrEqualTo(90);
        assertThat(circularLoop.involvedNodeIds()).contains("mule_alpha_10", "mule_bravo_11", "mule_charlie_12", "mule_delta_13");
        assertThat(circularLoop.hopPath()).hasSize(5); // 4 hops + return to origin
        assertThat(circularLoop.recommendedAction()).isEqualTo("QUARANTINE_RING");
        assertThat(circularLoop.totalAggregatedVolumeUsd()).isGreaterThan(BigDecimal.valueOf(10000));
    }

    @Test
    @DisplayName("Fan-in aggregation hub detector catches multiple smurfs routing into single cashout conduit")
    void testFanInHubDetection() {
        List<MuleDetectionResult> rings = graphService.detectMuleRings();

        MuleDetectionResult fanInHub = rings.stream()
            .filter(r -> r.pattern() == MuleRingPattern.FAN_IN_AGGREGATION)
            .findFirst()
            .orElse(null);

        assertThat(fanInHub).isNotNull();
        assertThat(fanInHub.involvedNodeIds()).contains("hub_cashout_99");
        assertThat(fanInHub.involvedNodeIds()).contains("smurf_in_20", "smurf_in_21", "smurf_in_22");
        assertThat(fanInHub.narrativeSummary()).contains("hub_cashout_99");
    }

    @Test
    @DisplayName("Synthetic identity device clustering flags accounts sharing identical hardware canvas fingerprint")
    void testDeviceFingerprintClustering() {
        List<MuleDetectionResult> rings = graphService.detectMuleRings();

        MuleDetectionResult deviceCluster = rings.stream()
            .filter(r -> r.pattern() == MuleRingPattern.DEVICE_FINGERPRINT_CLUSTERING)
            .findFirst()
            .orElse(null);

        assertThat(deviceCluster).isNotNull();
        assertThat(deviceCluster.involvedNodeIds()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(deviceCluster.confidenceScore()).isGreaterThanOrEqualTo(95);
        assertThat(deviceCluster.narrativeSummary()).contains("fp_canvas_bot_99");
    }

    @Test
    @DisplayName("Quarantine action freezes mule nodes and updates risk score to 99")
    void testQuarantineNodes() {
        List<String> mulesToLock = List.of("mule_alpha_10", "mule_bravo_11");
        int count = graphService.quarantineCluster(mulesToLock);

        assertThat(count).isEqualTo(2);

        Map<String, Object> topo = graphService.getTopology();
        assertThat((long) topo.get("quarantinedCount")).isGreaterThanOrEqualTo(2L);

        @SuppressWarnings("unchecked")
        List<GraphNode> nodes = (List<GraphNode>) topo.get("nodes");
        GraphNode alpha = nodes.stream().filter(n -> n.nodeId().equals("mule_alpha_10")).findFirst().orElseThrow();
        assertThat(alpha.isQuarantined()).isTrue();
        assertThat(alpha.riskScore()).isEqualTo(99);
    }

    @Test
    @DisplayName("Simulate attack dynamically injects new 4-hop smurfing ring into topology")
    void testInjectAttack() {
        String tag = graphService.injectSyntheticSmurfingAttack();
        assertThat(tag).isNotBlank();

        Map<String, Object> topo = graphService.getTopology();
        assertThat((int) topo.get("totalNodes")).isGreaterThanOrEqualTo(15);

        List<MuleDetectionResult> rings = graphService.detectMuleRings();
        long circularCount = rings.stream().filter(r -> r.pattern() == MuleRingPattern.CIRCULAR_WASH_ROUNDTRIP).count();
        // Should have at least 2 circular rings now: the baseline ring + the injected ring
        assertThat(circularCount).isGreaterThanOrEqualTo(2);
    }
}
