package com.paypulse.frontier.stark;

import com.paypulse.frontier.stark.crypto.PostQuantumSigner;
import com.paypulse.frontier.stark.engine.RecursiveBlockProofAggregator;
import com.paypulse.frontier.stark.engine.Tier1ProofAggregator;
import com.paypulse.frontier.stark.model.BlockStarkProof;
import com.paypulse.frontier.stark.model.StarkTransaction;
import com.paypulse.frontier.stark.model.StarkTransactionBatch;
import com.paypulse.frontier.stark.model.Tier1StarkProof;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Recursive Block STARK Proof Aggregator with ML-DSA-65 Tests")
class RecursiveBlockProofAggregatorTest {

    private RecursiveBlockProofAggregator blockAggregator;
    private final Tier1ProofAggregator tier1Aggregator = new Tier1ProofAggregator();

    @BeforeEach
    void setUp() {
        PostQuantumSigner signer = new PostQuantumSigner();
        blockAggregator = new RecursiveBlockProofAggregator(signer);
        blockAggregator.init();
    }

    @Test
    @DisplayName("Should fold multiple Tier-1 proofs into a single ML-DSA-65 signed Block Proof and verify")
    void shouldFoldProofsAndSignPqc() {
        // Create 2 batches of 64 txs each = 128 txs total
        List<StarkTransaction> txs1 = new ArrayList<>();
        List<StarkTransaction> txs2 = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            txs1.add(StarkTransaction.builder().txId("T1-" + i).amount(new BigDecimal("100.00")).build());
            txs2.add(StarkTransaction.builder().txId("T2-" + i).amount(new BigDecimal("200.00")).build());
        }

        Tier1StarkProof proof1 = tier1Aggregator.aggregateBatch(new StarkTransactionBatch("B1", txs1, null, System.currentTimeMillis()));
        Tier1StarkProof proof2 = tier1Aggregator.aggregateBatch(new StarkTransactionBatch("B2", txs2, null, System.currentTimeMillis()));

        BlockStarkProof blockProof = blockAggregator.aggregateBlockProof(List.of(proof1, proof2));

        assertNotNull(blockProof);
        assertEquals(128, blockProof.getTotalAggregatedTransactions());
        assertEquals(2, blockProof.getAggregatedTier1ProofIds().size());
        assertEquals("ML-DSA-65", blockProof.getPqcAlgorithm());
        assertNotNull(blockProof.getPqcSignatureHex());
        assertNotNull(blockProof.getPqcPublicKeyHex());

        // Verify cryptographic validity
        boolean verified = blockAggregator.verifyBlockProof(blockProof);
        assertTrue(verified, "Block proof must verify against post-quantum signature");
    }
}
