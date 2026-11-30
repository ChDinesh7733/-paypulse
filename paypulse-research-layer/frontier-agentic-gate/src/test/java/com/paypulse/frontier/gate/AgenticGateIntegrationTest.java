package com.paypulse.frontier.gate;

import com.paypulse.frontier.gate.model.AgentChallenge;
import com.paypulse.frontier.gate.model.RiskHoldEvaluation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PayPulse Agentic Payment Gate Spring Boot Integration Test Suite")
class AgenticGateIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Health endpoint should return UP status and gate standard")
    void shouldReturnHealthStatus() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/agentic/health", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("frontier-agentic-gate", response.getBody().get("service"));
    }

    @Test
    @DisplayName("Unauthenticated request to fulfillment endpoint MUST return HTTP 402 with WWW-Authenticate header")
    void shouldReturnHttp402ChallengeWhenUnauthenticated() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("taskId", "TASK-001"), headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/v1/agentic/fulfillment/execute", entity, Map.class);

        assertEquals(HttpStatus.PAYMENT_REQUIRED, response.getStatusCode(), "Must return HTTP 402 Payment Required");
        String wwwAuth = response.getHeaders().getFirst("WWW-Authenticate");
        assertNotNull(wwwAuth, "Response must include WWW-Authenticate header");
        assertTrue(wwwAuth.contains("Payment realm=\"PayPulseAgenticCommerce\""));
        assertTrue(wwwAuth.contains("challenge="));
    }

    @Test
    @DisplayName("Request with valid Authorization: Payment header must succeed and return Payment-Receipt")
    void shouldSucceedWithPaymentAuthorization() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Payment PAY_REC_TOKEN_987654321");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(Map.of("taskId", "TASK-002"), headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/v1/agentic/fulfillment/execute", entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("FULFILLMENT_COMPLETED", response.getBody().get("status"));

        String receipt = response.getHeaders().getFirst("Payment-Receipt");
        assertNotNull(receipt, "Must return Payment-Receipt header");
        assertTrue(receipt.startsWith("RECEIPT-AUTH-"));
    }

    @Test
    @DisplayName("Challenge generation endpoint should return structured challenge")
    void shouldGenerateStructuredChallenge() {
        ResponseEntity<AgentChallenge> response = restTemplate.postForEntity(
                "/api/v1/agentic/challenge?resourceUri=/api/gpu&amount=25.00&currency=USD",
                null, AgentChallenge.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(new BigDecimal("25.00"), response.getBody().getRequiredAmount());
        assertEquals("USD", response.getBody().getCurrency());
        assertNotNull(response.getBody().getNonce());
    }

    @Test
    @DisplayName("Data plane streaming should record events and evaluate risk")
    void shouldStreamTelemetryAndEvaluateRisk() {
        String url = "/api/v1/agentic/data-plane/stream?gtxId=GTX-INT-001&agentDid=did:paypulse:agent:01&amount=500.00&delegationDepth=1";
        ResponseEntity<RiskHoldEvaluation> response = restTemplate.postForEntity(url, null, RiskHoldEvaluation.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("CLEARED", response.getBody().getStatus());
        assertFalse(response.getBody().isHoldInserted());
    }
}
