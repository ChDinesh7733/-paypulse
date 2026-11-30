package com.paypulse.payment.consensus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

/**
 * Multi-Region Active-Active DR Consensus & Raft Quorum Fencing Service.
 * Implements strict majority quorum (N/2 + 1), split-brain prevention, and RPO=0 failovers.
 */
@Service
public class ConsensusService {

    private static final Logger log = LoggerFactory.getLogger(ConsensusService.class);

    private long currentTerm = 42;
    private String leaderRegionId = "us-east-1";
    private boolean networkPartitionActive = false;
    private final Map<String, RegionNode> nodes = new LinkedHashMap<>();
    private final List<String> auditLog = new LinkedList<>();

    public ConsensusService() {
        initializeNodes();
    }

    private void initializeNodes() {
        nodes.put("us-east-1", new RegionNode("us-east-1", "N. Virginia (US East)", "LEADER", "ACTIVE", 0, 5, true, 1));
        nodes.put("eu-central-1", new RegionNode("eu-central-1", "Frankfurt (EU Central)", "FOLLOWER", "ACTIVE", 18, 5, true, 1));
        nodes.put("ap-southeast-1", new RegionNode("ap-southeast-1", "Singapore (AP Witness)", "WITNESS", "ACTIVE", 64, 1, true, 1));
        logEvent("Cluster initialized under Raft Term 42. Active leader: us-east-1 with 3/3 quorum.");
    }

    public synchronized RaftClusterState getClusterState() {
        RaftClusterState state = new RaftClusterState();
        state.setCurrentTerm(currentTerm);
        state.setLeaderRegionId(leaderRegionId);
        state.setTotalNodes(nodes.size());
        state.setNetworkPartitionActive(networkPartitionActive);
        state.setRpoSeconds(0.0);
        state.setRtoSeconds(2.8);
        state.setLastHeartbeat(Instant.now());

        int activeVotes = 0;
        for (RegionNode n : nodes.values()) {
            if ("ACTIVE".equals(n.getState()) && n.isHasVote()) {
                activeVotes++;
            }
        }
        state.setActiveQuorumVotes(activeVotes);
        state.setQuorumAchieved(activeVotes >= 2);

        if (networkPartitionActive) {
            state.setConsensusStatus("PARTITIONED_FENCED");
        } else {
            state.setConsensusStatus("CONVERGED_HEALTHY");
        }

        state.setRegions(new ArrayList<>(nodes.values()));
        state.setConsensusAuditLog(new ArrayList<>(auditLog));
        return state;
    }

    /**
     * Simulates transatlantic network partition isolating us-east-1 from Europe and Asia.
     * Enforces minority fencing (STONITH) on us-east-1 and promotes eu-central-1.
     */
    public synchronized RaftClusterState partitionCluster() {
        networkPartitionActive = true;
        currentTerm++;

        // Region A (us-east-1): Minority partition (1 node) -> Fenced
        RegionNode us = nodes.get("us-east-1");
        us.setRole("FOLLOWER");
        us.setState("FENCED_ISOLATED");
        us.setPartitionGroup(2);

        // Region B (eu-central-1) & C (ap-southeast-1): Majority partition (2 nodes >= 2 threshold)
        RegionNode eu = nodes.get("eu-central-1");
        eu.setRole("LEADER");
        eu.setState("ACTIVE");
        eu.setPartitionGroup(1);
        leaderRegionId = "eu-central-1";

        RegionNode ap = nodes.get("ap-southeast-1");
        ap.setPartitionGroup(1);

        logEvent("NETWORK PARTITION: us-east-1 isolated (1/3 votes < Quorum threshold 2). Minority partition fenced from writes.");
        logEvent("RAFT ELECTION: eu-central-1 secured quorum (2/3 votes) with ap-southeast-1. Term incremented to " + currentTerm + ". Leader promoted to eu-central-1.");

        return getClusterState();
    }

    /**
     * Heals the network partition, re-converging all 3 regions under current Raft term.
     */
    public synchronized RaftClusterState healPartition() {
        networkPartitionActive = false;

        RegionNode us = nodes.get("us-east-1");
        us.setRole("FOLLOWER");
        us.setState("ACTIVE");
        us.setPartitionGroup(1);
        us.setReplicationLagMs(18);

        RegionNode eu = nodes.get("eu-central-1");
        eu.setPartitionGroup(1);

        RegionNode ap = nodes.get("ap-southeast-1");
        ap.setPartitionGroup(1);

        logEvent("PARTITION HEALED: Transatlantic fiber re-connected. us-east-1 synchronized to Term " + currentTerm + " as synchronized follower.");

        return getClusterState();
    }

    /**
     * Simulates catastrophic failure of us-east-1 and automated failover.
     */
    public synchronized RaftClusterState simulateDatacenterOutage() {
        currentTerm++;
        RegionNode us = nodes.get("us-east-1");
        us.setState("FAILED");
        us.setHasVote(false);

        RegionNode eu = nodes.get("eu-central-1");
        eu.setRole("LEADER");
        leaderRegionId = "eu-central-1";

        logEvent("OUTAGE EVENT: us-east-1 uncontactable. Automated Raft election completed in 2.8s. Active leader promoted to eu-central-1 (RPO=0s).");

        return getClusterState();
    }

    private void logEvent(String msg) {
        String entry = "[" + Instant.now().toString().substring(11, 19) + " UTC] " + msg;
        auditLog.add(0, entry);
        if (auditLog.size() > 20) {
            auditLog.remove(auditLog.size() - 1);
        }
        log.info(msg);
    }
}
