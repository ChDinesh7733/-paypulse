package com.paypulse.frontier.trust.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.trust.consensus.BftConsensusEngine;
import com.paypulse.frontier.trust.consensus.ByzantineFaultInjector;
import com.paypulse.frontier.trust.entity.ByzantineIncidentEntity;
import com.paypulse.frontier.trust.entity.NodeTrustEntity;
import com.paypulse.frontier.trust.entity.ResidualTrustBlockEntity;
import com.paypulse.frontier.trust.model.*;
import com.paypulse.frontier.trust.repository.ByzantineIncidentRepository;
import com.paypulse.frontier.trust.repository.NodeTrustRepository;
import com.paypulse.frontier.trust.repository.ResidualTrustBlockRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResidualTrustService {

    private final BftConsensusEngine consensusEngine;
    private final ByzantineFaultInjector faultInjector;
    private final ResidualTrustBlockRepository blockRepository;
    private final NodeTrustRepository nodeTrustRepository;
    private final ByzantineIncidentRepository incidentRepository;
    private final ObjectMapper objectMapper;

    @Value("${frontier.trust.equivocation-penalty:0.50}")
    private double equivocationPenalty;

    @Value("${frontier.trust.silence-penalty:0.25}")
    private double silencePenalty;

    @Value("${frontier.trust.quarantine-threshold:0.40}")
    private double quarantineThreshold;

    @Transactional
    public ConsensusRoundResult proposeAndCommit(TransactionProposal proposal) {
        ConsensusRoundResult result = consensusEngine.executeConsensusRound(proposal);

        if (!result.isSuccess()) {
            log.error("Consensus round failed: {}", result.getByzantineFaultSummary());
            return result;
        }

        BftBlock block = result.getCommittedBlock();

        // Persist Block Entity
        try {
            String clockJson = objectMapper.writeValueAsString(block.getVectorClock().getClockMap());
            String sigsJson = objectMapper.writeValueAsString(block.getCommitSignatures());

            ResidualTrustBlockEntity blockEntity = ResidualTrustBlockEntity.builder()
                    .height(block.getHeight())
                    .blockHash(block.getBlockHash())
                    .prevHash(block.getPrevHash())
                    .proposalId(proposal.getProposalId())
                    .senderAccountId(proposal.getSenderAccountId())
                    .receiverAccountId(proposal.getReceiverAccountId())
                    .currency(proposal.getCurrency())
                    .amount(proposal.getAmount())
                    .vectorClockJson(clockJson)
                    .commitSignaturesJson(sigsJson)
                    .roundNumber(block.getRound())
                    .committedAt(block.getCommittedAt())
                    .build();

            blockRepository.save(blockEntity);
        } catch (Exception e) {
            log.error("Failed to serialize and persist BftBlock {}: {}", block.getHeight(), e.getMessage());
        }

        // Update participating nodes trust & commit count
        if (result.getParticipatingNodes() != null) {
            for (NodeId n : result.getParticipatingNodes()) {
                nodeTrustRepository.findById(n.name()).ifPresent(entity -> {
                    entity.setSuccessfulCommits(entity.getSuccessfulCommits() + 1);
                    // Slight recovery increment up to 1.00
                    if (entity.getTrustScore() < 1.00 && !"SLASHED_QUARANTINE".equals(entity.getStatus())) {
                        double healed = Math.min(1.00, entity.getTrustScore() + 0.02);
                        entity.setTrustScore(round(healed));
                        if (healed >= 0.70) {
                            entity.setStatus("ACTIVE");
                        }
                    }
                    entity.setUpdatedAt(Instant.now());
                    nodeTrustRepository.save(entity);
                });
            }
        }

        // Penalize Byzantine offender if detected
        if (result.isByzantineFaultEncountered() && result.getPenalizedNodeId() != null) {
            NodeId offender = result.getPenalizedNodeId();
            applyByzantinePenalty(offender, result.getByzantineFaultSummary(), block.getHeight(), result);
        }

        return result;
    }

    private void applyByzantinePenalty(NodeId offender, String summary, long height, ConsensusRoundResult result) {
        nodeTrustRepository.findById(offender.name()).ifPresent(entity -> {
            entity.setByzantineFaultCount(entity.getByzantineFaultCount() + 1);

            double penalty = summary.contains("equivocated") ? equivocationPenalty : silencePenalty;
            double newScore = Math.max(0.00, entity.getTrustScore() - penalty);
            entity.setTrustScore(round(newScore));
            entity.setLastPenalizedAt(Instant.now());
            entity.setUpdatedAt(Instant.now());

            if (newScore < quarantineThreshold) {
                entity.setStatus("SLASHED_QUARANTINE");
                log.warn("Node [{}] SLASHED and quarantined! Trust score dropped to {}", offender, newScore);
            } else {
                entity.setStatus("DEGRADED");
                log.warn("Node [{}] penalized. New trust score: {}", offender, newScore);
            }

            nodeTrustRepository.save(entity);

            result.setNewTrustScore(newScore);

            // Record Incident
            ByzantineIncidentEntity incident = ByzantineIncidentEntity.builder()
                    .id(UUID.randomUUID().toString())
                    .nodeId(offender.name())
                    .faultType(summary.contains("equivocated") ? "EQUIVOCATION" : "SILENCE_DROP")
                    .blockHeight(height)
                    .evidenceSummary(summary)
                    .penaltyApplied(penalty)
                    .newTrustScore(newScore)
                    .occurredAt(Instant.now())
                    .build();
            incidentRepository.save(incident);
        });
    }

    public void injectFault(NodeId target, ByzantineFaultInjector.FaultType faultType, int rounds) {
        log.info("Injecting Byzantine fault: target={}, type={}, rounds={}", target, faultType, rounds);
        faultInjector.injectFault(target, faultType, rounds);
    }

    public void healNode(NodeId node) {
        log.info("Healing node [{}] to full active trust status.", node);
        nodeTrustRepository.findById(node.name()).ifPresent(entity -> {
            entity.setTrustScore(1.00);
            entity.setStatus("ACTIVE");
            entity.setUpdatedAt(Instant.now());
            nodeTrustRepository.save(entity);
        });
        faultInjector.clearFault();
    }

    public List<Map<String, Object>> getNodeStatuses() {
        List<Map<String, Object>> list = new ArrayList<>();
        Map<NodeId, VectorClock> clocks = consensusEngine.getVectorClocks();

        for (NodeId node : NodeId.values()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("nodeId", node.name());
            map.put("role", node.getRoleDescription());

            nodeTrustRepository.findById(node.name()).ifPresentOrElse(entity -> {
                map.put("trustScore", entity.getTrustScore());
                map.put("status", entity.getStatus());
                map.put("successfulCommits", entity.getSuccessfulCommits());
                map.put("byzantineFaultCount", entity.getByzantineFaultCount());
                map.put("lastPenalizedAt", entity.getLastPenalizedAt());
            }, () -> {
                map.put("trustScore", 1.00);
                map.put("status", "ACTIVE");
                map.put("successfulCommits", 0);
                map.put("byzantineFaultCount", 0);
            });

            VectorClock clock = clocks.get(node);
            map.put("vectorClock", clock != null ? clock.getClockMap() : Collections.emptyMap());
            list.add(map);
        }
        return list;
    }

    public Page<ResidualTrustBlockEntity> getBlocks(Pageable pageable) {
        return blockRepository.findAll(pageable);
    }

    public Optional<ResidualTrustBlockEntity> getBlockByHash(String blockHash) {
        return blockRepository.findByBlockHash(blockHash);
    }

    public List<ByzantineIncidentEntity> getRecentIncidents() {
        return incidentRepository.findTop20ByOrderByOccurredAtDesc();
    }

    @PostConstruct
    public void seedInitialConsortium() {
        log.info("Initializing 4 Consortium Nodes in Residual Trust Ledger...");
        for (NodeId node : NodeId.values()) {
            if (!nodeTrustRepository.existsById(node.name())) {
                nodeTrustEntityInit(node);
            }
        }

        // Seed Genesis Transaction if chain is empty
        if (blockRepository.count() == 0) {
            log.info("Seeding Genesis Settlement Block on BFT Consortium...");
            proposeAndCommit(TransactionProposal.builder()
                    .proposalId("tx_frontier_trust_genesis_000")
                    .senderAccountId("acc_treasury_anchor")
                    .receiverAccountId("acc_consortium_reserve")
                    .currency("INR")
                    .amount(new BigDecimal("10000000.00"))
                    .memo("Genesis Capital Injection - PayPulse Frontier BFT Consortium")
                    .build());
        }
    }

    private void nodeTrustEntityInit(NodeId node) {
        nodeTrustRepository.save(NodeTrustEntity.builder()
                .nodeId(node.name())
                .trustScore(1.00)
                .successfulCommits(0)
                .byzantineFaultCount(0)
                .status("ACTIVE")
                .updatedAt(Instant.now())
                .build());
    }

    private double round(double val) {
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
