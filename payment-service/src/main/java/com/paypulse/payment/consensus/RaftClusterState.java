package com.paypulse.payment.consensus;

import java.time.Instant;
import java.util.List;

/**
 * Snapshot of the global multi-region Raft consensus and replication state.
 */
public class RaftClusterState {
    private long currentTerm;
    private String leaderRegionId;
    private boolean quorumAchieved;
    private int totalNodes;
    private int activeQuorumVotes;
    private boolean networkPartitionActive;
    private double rpoSeconds;
    private double rtoSeconds;
    private String consensusStatus; // CONVERGED_HEALTHY, PARTITIONED_FENCED, FAILOVER_IN_PROGRESS
    private Instant lastHeartbeat;
    private List<RegionNode> regions;
    private List<String> consensusAuditLog;

    public RaftClusterState() {
    }

    public long getCurrentTerm() { return currentTerm; }
    public void setCurrentTerm(long currentTerm) { this.currentTerm = currentTerm; }

    public String getLeaderRegionId() { return leaderRegionId; }
    public void setLeaderRegionId(String leaderRegionId) { this.leaderRegionId = leaderRegionId; }

    public boolean isQuorumAchieved() { return quorumAchieved; }
    public void setQuorumAchieved(boolean quorumAchieved) { this.quorumAchieved = quorumAchieved; }

    public int getTotalNodes() { return totalNodes; }
    public void setTotalNodes(int totalNodes) { this.totalNodes = totalNodes; }

    public int getActiveQuorumVotes() { return activeQuorumVotes; }
    public void setActiveQuorumVotes(int activeQuorumVotes) { this.activeQuorumVotes = activeQuorumVotes; }

    public boolean isNetworkPartitionActive() { return networkPartitionActive; }
    public void setNetworkPartitionActive(boolean networkPartitionActive) { this.networkPartitionActive = networkPartitionActive; }

    public double getRpoSeconds() { return rpoSeconds; }
    public void setRpoSeconds(double rpoSeconds) { this.rpoSeconds = rpoSeconds; }

    public double getRtoSeconds() { return rtoSeconds; }
    public void setRtoSeconds(double rtoSeconds) { this.rtoSeconds = rtoSeconds; }

    public String getConsensusStatus() { return consensusStatus; }
    public void setConsensusStatus(String consensusStatus) { this.consensusStatus = consensusStatus; }

    public Instant getLastHeartbeat() { return lastHeartbeat; }
    public void setLastHeartbeat(Instant lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }

    public List<RegionNode> getRegions() { return regions; }
    public void setRegions(List<RegionNode> regions) { this.regions = regions; }

    public List<String> getConsensusAuditLog() { return consensusAuditLog; }
    public void setConsensusAuditLog(List<String> consensusAuditLog) { this.consensusAuditLog = consensusAuditLog; }
}
