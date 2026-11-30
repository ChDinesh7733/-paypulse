package com.paypulse.payment.consensus;

/**
 * Representation of a multi-region deployment datacenter node.
 */
public class RegionNode {
    private String regionId; // us-east-1, eu-central-1, ap-southeast-1
    private String regionName; // N. Virginia (US), Frankfurt (EU), Singapore (AP)
    private String role; // LEADER, FOLLOWER, WITNESS
    private String state; // ACTIVE, STANDBY, FENCED_ISOLATED, FAILED
    private int replicationLagMs;
    private int podCount;
    private boolean hasVote;
    private int partitionGroup; // 1 = Majority, 2 = Minority

    public RegionNode() {
    }

    public RegionNode(String regionId, String regionName, String role, String state, int replicationLagMs, int podCount, boolean hasVote, int partitionGroup) {
        this.regionId = regionId;
        this.regionName = regionName;
        this.role = role;
        this.state = state;
        this.replicationLagMs = replicationLagMs;
        this.podCount = podCount;
        this.hasVote = hasVote;
        this.partitionGroup = partitionGroup;
    }

    public String getRegionId() { return regionId; }
    public void setRegionId(String regionId) { this.regionId = regionId; }

    public String getRegionName() { return regionName; }
    public void setRegionName(String regionName) { this.regionName = regionName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public int getReplicationLagMs() { return replicationLagMs; }
    public void setReplicationLagMs(int replicationLagMs) { this.replicationLagMs = replicationLagMs; }

    public int getPodCount() { return podCount; }
    public void setPodCount(int podCount) { this.podCount = podCount; }

    public boolean isHasVote() { return hasVote; }
    public void setHasVote(boolean hasVote) { this.hasVote = hasVote; }

    public int getPartitionGroup() { return partitionGroup; }
    public void setPartitionGroup(int partitionGroup) { this.partitionGroup = partitionGroup; }
}
