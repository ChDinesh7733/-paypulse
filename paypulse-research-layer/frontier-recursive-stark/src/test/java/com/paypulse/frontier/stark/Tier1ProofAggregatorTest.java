package com.paypulse.frontier.stark;

import com.paypulse.frontier.stark.engine.Tier1ProofAggregator;
import com.paypulse.frontier.stark.model.StarkTransaction;
import com.paypulse.frontier.stark.model.StarkTransactionBatch;
import com.paypulse.frontier.stark.model.Tier1StarkProof;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier-1 128-to-1 STARK Proof Aggregator Engine Tests")
class Tier1ProofAggregatorTest {

    private final Tier1ProofAggregator aggregator = new Tier1ProofAggregator();

    @Test
    @DisplayName("Should aggregate exactly 128 transactions into a single Tier-1 proof with propagated idempotency chain")
    void shouldAggregate128Transactions() {
        List<StarkTransaction> txs = new ArrayList<>();
        for (int i = 0; i < 128; i++) {
            txs.add(StarkTransaction.builder()
                    .txId("TX-" + i)
                    .idempotencyKey("IDEMP-KEY-" + UUID.randomUUID())
                    .senderAccount("0xSender" + i)
                    .recipientAccount("0xRecipient" + i)
                    .amount(new BigDecimal("500.00").add(BigDecimal.valueOf(i)))
                    .nonce(i + 1)
                    .build());
        }

        StarkTransactionBatch batch = StarkTransactionBatch.builder()
                .batchId("BATCH-128-TEST")
                .transactions(txs)
                .build();

        Tier1StarkProof proof = aggregator.aggregateBatch(batch);

        assertNotNull(proof);
        assertEquals(128, proof.getTransactionCount());
        assertNotNull(proof.getMerkleRootDigest());
        assertNotNull(proof.getPolynomialCommitment());
        assertNotNull(proof.getIdempotencyChainHash());
        assertTrue(proof.getExecutionTimeMicros() > 0);
    }

    @Test
    @DisplayName("Should reject batch exceeding 128 transactions or empty batch")
    void shouldRejectInvalidBatchSize() {
        StarkTransactionBatch emptyBatch = StarkTransactionBatch.builder()
                .batchId("BATCH-EMPTY")
                .transactions(new ArrayList<>())
                .build();
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateBatch(emptyBatch));

        List<StarkTransaction> excessTxs = new ArrayList<>();
        for (int i = 0; i < 129; i++) {
            excessTxs.add(StarkTransaction.builder().txId("TX-" + i).build());
        }
        StarkTransactionBatch excessBatch = StarkTransactionBatch.builder()
                .batchId("BATCH-EXCESS")
                .transactions(excessTxs)
                .build();
        assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateBatch(excessBatch));
    }
}
