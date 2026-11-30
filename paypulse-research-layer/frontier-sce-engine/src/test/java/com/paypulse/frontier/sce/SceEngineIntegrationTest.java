package com.paypulse.frontier.sce;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.sce.model.*;
import com.paypulse.frontier.sce.model.dto.SettlementIntentRequest;
import com.paypulse.frontier.sce.model.dto.SettlementIntentResponse;
import com.paypulse.frontier.sce.tla.SceFormalModelChecker;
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
@DisplayName("PayPulse SCE Engine Spring Boot Integration Test Suite")
class SceEngineIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Health endpoint should return UP status and active middleware metadata")
    void shouldReturnHealthStatus() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/sce/health", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("frontier-sce-engine", response.getBody().get("service"));
    }

    @Test
    @DisplayName("Formal verification endpoint should model check SceStateMachine.tla successfully")
    void shouldRunFormalVerificationEndpoint() {
        ResponseEntity<SceFormalModelChecker.ModelCheckingResult> response =
                restTemplate.getForEntity("/api/v1/sce/formal-verification/verify", SceFormalModelChecker.ModelCheckingResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isVerificationPassed());
        assertEquals(0, response.getBody().getInvariantViolations());
    }

    @Test
    @DisplayName("Liquidity matrix endpoint should return pool depths across connected rails")
    void shouldReturnLiquidityMatrix() {
        ResponseEntity<Object[]> response = restTemplate.getForEntity("/api/v1/sce/liquidity-matrix", Object[].class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length >= 4);
    }

    @Test
    @DisplayName("Settlement intent should execute atomically with state vector creation and protocol fee")
    void shouldProcessSettlementIntentSuccessfully() {
        long now = System.currentTimeMillis();

        ComplianceEnvelope envelope = ComplianceEnvelope.builder()
                .envelopeId("ENV-INT-001")
                .gtxId("GTX-INT-001")
                .lei("5493006MHB84DD0ZWV18")
                .sanctionsScreenPassToken("SANCTIONS_CLEARED_PASS_TOKEN_2026")
                .originatorDid("did:paypulse:bank:jpmc")
                .beneficiaryDid("did:paypulse:bank:barclays")
                .jurisdiction(AssetProfile.Jurisdiction.US_FINCEN)
                .issuedEpochMs(now)
                .validityWindowMs(120000)
                .build();
        envelope.setEnvelopeDigest(envelope.calculateDigest());

        AssetProfile profile = AssetProfile.builder()
                .assetClass(AssetProfile.AssetClass.FIAT)
                .currency("USD")
                .amount(new BigDecimal("150000.00"))
                .corridor("DOMESTIC-USD")
                .finalityRequirement(AssetProfile.FinalityRequirement.ATOMIC_DETERMINISTIC)
                .build();

        SettlementIntentRequest request = SettlementIntentRequest.builder()
                .originatorId("INST-JPMC-US")
                .beneficiaryId("INST-BARCLAYS-UK")
                .sourceCurrency("USD")
                .targetCurrency("USD")
                .sourceAmount(new BigDecimal("150000.00"))
                .targetAmount(new BigDecimal("149962.50"))
                .assetProfile(profile)
                .complianceEnvelope(envelope)
                .build();

        ResponseEntity<SettlementIntentResponse> response =
                restTemplate.postForEntity("/api/v1/sce/settlement-intent", request, SettlementIntentResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(CrossRailStatus.SETTLED_ATOMICALLY, response.getBody().getStatus());
        assertEquals(RailType.RTGS_INSTITUTIONAL, response.getBody().getSelectedSourceRail());
        assertNotNull(response.getBody().getStateVectorHash());
        assertNotNull(response.getBody().getProtocolFeeAmount());
        assertTrue(response.getBody().getProtocolFeeAmount().compareTo(BigDecimal.ZERO) > 0);

        // Fetch Canonical State Vector
        String gtxId = response.getBody().getGtxId();
        ResponseEntity<CrossRailStateVector> stateResponse =
                restTemplate.getForEntity("/api/v1/sce/state-vector/" + gtxId, CrossRailStateVector.class);

        assertEquals(HttpStatus.OK, stateResponse.getStatusCode());
        assertNotNull(stateResponse.getBody());
        assertEquals(gtxId, stateResponse.getBody().getGtxId());
        assertEquals(CrossRailStatus.SETTLED_ATOMICALLY, stateResponse.getBody().getStatus());
    }

    @Test
    @DisplayName("Latency benchmark endpoint should return honest empirical timing metrics")
    void shouldReturnLatencyBenchmark() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/sce/benchmark/latency", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().containsKey("p50LatencyMicros"));
        assertTrue(response.getBody().containsKey("p95LatencyMicros"));
        assertEquals("PASS", response.getBody().get("verificationStatus"));
    }
}
