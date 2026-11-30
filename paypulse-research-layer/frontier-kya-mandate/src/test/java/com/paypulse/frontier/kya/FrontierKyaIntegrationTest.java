package com.paypulse.frontier.kya;

import com.paypulse.frontier.kya.entity.KyaMandateEntity;
import com.paypulse.frontier.kya.model.*;
import com.paypulse.frontier.kya.repository.KyaMandateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrontierKyaIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private KyaMandateRepository mandateRepository;

    @Test
    @DisplayName("Mandates API returns seeded root and delegated mandates")
    void testGetMandates() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/v1/kya/mandates", List.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().size() >= 2, "Seeded mandates must be present");
    }

    @Test
    @DisplayName("Verify and Execute API authorizes legitimate payment with valid delegation chain")
    void testVerifyAndExecuteLegitimatePayment() {
        List<KyaMandateEntity> mandates = mandateRepository.findAll();
        KyaMandateEntity rootEntity = mandates.stream().filter(m -> m.getDepth() == 0).findFirst().orElseThrow();
        KyaMandateEntity childEntity = mandates.stream()
                .filter(m -> m.getDepth() == 1 && rootEntity.getMandateId().equals(m.getParentMandateId()))
                .findFirst().orElseThrow();

        KyaMandate root = toModel(rootEntity);
        KyaMandate child = toModel(childEntity);

        DelegationChain chain = DelegationChain.builder()
                .chain(List.of(root, child))
                .build();

        ExecutionRequest request = ExecutionRequest.builder()
                .paymentId("pay_integ_001")
                .senderAccountId("acc_alice_treasury")
                .receiverAccountId("acc_vendor_aws")
                .currency("INR")
                .amount(new BigDecimal("5000.00")) // Under 25,000 limit
                .merchantCategoryCode("7372")       // Allowed MCC
                .delegationChain(chain)
                .build();

        ResponseEntity<KyaVerificationVerdict> response = restTemplate.postForEntity(
                "/api/v1/kya/verify-and-execute", request, KyaVerificationVerdict.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isAuthorizedToExecute());
        assertEquals(VerificationStatus.AUTHORIZED, response.getBody().getStatus());
        assertEquals(2, response.getBody().getChainDepthVerified());
    }

    @Test
    @DisplayName("Benchmark API measures empirical KYA delegation chain latencies")
    void testBenchmarkEndpoint() {
        ResponseEntity<KyaBenchmarkResult> response = restTemplate.postForEntity(
                "/api/v1/kya/benchmark?iterations=20", null, KyaBenchmarkResult.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(20, response.getBody().getTotalVerifications());
        assertTrue(response.getBody().getP50LatencyMs() >= 0.0);
    }

    @Test
    @DisplayName("Revocation API marks mandate revoked in CRL")
    void testRevokeMandateEndpoint() {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/v1/kya/mandates/revoke?mandateId=test_rev_id&revokedBy=admin&reason=security_sweep",
                null, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("MANDATE_REVOKED", response.getBody().get("status"));
    }

    private KyaMandate toModel(KyaMandateEntity entity) {
        return KyaMandate.builder()
                .mandateId(entity.getMandateId())
                .parentMandateId(entity.getParentMandateId())
                .issuerId(entity.getIssuerId())
                .subjectAgentId(entity.getSubjectAgentId())
                .scope(MandateScope.builder()
                        .currency(entity.getCurrency())
                        .maxSingleAmount(entity.getMaxSingleAmount())
                        .cumulativeCap(entity.getCumulativeCap())
                        .allowedMccList(entity.getAllowedMccList() != null ?
                                List.of(entity.getAllowedMccList().split(",")) : Collections.emptyList())
                        .build())
                .validFrom(entity.getValidFrom())
                .expiresAt(entity.getExpiresAt())
                .depth(entity.getDepth())
                .canonicalDigest(entity.getCanonicalDigest())
                .issuerSignature(entity.getIssuerSignature())
                .build();
    }
}
