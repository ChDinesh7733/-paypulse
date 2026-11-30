package com.paypulse.frontier.pqc;

import com.paypulse.frontier.pqc.controller.PqcAgilityController;
import com.paypulse.frontier.pqc.entity.SignedPaymentAuthorizationEntity;
import com.paypulse.frontier.pqc.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrontierPqcAgilityIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Integration: Register participant, sign hybrid payment, and verify dual signatures")
    void testRegisterParticipantAndSignPayment_HybridFlow() {
        // 1. Register participant
        PqcAgilityController.RegisterParticipantRequest regReq = new PqcAgilityController.RegisterParticipantRequest(
                "bank_chase_integ",
                "JPMorgan Chase Integration Node",
                CryptoAlgorithmSuite.HYBRID_COMPOSITE
        );

        ResponseEntity<CompositeKeyPair> regResp = restTemplate.postForEntity(
                "/api/v1/pqc/participants/register",
                regReq,
                CompositeKeyPair.class
        );

        assertEquals(HttpStatus.OK, regResp.getStatusCode());
        CompositeKeyPair keyPair = regResp.getBody();
        assertNotNull(keyPair);
        assertNotNull(keyPair.getClassicPublicKeyHex());
        assertNotNull(keyPair.getPqcPublicKeyHex());
        assertEquals(1984, keyPair.getCombinedPublicKeySizeBytes());

        // 2. Sign payment on FEDNOW_US corridor
        PqcAgilityController.SignPaymentRequest signReq = new PqcAgilityController.SignPaymentRequest(
                "FEDNOW_US",
                "bank_chase_integ",
                "bank_bofa_nc",
                new BigDecimal("15000.00"),
                "USD",
                "PMT-INTEG-001"
        );

        ResponseEntity<SignedPaymentAuthorizationEntity> signResp = restTemplate.postForEntity(
                "/api/v1/pqc/sign",
                signReq,
                SignedPaymentAuthorizationEntity.class
        );

        assertEquals(HttpStatus.OK, signResp.getStatusCode());
        SignedPaymentAuthorizationEntity auth = signResp.getBody();
        assertNotNull(auth);
        assertEquals("PMT-INTEG-001", auth.getPaymentReference());
        assertNotNull(auth.getClassicSignatureHex());
        assertNotNull(auth.getPqcSignatureHex());
        assertTrue(auth.getWirePayloadSizeBytes() > 3000);

        // 3. Verify payment via verify endpoint
        PqcAgilityController.VerifyPaymentRequest verifyReq = new PqcAgilityController.VerifyPaymentRequest(
                "PMT-INTEG-001",
                "FEDNOW_US",
                "bank_chase_integ",
                "bank_bofa_nc",
                new BigDecimal("15000.00"),
                "USD",
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                auth.getClassicSignatureHex(),
                auth.getPqcSignatureHex()
        );

        ResponseEntity<PqcVerificationVerdict> verifyResp = restTemplate.postForEntity(
                "/api/v1/pqc/verify",
                verifyReq,
                PqcVerificationVerdict.class
        );

        assertEquals(HttpStatus.OK, verifyResp.getStatusCode());
        PqcVerificationVerdict verdict = verifyResp.getBody();
        assertNotNull(verdict);
        assertTrue(verdict.isOverallValid());
        assertTrue(verdict.isClassicSignatureValid());
        assertTrue(verdict.isPqcSignatureValid());
        assertFalse(verdict.isDowngradeDetected());
    }

    @Test
    @DisplayName("Integration: Corridor policy blocks classical downgrade when hybrid enforced")
    void testCorridorDowngradePolicyEnforcement() {
        // Attempting to sign a payment using a legacy participant on a corridor requiring HYBRID_COMPOSITE
        PqcAgilityController.SignPaymentRequest signReq = new PqcAgilityController.SignPaymentRequest(
                "FEDNOW_US",
                "fintech_legacy_node", // Registered in seed data with CLASSIC_ED25519
                "bank_bofa_nc",
                new BigDecimal("5000.00"),
                "USD",
                "PMT-DOWNGRADE-TEST"
        );

        ResponseEntity<String> signResp = restTemplate.postForEntity(
                "/api/v1/pqc/sign",
                signReq,
                String.class
        );

        // Expect failure (500 or 400 depending on exception handling)
        assertTrue(signResp.getStatusCode().isError(), "Should reject downgrade attempt on FEDNOW_US");
    }

    @Test
    @DisplayName("Integration: Wire overhead telemetry reports correct sizes and inflation ratio")
    void testBandwidthStatsEndpoint() {
        ResponseEntity<BandwidthOverheadStats> resp = restTemplate.getForEntity(
                "/api/v1/pqc/telemetry/bandwidth",
                BandwidthOverheadStats.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        BandwidthOverheadStats stats = resp.getBody();
        assertNotNull(stats);
        assertEquals(96, stats.getClassicTotalWireBytes());
        assertEquals(5245, stats.getPqcTotalWireBytes());
        assertEquals(5341, stats.getHybridTotalWireBytes());
        assertTrue(stats.getPqcInflationRatio() > 50.0);
        assertTrue(stats.getHybridInflationRatio() > 50.0);
    }

    @Test
    @DisplayName("Integration: Benchmark endpoint returns honest measured percentiles")
    void testBenchmarkEndpoint() {
        PqcAgilityController.BenchmarkRequest req = new PqcAgilityController.BenchmarkRequest(10);

        ResponseEntity<PqcBenchmarkReport> resp = restTemplate.postForEntity(
                "/api/v1/pqc/benchmark",
                req,
                PqcBenchmarkReport.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        PqcBenchmarkReport report = resp.getBody();
        assertNotNull(report);
        assertEquals(10, report.getIterations());
        assertTrue(report.getP50HybridLatencyMs() >= 0.0);
        assertTrue(report.getP95HybridLatencyMs() >= 0.0);
        assertNotNull(report.getHonestyNotes());
    }
}
