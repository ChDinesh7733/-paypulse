package com.paypulse.frontier.stark.engine;

import com.paypulse.frontier.stark.model.StarkTransaction;
import com.paypulse.frontier.stark.model.StarkTransactionBatch;
import com.paypulse.frontier.stark.model.Tier1StarkProof;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

@Slf4j
@Service
public class Tier1ProofAggregator {

    private static final BigInteger GOLDILOCKS_PRIME = new BigInteger("18446744069414584321"); // 2^64 - 2^32 + 1

    /**
     * Aggregates up to 128 transactions into a single Tier-1 polynomial proof digest.
     * Enforces idempotency key chain propagation and Merkle root verification.
     */
    public Tier1StarkProof aggregateBatch(StarkTransactionBatch batch) {
        long start = System.nanoTime();

        List<StarkTransaction> txs = batch.getTransactions();
        if (txs == null || txs.isEmpty()) {
            throw new IllegalArgumentException("Cannot aggregate empty transaction batch");
        }
        if (txs.size() > 128) {
            throw new IllegalArgumentException("Batch size exceeds Tier-1 STARK limit of 128 (found " + txs.size() + ")");
        }

        // 1. Build Merkle Root over transactions
        List<String> leafHashes = new ArrayList<>();
        String idempotencyChain = "IDEMPOTENCY_GENESIS";

        BigInteger polynomialAcc = BigInteger.ZERO;
        BigInteger xDomain = BigInteger.valueOf(31);

        for (int i = 0; i < txs.size(); i++) {
            StarkTransaction tx = txs.get(i);
            String txHash = hashTransaction(tx);
            leafHashes.add(txHash);

            // Chain idempotency key
            String idempKey = tx.getIdempotencyKey() != null ? tx.getIdempotencyKey() : tx.getTxId();
            idempotencyChain = computeSha256(idempotencyChain + "::" + idempKey);

            // Evaluate polynomial trace constraint: P(x) = sum(amount_i * x^i) mod Goldilocks
            BigInteger coeff = tx.getAmount() != null ?
                    BigInteger.valueOf(tx.getAmount().longValue() * 100) : BigInteger.ONE;
            BigInteger term = coeff.multiply(xDomain.modPow(BigInteger.valueOf(i + 1), GOLDILOCKS_PRIME)).mod(GOLDILOCKS_PRIME);
            polynomialAcc = polynomialAcc.add(term).mod(GOLDILOCKS_PRIME);
        }

        String merkleRoot = buildMerkleRoot(leafHashes);
        String polynomialCommitment = "POLY_COMMIT_0x" + polynomialAcc.toString(16).toUpperCase();

        long elapsedMicros = (System.nanoTime() - start) / 1000;
        String proofId = "T1-PROOF-" + UUID.randomUUID().toString().substring(0, 8);

        log.info("[TIER-1 STARK] Aggregated {} transactions into proof {} in {} µs. Merkle Root: {}",
                txs.size(), proofId, elapsedMicros, merkleRoot);

        return Tier1StarkProof.builder()
                .proofId(proofId)
                .batchId(batch.getBatchId())
                .transactionCount(txs.size())
                .polynomialCommitment(polynomialCommitment)
                .merkleRootDigest(merkleRoot)
                .idempotencyChainHash(idempotencyChain)
                .executionTimeMicros(elapsedMicros)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    private String buildMerkleRoot(List<String> hashes) {
        if (hashes.size() == 1) {
            return hashes.get(0);
        }
        List<String> currentLevel = new ArrayList<>(hashes);
        while (currentLevel.size() > 1) {
            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                if (i + 1 < currentLevel.size()) {
                    nextLevel.add(computeSha256(currentLevel.get(i) + currentLevel.get(i + 1)));
                } else {
                    nextLevel.add(computeSha256(currentLevel.get(i) + currentLevel.get(i)));
                }
            }
            currentLevel = nextLevel;
        }
        return currentLevel.get(0);
    }

    private String hashTransaction(StarkTransaction tx) {
        String data = String.format("%s|%s|%s|%s|%d",
                tx.getTxId(), tx.getSenderAccount(), tx.getRecipientAccount(),
                tx.getAmount() != null ? tx.getAmount().toString() : "0", tx.getNonce());
        return computeSha256(data);
    }

    private String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
