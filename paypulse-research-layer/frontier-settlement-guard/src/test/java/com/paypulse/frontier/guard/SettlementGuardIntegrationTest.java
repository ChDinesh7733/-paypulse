package com.paypulse.frontier.guard;

import com.paypulse.frontier.guard.model.BenchmarkResult;
import com.paypulse.frontier.guard.model.GuardRequest;
import com.paypulse.frontier.guard.model.GuardVerdict;
import com.paypulse.frontier.guard.model.ProofStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SettlementGuardIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Verify API approves valid settlement transfer")
    void testVerifyValidTransfer() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_integ_001")
                .senderAccountId("acc_user_1")
                .receiverAccountId("acc_user_2")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("5000.00"))
                .receiverInitialBalance(new BigDecimal("1000.00"))
                .grossAmount(new BigDecimal("500.00"))
                .feeAmount(new BigDecimal("5.00"))
                .singleMandateCap(new BigDecimal("10000.00"))
                .build();

        ResponseEntity<GuardVerdict> response = restTemplate.postForEntity(
                "/api/v1/guard/verify", request, GuardVerdict.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ProofStatus.PROVED_UNSAT, response.getBody().getProofStatus());
        assertTrue(response.getBody().isAllowedToCommit());
    }

    @Test
    @DisplayName("Verify API rejects overdraft transfer")
    void testVerifyOverdraftTransfer() {
        GuardRequest request = GuardRequest.builder()
                .transactionId("tx_integ_002")
                .senderAccountId("acc_user_3")
                .receiverAccountId("acc_user_4")
                .currency("INR")
                .senderInitialBalance(new BigDecimal("50.00"))
                .receiverInitialBalance(new BigDecimal("1000.00"))
                .grossAmount(new BigDecimal("500.00"))
                .feeAmount(BigDecimal.ZERO)
                .build();

        ResponseEntity<GuardVerdict> response = restTemplate.postForEntity(
                "/api/v1/guard/verify", request, GuardVerdict.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ProofStatus.VIOLATED_SAT, response.getBody().getProofStatus());
        assertFalse(response.getBody().isAllowedToCommit());
        assertNotNull(response.getBody().getCounterexample());
    }

    @Test
    @DisplayName("Stats API returns solver counts")
    void testGetStats() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/guard/stats", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("totalVerificationsEvaluated"));
    }

    @Test
    @DisplayName("Benchmark API runs empirical iterations and returns percentiles")
    void testBenchmarkExecution() {
        ResponseEntity<BenchmarkResult> response = restTemplate.postForEntity(
                "/api/v1/guard/benchmark?iterations=20", null, BenchmarkResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(20, response.getBody().getTotalRuns());
        assertTrue(response.getBody().getP50LatencyMs() >= 0.0);
    }
}
