package com.paypulse.frontier.trust.consensus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.trust.crypto.TrustCryptoSigner;
import com.paypulse.frontier.trust.model.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 4-Node Practical Byzantine Fault Tolerance (PBFT) consensus state machine.
 * Enforces 2f + 1 = 3 quorum threshold across PRE-PREPARE, PREPARE, and COMMIT phases.
 * Integrates causal Vector Clocks across participating nodes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BftConsensusEngine {

    private final TrustCryptoSigner cryptoSigner;
    private final ByzantineFaultInjector faultInjector;
    private final ObjectMapper objectMapper;

    private final AtomicLong currentBlockHeight = new AtomicLong(0);
    private final AtomicLong currentRound = new AtomicLong(0);

    @Getter
    private volatile String latestBlockHash = "0000000000000000000000000000000000000000000000000000000000000000";

    // Local Vector Clocks maintained per node
    private final Map<NodeId, VectorClock> nodeVectorClocks = new EnumMap<>(NodeId.class);

    // Initialized at boot
    {
        for (NodeId node : NodeId.values()) {
            nodeVectorClocks.put(node, new VectorClock());
        }
    }

    public synchronized ConsensusRoundResult executeConsensusRound(TransactionProposal proposal) {
        long startTime = System.nanoTime();
        long height = currentBlockHeight.incrementAndGet();
        long round = currentRound.incrementAndGet();

        log.info("Initiating BFT Consensus Round {} for Height {} [Proposal: {}]",
                round, height, proposal.getProposalId());

        String proposalDigest;
        try {
            proposalDigest = cryptoSigner.sha256(objectMapper.writeValueAsString(proposal));
        } catch (Exception e) {
            proposalDigest = cryptoSigner.sha256(proposal.getProposalId() + proposal.getAmount());
        }

        NodeId byzantineOffender = null;
        String byzantineSummary = null;

        // ---------------------------------------------------------------------
        // Phase 1: PRE-PREPARE (Leader Node 0)
        // ---------------------------------------------------------------------
        NodeId leader = NodeId.NODE_0;
        VectorClock leaderClock = nodeVectorClocks.get(leader);
        leaderClock.increment(leader);

        String prePrepareData = String.format("PRE_PREPARE|%d|%d|%s", height, round, proposalDigest);
        String leaderSignature = cryptoSigner.sign(leader, prePrepareData);

        ConsensusMessage prePrepareMsg = ConsensusMessage.builder()
                .messageId("msg_preprepare_" + height + "_" + round)
                .senderNodeId(leader)
                .phase(ConsensusPhase.PRE_PREPARE)
                .blockHeight(height)
                .round(round)
                .proposalDigest(proposalDigest)
                .vectorClock(leaderClock.deepCopy())
                .signature(leaderSignature)
                .timestamp(Instant.now())
                .build();

        // ---------------------------------------------------------------------
        // Phase 2: PREPARE (Followers Validate & Broadcast Prepare Messages)
        // ---------------------------------------------------------------------
        Map<NodeId, ConsensusMessage> prepareMessages = new ConcurrentHashMap<>();
        // Leader automatically agrees to its own pre-prepare
        prepareMessages.put(leader, prePrepareMsg);

        for (NodeId follower : NodeId.values()) {
            if (follower == leader) continue;

            // Check if Byzantine fault is active on this follower
            if (faultInjector.isFaultActiveFor(follower)) {
                ByzantineFaultInjector.FaultType fType = faultInjector.getActiveFault().getFaultType();
                if (fType == ByzantineFaultInjector.FaultType.SILENCE_DROP) {
                    byzantineOffender = follower;
                    byzantineSummary = "Node [" + follower + "] remained silent (simulated crash / dropped messages).";
                    log.warn("Byzantine Fault Active: {} - Dropping message.", byzantineSummary);
                    continue; // Skip message generation
                } else if (fType == ByzantineFaultInjector.FaultType.EQUIVOCATION) {
                    byzantineOffender = follower;
                    byzantineSummary = "Node [" + follower + "] equivocated by broadcasting conflicting proposal digest.";
                    log.warn("Byzantine Fault Active: {}", byzantineSummary);
                    // Generate an equivocating message with a corrupted digest
                    String conflictingDigest = cryptoSigner.sha256("EQUIVOCATING_MALICIOUS_PAYLOAD_" + System.nanoTime());
                    String badSig = cryptoSigner.sign(follower, "PREPARE|" + height + "|" + conflictingDigest);
                    prepareMessages.put(follower, ConsensusMessage.builder()
                            .messageId("msg_equivocation_" + follower)
                            .senderNodeId(follower)
                            .phase(ConsensusPhase.PREPARE)
                            .blockHeight(height)
                            .round(round)
                            .proposalDigest(conflictingDigest)
                            .vectorClock(nodeVectorClocks.get(follower).deepCopy())
                            .signature(badSig)
                            .build());
                    continue;
                } else if (fType == ByzantineFaultInjector.FaultType.CORRUPTED_SIGNATURE) {
                    byzantineOffender = follower;
                    byzantineSummary = "Node [" + follower + "] sent an invalid, unverified signature.";
                    log.warn("Byzantine Fault Active: {}", byzantineSummary);
                    prepareMessages.put(follower, ConsensusMessage.builder()
                            .messageId("msg_corrupt_sig_" + follower)
                            .senderNodeId(follower)
                            .phase(ConsensusPhase.PREPARE)
                            .blockHeight(height)
                            .round(round)
                            .proposalDigest(proposalDigest)
                            .signature("INVALID_BASE64_CORRUPTED_SIGNATURE==")
                            .build());
                    continue;
                }
            }

            // Honest Follower Step
            VectorClock followerClock = nodeVectorClocks.get(follower);
            followerClock.merge(prePrepareMsg.getVectorClock());
            followerClock.increment(follower);

            String prepareData = String.format("PREPARE|%d|%d|%s", height, round, proposalDigest);
            String followerSig = cryptoSigner.sign(follower, prepareData);

            prepareMessages.put(follower, ConsensusMessage.builder()
                    .messageId("msg_prepare_" + follower + "_" + height)
                    .senderNodeId(follower)
                    .phase(ConsensusPhase.PREPARE)
                    .blockHeight(height)
                    .round(round)
                    .proposalDigest(proposalDigest)
                    .vectorClock(followerClock.deepCopy())
                    .signature(followerSig)
                    .timestamp(Instant.now())
                    .build());
        }

        // Validate PREPARE messages against Quorum threshold (2f + 1 = 3)
        List<NodeId> validPrepareNodes = new ArrayList<>();
        for (Map.Entry<NodeId, ConsensusMessage> entry : prepareMessages.entrySet()) {
            ConsensusMessage msg = entry.getValue();
            if (msg.getProposalDigest().equals(proposalDigest)) {
                String verifyData = (entry.getKey() == leader)
                        ? String.format("PRE_PREPARE|%d|%d|%s", height, round, proposalDigest)
                        : String.format("PREPARE|%d|%d|%s", height, round, proposalDigest);

                if (cryptoSigner.verify(entry.getKey(), verifyData, msg.getSignature())) {
                    validPrepareNodes.add(entry.getKey());
                } else {
                    log.warn("Rejecting invalid PREPARE signature from node {}", entry.getKey());
                }
            } else {
                log.warn("Rejecting conflicting proposal digest from node {}: {} != {}",
                        entry.getKey(), msg.getProposalDigest(), proposalDigest);
            }
        }

        if (validPrepareNodes.size() < 3) {
            log.error("BFT PREPARE phase failed: Only {} valid votes obtained, 3 required.", validPrepareNodes.size());
            return ConsensusRoundResult.builder()
                    .success(false)
                    .blockHeight(height)
                    .byzantineFaultEncountered(true)
                    .byzantineFaultSummary("Quorum failure in PREPARE phase: insufficient valid votes.")
                    .build();
        }

        // ---------------------------------------------------------------------
        // Phase 3: COMMIT (Nodes Broadcast Commit Signatures)
        // ---------------------------------------------------------------------
        Map<NodeId, String> commitSignatures = new ConcurrentHashMap<>();
        for (NodeId node : validPrepareNodes) {
            String commitData = String.format("COMMIT|%d|%d|%s", height, round, proposalDigest);
            String sig = cryptoSigner.sign(node, commitData);
            commitSignatures.put(node, sig);
        }

        if (commitSignatures.size() < 3) {
            log.error("BFT COMMIT phase failed: Insufficient commit signatures.");
            return ConsensusRoundResult.builder()
                    .success(false)
                    .blockHeight(height)
                    .byzantineFaultEncountered(true)
                    .byzantineFaultSummary("Quorum failure in COMMIT phase.")
                    .build();
        }

        // ---------------------------------------------------------------------
        // Finalize: Build and Commit Block
        // ---------------------------------------------------------------------
        VectorClock canonicalClock = new VectorClock();
        for (NodeId n : validPrepareNodes) {
            canonicalClock.merge(nodeVectorClocks.get(n));
        }

        String blockPayload = height + "|" + latestBlockHash + "|" + proposalDigest + "|" + canonicalClock;
        String blockHash = cryptoSigner.sha256(blockPayload);
        String prevHash = latestBlockHash;
        this.latestBlockHash = blockHash;

        BftBlock block = BftBlock.builder()
                .height(height)
                .blockHash(blockHash)
                .prevHash(prevHash)
                .proposal(proposal)
                .vectorClock(canonicalClock)
                .commitSignatures(commitSignatures)
                .round(round)
                .committedAt(Instant.now())
                .build();

        if (byzantineOffender != null) {
            faultInjector.decrementRound();
        }

        double elapsedMs = (System.nanoTime() - startTime) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        log.info("Block {} COMMITTED successfully in {} ms (Quorum: {}/4 signatures, Hash: {})",
                height, elapsedMs, commitSignatures.size(), blockHash);

        return ConsensusRoundResult.builder()
                .success(true)
                .blockHeight(height)
                .committedBlock(block)
                .roundLatencyMs(elapsedMs)
                .participatingNodes(validPrepareNodes)
                .quorumSignaturesObtained(commitSignatures.size())
                .byzantineFaultEncountered(byzantineOffender != null)
                .byzantineFaultSummary(byzantineSummary)
                .penalizedNodeId(byzantineOffender)
                .build();
    }

    public Map<NodeId, VectorClock> getVectorClocks() {
        Map<NodeId, VectorClock> copy = new EnumMap<>(NodeId.class);
        for (Map.Entry<NodeId, VectorClock> entry : nodeVectorClocks.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().deepCopy());
        }
        return copy;
    }

    public void resetConsensusState() {
        currentBlockHeight.set(0);
        currentRound.set(0);
        latestBlockHash = "0000000000000000000000000000000000000000000000000000000000000000";
        for (NodeId node : NodeId.values()) {
            nodeVectorClocks.put(node, new VectorClock());
        }
    }
}
