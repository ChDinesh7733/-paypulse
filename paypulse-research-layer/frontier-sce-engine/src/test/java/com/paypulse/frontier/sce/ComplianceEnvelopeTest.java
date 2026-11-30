package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.exception.ComplianceAttestationInvalidException;
import com.paypulse.frontier.sce.exception.ComplianceEnvelopeExpiredException;
import com.paypulse.frontier.sce.model.AssetProfile;
import com.paypulse.frontier.sce.model.ComplianceEnvelope;
import com.paypulse.frontier.sce.service.SceEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SCE Compliance Envelope & Continuity Enforcement Tests")
class ComplianceEnvelopeTest {

    private final SceEngineService sceService = new SceEngineService(null, null, null);

    @Test
    @DisplayName("Should detect expired compliance window and reject rail dispatch")
    void shouldRejectExpiredEnvelope() {
        long now = System.currentTimeMillis();
        ComplianceEnvelope envelope = ComplianceEnvelope.builder()
                .envelopeId("ENV-001")
                .gtxId("GTX-EXP-01")
                .lei("9845000ABCD123456789")
                .sanctionsScreenPassToken("TOKEN-VALID-OK")
                .originatorDid("did:paypulse:bank:jpmc")
                .beneficiaryDid("did:paypulse:bank:goldman")
                .jurisdiction(AssetProfile.Jurisdiction.US_FINCEN)
                .issuedEpochMs(now - 150000) // issued 150 seconds ago
                .validityWindowMs(120000)    // valid for 120 seconds
                .build();
        envelope.setEnvelopeDigest(envelope.calculateDigest());

        assertThrows(ComplianceEnvelopeExpiredException.class, () ->
                sceService.validateComplianceContinuity(envelope, new BigDecimal("1000.00"), "USD", now));
    }

    @Test
    @DisplayName("Should detect tampered digest in compliance envelope")
    void shouldDetectTamperedDigest() {
        long now = System.currentTimeMillis();
        ComplianceEnvelope envelope = ComplianceEnvelope.builder()
                .envelopeId("ENV-002")
                .gtxId("GTX-TAMP-01")
                .lei("9845000ABCD123456789")
                .sanctionsScreenPassToken("TOKEN-VALID-OK")
                .originatorDid("did:paypulse:bank:jpmc")
                .beneficiaryDid("did:paypulse:bank:goldman")
                .jurisdiction(AssetProfile.Jurisdiction.US_FINCEN)
                .issuedEpochMs(now)
                .validityWindowMs(120000)
                .envelopeDigest("TAMPERED_HASH_1234567890ABCDEF")
                .build();

        assertThrows(ComplianceAttestationInvalidException.class, () ->
                sceService.validateComplianceContinuity(envelope, new BigDecimal("1000.00"), "USD", now));
    }

    @Test
    @DisplayName("Should enforce mandatory 20-digit LEI for RBI transactions >= 50 Crore INR")
    void shouldEnforceRbiLeiMandate() {
        long now = System.currentTimeMillis();
        // 50 Crore INR = 500,000,000 INR
        BigDecimal largeAmount = new BigDecimal("500000000.00");

        ComplianceEnvelope invalidEnvelope = ComplianceEnvelope.builder()
                .envelopeId("ENV-003")
                .gtxId("GTX-RBI-01")
                .lei(null) // Missing LEI
                .sanctionsScreenPassToken("TOKEN-VALID-OK")
                .originatorDid("did:paypulse:bank:sbi")
                .beneficiaryDid("did:paypulse:bank:hdfc")
                .jurisdiction(AssetProfile.Jurisdiction.RBI_INDIA)
                .issuedEpochMs(now)
                .validityWindowMs(120000)
                .build();
        invalidEnvelope.setEnvelopeDigest(invalidEnvelope.calculateDigest());

        assertThrows(ComplianceAttestationInvalidException.class, () ->
                sceService.validateComplianceContinuity(invalidEnvelope, largeAmount, "INR", now));

        // Now with valid 20-character LEI
        ComplianceEnvelope validEnvelope = ComplianceEnvelope.builder()
                .envelopeId("ENV-004")
                .gtxId("GTX-RBI-02")
                .lei("335800QG1J47W87Y0978") // Valid 20-char LEI
                .sanctionsScreenPassToken("TOKEN-VALID-OK")
                .originatorDid("did:paypulse:bank:sbi")
                .beneficiaryDid("did:paypulse:bank:hdfc")
                .jurisdiction(AssetProfile.Jurisdiction.RBI_INDIA)
                .issuedEpochMs(now)
                .validityWindowMs(120000)
                .build();
        validEnvelope.setEnvelopeDigest(validEnvelope.calculateDigest());

        assertDoesNotThrow(() ->
                sceService.validateComplianceContinuity(validEnvelope, largeAmount, "INR", now));
    }
}
