package com.paypulse.frontier.graph;

import com.paypulse.frontier.graph.entity.FraudRingEntity;
import com.paypulse.frontier.graph.entity.QuarantinedAccountEntity;
import com.paypulse.frontier.graph.model.FraudRingVerdict;
import com.paypulse.frontier.graph.model.GraphBenchmarkResult;
import com.paypulse.frontier.graph.model.StreamingPaymentEvent;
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
class FrontierGraphFraudIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Rings API returns the canonical seeded mule ring")
    void testGetRings() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/v1/graph/rings", List.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().size() >= 1, "Seeded mule ring must be present in database");
    }

    @Test
    @DisplayName("Stream evaluate API detects newly completed circular ring and triggers quarantine")
    void testDetectRingAndQuarantine() {
        // Leg 1: test_u1 -> test_u2
        restTemplate.postForEntity("/api/v1/graph/stream-evaluate", StreamingPaymentEvent.builder()
                .transactionId("tx_integ_ring_1")
                .sourceAccountId("acc_integ_u1")
                .targetAccountId("acc_integ_u2")
                .currency("INR")
                .amount(new BigDecimal("20000.00"))
                .build(), FraudRingVerdict.class);

        // Leg 2: test_u2 -> test_u3
        restTemplate.postForEntity("/api/v1/graph/stream-evaluate", StreamingPaymentEvent.builder()
                .transactionId("tx_integ_ring_2")
                .sourceAccountId("acc_integ_u2")
                .targetAccountId("acc_integ_u3")
                .currency("INR")
                .amount(new BigDecimal("19800.00"))
                .build(), FraudRingVerdict.class);

        // Leg 3: test_u3 -> test_u1 (CLOSES RING!)
        ResponseEntity<FraudRingVerdict> response = restTemplate.postForEntity(
                "/api/v1/graph/stream-evaluate", StreamingPaymentEvent.builder()
                        .transactionId("tx_integ_ring_3_close")
                        .sourceAccountId("acc_integ_u3")
                        .targetAccountId("acc_integ_u1")
                        .currency("INR")
                        .amount(new BigDecimal("19500.00"))
                        .build(), FraudRingVerdict.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isRingDetected(), "Ring must be detected on closing transaction");
        assertEquals(FraudRingVerdict.RecommendedAction.QUARANTINE_PAYMENT, response.getBody().getAction());
        assertTrue(response.getBody().getRiskScore() >= 0.80);
        assertEquals(3, response.getBody().getDetectedCycle().getHopCount());
    }

    @Test
    @DisplayName("Quarantined accounts API returns frozen accounts and unfreeze endpoint clears them")
    void testQuarantinedAndUnfreeze() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/v1/graph/quarantined", List.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().size() >= 1);

        // Unfreeze account
        ResponseEntity<Map> unfreezeRes = restTemplate.postForEntity(
                "/api/v1/graph/accounts/acc_mule_alpha/unfreeze", null, Map.class);
        assertEquals(HttpStatus.OK, unfreezeRes.getStatusCode());
        assertNotNull(unfreezeRes.getBody());
        assertEquals("ACCOUNT_CLEARED", unfreezeRes.getBody().get("status"));
    }

    @Test
    @DisplayName("Benchmark API measures empirical in-stream cycle detection latencies")
    void testBenchmarkEndpoint() {
        ResponseEntity<GraphBenchmarkResult> response = restTemplate.postForEntity(
                "/api/v1/graph/benchmark?events=20", null, GraphBenchmarkResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(20, response.getBody().getTotalEventsProcessed());
        assertTrue(response.getBody().getP50LatencyMs() >= 0.0);
    }
}
