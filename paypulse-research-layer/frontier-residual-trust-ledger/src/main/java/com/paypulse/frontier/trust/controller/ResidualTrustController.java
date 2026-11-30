package com.paypulse.frontier.trust.controller;

import com.paypulse.frontier.trust.consensus.ByzantineFaultInjector;
import com.paypulse.frontier.trust.entity.ByzantineIncidentEntity;
import com.paypulse.frontier.trust.entity.ResidualTrustBlockEntity;
import com.paypulse.frontier.trust.model.*;
import com.paypulse.frontier.trust.service.ResidualTrustService;
import com.paypulse.frontier.trust.service.TrustBenchmarkService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/trust")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ResidualTrustController {

    private final ResidualTrustService trustService;
    private final TrustBenchmarkService benchmarkService;

    /**
     * Submit a financial settlement proposal for BFT consensus ordering and ledger commit.
     */
    @PostMapping("/propose")
    public ResponseEntity<ConsensusRoundResult> propose(@Valid @RequestBody TransactionProposal proposal) {
        log.info("REST proposal received: [{}]", proposal.getProposalId());
        ConsensusRoundResult result = trustService.proposeAndCommit(proposal);
        return ResponseEntity.ok(result);
    }

    /**
     * Injects a Byzantine fault into a specific node to demonstrate quorum resilience.
     */
    @PostMapping("/fault/inject")
    public ResponseEntity<Map<String, Object>> injectFault(
            @RequestParam("targetNode") NodeId targetNode,
            @RequestParam("faultType") ByzantineFaultInjector.FaultType faultType,
            @RequestParam(name = "rounds", defaultValue = "3") int rounds) {
        trustService.injectFault(targetNode, faultType, rounds);
        return ResponseEntity.ok(Map.of(
                "status", "FAULT_INJECTED",
                "targetNode", targetNode.name(),
                "faultType", faultType.name(),
                "durationRounds", rounds
        ));
    }

    /**
     * Heals a slashed or degraded node back to full health and active trust status.
     */
    @PostMapping("/fault/heal")
    public ResponseEntity<Map<String, Object>> healNode(@RequestParam("targetNode") NodeId targetNode) {
        trustService.healNode(targetNode);
        return ResponseEntity.ok(Map.of(
                "status", "NODE_HEALED",
                "targetNode", targetNode.name(),
                "trustScore", 1.00
        ));
    }

    /**
     * Retrieve status, dynamic trust scores, and vector clocks for all consortium nodes.
     */
    @GetMapping("/nodes")
    public ResponseEntity<List<Map<String, Object>>> getNodes() {
        return ResponseEntity.ok(trustService.getNodeStatuses());
    }

    /**
     * Retrieve paginated committed blocks from the Residual Trust Ledger.
     */
    @GetMapping("/blocks")
    public ResponseEntity<Page<ResidualTrustBlockEntity>> getBlocks(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Page<ResidualTrustBlockEntity> blocks = trustService.getBlocks(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "height"))
        );
        return ResponseEntity.ok(blocks);
    }

    /**
     * Retrieve a specific committed block by its SHA-256 block hash.
     */
    @GetMapping("/blocks/{blockHash}")
    public ResponseEntity<ResidualTrustBlockEntity> getBlockByHash(@PathVariable("blockHash") String blockHash) {
        return trustService.getBlockByHash(blockHash)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retrieve recent Byzantine incidents and slashing records.
     */
    @GetMapping("/incidents")
    public ResponseEntity<List<ByzantineIncidentEntity>> getIncidents() {
        return ResponseEntity.ok(trustService.getRecentIncidents());
    }

    /**
     * Run an honest empirical benchmark measuring BFT consensus latency (p50, p90, p95).
     */
    @PostMapping("/benchmark")
    public ResponseEntity<TrustBenchmarkResult> runBenchmark(
            @RequestParam(name = "rounds", defaultValue = "50") int rounds) {
        log.info("REST benchmark requested with rounds={}", rounds);
        TrustBenchmarkResult result = benchmarkService.runBenchmark(rounds);
        return ResponseEntity.ok(result);
    }
}
