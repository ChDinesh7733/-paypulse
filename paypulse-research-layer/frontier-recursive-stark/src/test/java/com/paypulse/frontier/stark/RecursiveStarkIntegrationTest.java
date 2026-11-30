package com.paypulse.frontier.stark;

import com.paypulse.frontier.stark.model.BlockStarkProof;
import com.paypulse.frontier.stark.model.StarkTransaction;
import com.paypulse.frontier.stark.model.StarkTransactionBatch;
import com.paypulse.frontier.stark.model.Tier1StarkProof;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PayPulse Recursive STARK Spring Boot Integration Test Suite")
class RecursiveStarkIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Health endpoint should return UP status and PQC algorithm")
    void shouldReturnHealthStatus() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/stark/health", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("NIST FIPS 204 ML-DSA-65", response.getBody().get("quantumResistance"));
    }

    @Test
    @DisplayName("Full pipeline: Batch aggregation -> Block aggregation -> Verification")
    void shouldExecuteFullProofPipeline() {
        // 1. Ingest batch
        List<StarkTransaction> txs = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            txs.add(StarkTransaction.builder()
                    .txId("INT-TX-" + i)
                    .idempotencyKey("IDEMP-" + i)
                    .amount(new BigDecimal("100.00"))
                    .nonce(i)
                    .build());
        }
        StarkTransactionBatch batch = StarkTransactionBatch.builder()
                .batchId("BATCH-INT-001")
                .transactions(txs)
                .build();

        ResponseEntity<Tier1StarkProof> t1Response =
                restTemplate.postForEntity("/api/v1/stark/batch/aggregate", batch, Tier1StarkProof.class);
        assertEquals(HttpStatus.OK, t1Response.getStatusCode());
        assertNotNull(t1Response.getBody());
        assertEquals(32, t1Response.getBody().getTransactionCount());

        // 2. Aggregate into Block Proof
        ResponseEntity<BlockStarkProof> blockResponse =
                restTemplate.postForEntity("/api/v1/stark/block/aggregate", List.of(t1Response.getBody()), BlockStarkProof.class);
        assertEquals(HttpStatus.OK, blockResponse.getStatusCode());
        assertNotNull(blockResponse.getBody());
        assertEquals(32, blockResponse.getBody().getTotalAggregatedTransactions());
        assertEquals("ML-DSA-65", blockResponse.getBody().getPqcAlgorithm());

        // 3. Verify Block Proof
        ResponseEntity<Map> verifyResponse =
                restTemplate.postForEntity("/api/v1/stark/verify", blockResponse.getBody(), Map.class);
        assertEquals(HttpStatus.OK, verifyResponse.getStatusCode());
        assertNotNull(verifyResponse.getBody());
        assertEquals(Boolean.TRUE, verifyResponse.getBody().get("verified"));
    }

    @Test
    @DisplayName("Benchmark latency endpoint should return empirical p50/p90/p95 metrics")
    void shouldReturnBenchmarkMetrics() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/stark/benchmark/latency", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("tier1_p50_micros"));
        assertTrue(response.getBody().containsKey("pqc_block_p50_micros"));
        assertEquals("PASS", response.getBody().get("verification_status"));
    }
}
