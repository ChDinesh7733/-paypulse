package com.paypulse.frontier.trust.consensus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.trust.crypto.TrustCryptoSigner;
import com.paypulse.frontier.trust.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BFT Consensus State Machine Tests")
class BftConsensusEngineTest {

    private BftConsensusEngine engine;
    private ByzantineFaultInjector faultInjector;

    @BeforeEach
    void setUp() {
        TrustCryptoSigner cryptoSigner = new TrustCryptoSigner();
        cryptoSigner.initKeyPairs();
        faultInjector = new ByzantineFaultInjector();
        engine = new BftConsensusEngine(cryptoSigner, faultInjector, new ObjectMapper());
    }

    @Test
    @DisplayName("Should successfully reach consensus in nominal round with 4/4 valid signatures")
    void testNominalConsensusRound() {
        TransactionProposal proposal = TransactionProposal.builder()
                .proposalId("tx_bft_test_001")
                .senderAccountId("acc_alice")
                .receiverAccountId("acc_bob")
                .currency("INR")
                .amount(new BigDecimal("1000.00"))
                .build();

        ConsensusRoundResult result = engine.executeConsensusRound(proposal);

        assertTrue(result.isSuccess(), "Consensus round must succeed");
        assertEquals(1L, result.getBlockHeight());
        assertEquals(4, result.getQuorumSignaturesObtained(), "All 4 nodes should sign");
        assertFalse(result.isByzantineFaultEncountered());
        assertNotNull(result.getCommittedBlock().getBlockHash());
    }

    @Test
    @DisplayName("Should tolerate 1 silent/crashed Byzantine node (f=1) and commit with 3/4 quorum")
    void testConsensusWithSilentByzantineNode() {
        faultInjector.injectFault(NodeId.NODE_3, ByzantineFaultInjector.FaultType.SILENCE_DROP, 1);

        TransactionProposal proposal = TransactionProposal.builder()
                .proposalId("tx_bft_test_silent_002")
                .senderAccountId("acc_alice")
                .receiverAccountId("acc_bob")
                .currency("INR")
                .amount(new BigDecimal("500.00"))
                .build();

        ConsensusRoundResult result = engine.executeConsensusRound(proposal);

        assertTrue(result.isSuccess(), "Consensus must succeed despite 1 silent node (2f+1=3 reached)");
        assertEquals(3, result.getQuorumSignaturesObtained(), "3 honest nodes reached quorum");
        assertTrue(result.isByzantineFaultEncountered());
        assertEquals(NodeId.NODE_3, result.getPenalizedNodeId());
    }

    @Test
    @DisplayName("Should isolate and identify an equivocating Byzantine node")
    void testConsensusWithEquivocatingNode() {
        faultInjector.injectFault(NodeId.NODE_3, ByzantineFaultInjector.FaultType.EQUIVOCATION, 1);

        TransactionProposal proposal = TransactionProposal.builder()
                .proposalId("tx_bft_test_equivocate_003")
                .senderAccountId("acc_charlie")
                .receiverAccountId("acc_merchant")
                .currency("INR")
                .amount(new BigDecimal("250.00"))
                .build();

        ConsensusRoundResult result = engine.executeConsensusRound(proposal);

        assertTrue(result.isSuccess(), "Consensus must succeed by ignoring the equivocating vote");
        assertEquals(3, result.getQuorumSignaturesObtained());
        assertTrue(result.isByzantineFaultEncountered());
        assertEquals(NodeId.NODE_3, result.getPenalizedNodeId());
        assertTrue(result.getByzantineFaultSummary().contains("equivocated"));
    }
}
