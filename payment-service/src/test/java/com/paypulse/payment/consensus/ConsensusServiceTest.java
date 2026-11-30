package com.paypulse.payment.consensus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConsensusServiceTest {

    private ConsensusService service;

    @BeforeEach
    void setUp() {
        service = new ConsensusService();
    }

    @Test
    @DisplayName("Initial multi-region cluster achieves 3/3 quorum under Term 42 with us-east-1 as leader")
    void testInitialClusterStateIsConverged() {
        RaftClusterState state = service.getClusterState();

        assertThat(state).isNotNull();
        assertThat(state.getCurrentTerm()).isEqualTo(42);
        assertThat(state.getLeaderRegionId()).isEqualTo("us-east-1");
        assertThat(state.isQuorumAchieved()).isTrue();
        assertThat(state.getActiveQuorumVotes()).isEqualTo(3);
        assertThat(state.getConsensusStatus()).isEqualTo("CONVERGED_HEALTHY");
        assertThat(state.getRegions()).hasSize(3);
    }

    @Test
    @DisplayName("Network partition isolates us-east-1, fences minority, and promotes eu-central-1 via majority quorum")
    void testNetworkPartitionEnforcesMinorityFencing() {
        RaftClusterState partitioned = service.partitionCluster();

        assertThat(partitioned.isNetworkPartitionActive()).isTrue();
        assertThat(partitioned.getCurrentTerm()).isEqualTo(43);
        assertThat(partitioned.getLeaderRegionId()).isEqualTo("eu-central-1");
        assertThat(partitioned.getConsensusStatus()).isEqualTo("PARTITIONED_FENCED");

        // Verify us-east-1 is fenced
        RegionNode usNode = partitioned.getRegions().stream()
                .filter(r -> r.getRegionId().equals("us-east-1")).findFirst().orElseThrow();
        assertThat(usNode.getState()).isEqualTo("FENCED_ISOLATED");
        assertThat(usNode.getRole()).isEqualTo("FOLLOWER");

        // Verify eu-central-1 is active leader with majority quorum
        RegionNode euNode = partitioned.getRegions().stream()
                .filter(r -> r.getRegionId().equals("eu-central-1")).findFirst().orElseThrow();
        assertThat(euNode.getState()).isEqualTo("ACTIVE");
        assertThat(euNode.getRole()).isEqualTo("LEADER");
    }

    @Test
    @DisplayName("Healing network partition re-converges cluster and synchronizes isolated nodes")
    void testHealPartitionReconvergesCluster() {
        // Step 1: Partition
        service.partitionCluster();

        // Step 2: Heal
        RaftClusterState healed = service.healPartition();

        assertThat(healed.isNetworkPartitionActive()).isFalse();
        assertThat(healed.getConsensusStatus()).isEqualTo("CONVERGED_HEALTHY");

        RegionNode usNode = healed.getRegions().stream()
                .filter(r -> r.getRegionId().equals("us-east-1")).findFirst().orElseThrow();
        assertThat(usNode.getState()).isEqualTo("ACTIVE");
        assertThat(usNode.getPartitionGroup()).isEqualTo(1);
    }
}
