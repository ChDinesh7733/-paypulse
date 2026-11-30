package com.paypulse.frontier.graph.controller;

import com.paypulse.frontier.graph.entity.FraudRingEntity;
import com.paypulse.frontier.graph.entity.GraphScanAuditEntity;
import com.paypulse.frontier.graph.entity.QuarantinedAccountEntity;
import com.paypulse.frontier.graph.model.FraudRingVerdict;
import com.paypulse.frontier.graph.model.GraphBenchmarkResult;
import com.paypulse.frontier.graph.model.StreamingPaymentEvent;
import com.paypulse.frontier.graph.service.GraphBenchmarkService;
import com.paypulse.frontier.graph.service.GraphFraudService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/graph")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class GraphFraudController {

    private final GraphFraudService fraudService;
    private final GraphBenchmarkService benchmarkService;

    /**
     * Ingest a streaming payment event, evaluate against in-memory graph, and return fraud ring verdict in < 5ms.
     */
    @PostMapping("/stream-evaluate")
    public ResponseEntity<FraudRingVerdict> evaluatePayment(@Valid @RequestBody StreamingPaymentEvent event) {
        log.info("REST graph evaluation requested for payment [{}]", event.getTransactionId());
        FraudRingVerdict verdict = fraudService.evaluateStreamPayment(event);
        return ResponseEntity.ok(verdict);
    }

    /**
     * Retrieve all detected fraud rings with topology and recirculation metrics.
     */
    @GetMapping("/rings")
    public ResponseEntity<List<FraudRingEntity>> getRings() {
        return ResponseEntity.ok(fraudService.getAllRings());
    }

    /**
     * Retrieve a specific fraud ring dossier by ring ID.
     */
    @GetMapping("/rings/{ringId}")
    public ResponseEntity<FraudRingEntity> getRingById(@PathVariable("ringId") String ringId) {
        return fraudService.getRingById(ringId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retrieve current active graph topology summary (node count, active edge count, tracked accounts).
     */
    @GetMapping("/topology")
    public ResponseEntity<Map<String, Object>> getTopology() {
        return ResponseEntity.ok(fraudService.getGraphTopology());
    }

    /**
     * Retrieve recent transaction scan audit logs.
     */
    @GetMapping("/audits")
    public ResponseEntity<List<GraphScanAuditEntity>> getAudits() {
        return ResponseEntity.ok(fraudService.getRecentAudits());
    }

    /**
     * Retrieve all currently quarantined accounts.
     */
    @GetMapping("/quarantined")
    public ResponseEntity<List<QuarantinedAccountEntity>> getQuarantinedAccounts() {
        return ResponseEntity.ok(fraudService.getQuarantinedAccounts());
    }

    /**
     * Compliance analyst endpoint to unfreeze an account after manual review.
     */
    @PostMapping("/accounts/{accountId}/unfreeze")
    public ResponseEntity<Map<String, Object>> unfreezeAccount(@PathVariable("accountId") String accountId) {
        fraudService.unfreezeAccount(accountId);
        return ResponseEntity.ok(Map.of(
                "status", "ACCOUNT_CLEARED",
                "accountId", accountId
        ));
    }

    /**
     * Run an honest benchmark measuring in-stream graph cycle mining throughput and latencies.
     */
    @PostMapping("/benchmark")
    public ResponseEntity<GraphBenchmarkResult> runBenchmark(
            @RequestParam(name = "events", defaultValue = "100") int events) {
        log.info("REST graph benchmark requested with events={}", events);
        GraphBenchmarkResult result = benchmarkService.runBenchmark(events);
        return ResponseEntity.ok(result);
    }
}
