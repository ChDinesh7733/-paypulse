package com.paypulse.payment.graph;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API for Graph-Based AML Mule Ring & Smurfing Detection.
 */
@RestController
@RequestMapping("/api/v1/aml/graph")
@CrossOrigin(origins = "*")
public class MuleGraphController {

    private final MuleGraphService graphService;

    public MuleGraphController(MuleGraphService graphService) {
        this.graphService = graphService;
    }

    @GetMapping("/topology")
    public ResponseEntity<Map<String, Object>> getTopology() {
        return ResponseEntity.ok(graphService.getTopology());
    }

    @PostMapping("/scan")
    public ResponseEntity<List<MuleDetectionResult>> scanMuleRings() {
        return ResponseEntity.ok(graphService.detectMuleRings());
    }

    @PostMapping("/quarantine")
    public ResponseEntity<Map<String, Object>> quarantineNodes(@RequestBody Map<String, List<String>> payload) {
        List<String> nodeIds = payload.getOrDefault("nodeIds", List.of());
        int count = graphService.quarantineCluster(nodeIds);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("status", "SUCCESS");
        resp.put("quarantinedCount", count);
        resp.put("message", count + " mule ring accounts locked and frozen in AML quarantine escrow.");
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/simulate-attack")
    public ResponseEntity<Map<String, Object>> simulateAttack() {
        String tag = graphService.injectSyntheticSmurfingAttack();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("status", "ATTACK_INJECTED");
        resp.put("ringTag", tag);
        resp.put("message", "Injected 4-hop synthetic money mule ring (Ring " + tag + ") into live transaction graph.");
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> resetGraph() {
        graphService.seedInitialRealisticGraph();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("status", "SUCCESS");
        resp.put("message", "Graph reset to baseline topology.");
        return ResponseEntity.ok(resp);
    }
}
