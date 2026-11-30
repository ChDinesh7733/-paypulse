package com.paypulse.frontier.mesh;

import com.paypulse.frontier.mesh.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("PayPulse Institutional Mesh Spring Boot Integration Test Suite")
class InstitutionalMeshIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Health endpoint should return UP status and custody scheme")
    void shouldReturnHealthStatus() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/mesh/health", Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("Shamir-FROST 2-of-3 Threshold", response.getBody().get("custodyScheme"));
    }

    @Test
    @DisplayName("Should resolve W3C DID document via REST endpoint")
    void shouldResolveDidViaRest() {
        ResponseEntity<W3CDidDocument> response = restTemplate.getForEntity(
                "/api/v1/mesh/did/did:paypulse:bank:jpmorgan", W3CDidDocument.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("did:paypulse:bank:jpmorgan", response.getBody().getId());
    }

    @Test
    @DisplayName("Should retrieve institutional Verifiable Credential via REST endpoint")
    void shouldRetrieveVcViaRest() {
        ResponseEntity<InstitutionalVerifiableCredential> response = restTemplate.getForEntity(
                "/api/v1/mesh/vc/did:paypulse:bank:sbi", InstitutionalVerifiableCredential.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("State Bank of India", response.getBody().getInstitutionName());
        assertEquals("335800QG1J47W87Y0978", response.getBody().getLei());
    }

    @Test
    @DisplayName("Should execute 2-of-3 MPC threshold signing session via REST endpoint")
    void shouldExecuteMpcSignViaRest() {
        ResponseEntity<MpcThresholdSignature> response = restTemplate.postForEntity(
                "/api/v1/mesh/mpc/sign?message=TEST_SETTLEMENT_DIGEST&nodes=1,2", null, MpcThresholdSignature.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isThresholdSatisfied());
        assertNotNull(response.getBody().getAggregatedSignatureHex());
    }

    @Test
    @DisplayName("Should generate regulatory envelope via REST endpoint")
    void shouldGenerateRegulatoryEnvelopeViaRest() {
        String url = "/api/v1/mesh/regulatory/envelope?jurisdiction=RBI&gtxId=GTX-001&amount=600000000.00&currency=INR&originatorLei=335800QG1J47W87Y0978&beneficiaryLei=549300DC667D33967814";
        ResponseEntity<RegulatoryEnvelope> response = restTemplate.postForEntity(url, null, RegulatoryEnvelope.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(RegulatoryEnvelope.JurisdictionCode.RBI, response.getBody().getJurisdiction());
        assertTrue(response.getBody().isMandatoryReportingTriggered());
    }
}
