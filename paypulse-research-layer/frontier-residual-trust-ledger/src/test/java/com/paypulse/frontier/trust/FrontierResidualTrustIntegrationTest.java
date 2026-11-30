package com.paypulse.frontier.trust;

import com.paypulse.frontier.trust.model.ConsensusRoundResult;
import com.paypulse.frontier.trust.model.TransactionProposal;
import com.paypulse.frontier.trust.model.TrustBenchmarkResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrontierResidualTrustIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Propose API commits transaction through BFT consensus")
    void testProposeAndCommitEndpoint() {
        TransactionProposal proposal = TransactionProposal.builder()
                .proposalId("tx_integ_bft_01")
                .senderAccountId("acc_payer_corp")
                .receiverAccountId("acc_payee_vendor")
                .currency("INR")
                .amount(new BigDecimal("15000.00"))
                .memo("Integ test BFT transfer")
                .build();

        ResponseEntity<ConsensusRoundResult> response = restTemplate.postForEntity(
                "/api/v1/trust/propose", proposal, ConsensusRoundResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertTrue(response.getBody().getQuorumSignaturesObtained() >= 3);
        assertNotNull(response.getBody().getCommittedBlock());
    }

    @Test
    @DisplayName("Nodes API returns all 4 consortium nodes with trust scores and vector clocks")
    void testGetNodesEndpoint() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/v1/trust/nodes", List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(4, response.getBody().size(), "There must be exactly 4 consortium nodes");
    }

    @Test
    @DisplayName("Blocks API returns paginated committed blocks")
    void testGetBlocksEndpoint() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/trust/blocks", Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("content"));
    }

    @Test
    @DisplayName("Benchmark API runs empirical BFT rounds and calculates p50/p95 latency")
    void testBenchmarkEndpoint() {
        ResponseEntity<TrustBenchmarkResult> response = restTemplate.postForEntity(
                "/api/v1/trust/benchmark?rounds=15", null, TrustBenchmarkResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(15, response.getBody().getTotalRounds());
        assertTrue(response.getBody().getP50LatencyMs() >= 0.0);
    }
}
