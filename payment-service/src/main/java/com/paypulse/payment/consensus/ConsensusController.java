package com.paypulse.payment.consensus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API for Multi-Region Active-Active Consensus & Raft Quorum Fencing.
 */
@RestController
@RequestMapping("/api/v1/cluster/consensus")
@CrossOrigin(origins = "*")
@Tag(name = "Multi-Region DR Consensus & Raft", description = "Active-Active multi-region quorum consensus, split-brain fencing, and zero-data-loss failover")
public class ConsensusController {

    private final ConsensusService consensusService;

    public ConsensusController(ConsensusService consensusService) {
        this.consensusService = consensusService;
    }

    @GetMapping("/state")
    @Operation(summary = "Get live multi-region Raft cluster topology, term, and quorum status")
    public ResponseEntity<RaftClusterState> getState() {
        return ResponseEntity.ok(consensusService.getClusterState());
    }

    @PostMapping("/partition")
    @Operation(summary = "Simulate transatlantic network partition (isolate us-east-1 and fence minority)")
    public ResponseEntity<RaftClusterState> partition() {
        return ResponseEntity.ok(consensusService.partitionCluster());
    }

    @PostMapping("/heal")
    @Operation(summary = "Heal transatlantic network partition and re-converge global cluster")
    public ResponseEntity<RaftClusterState> heal() {
        return ResponseEntity.ok(consensusService.healPartition());
    }

    @PostMapping("/failover")
    @Operation(summary = "Simulate catastrophic datacenter failure in us-east-1 and trigger automated failover")
    public ResponseEntity<RaftClusterState> failover() {
        return ResponseEntity.ok(consensusService.simulateDatacenterOutage());
    }
}
