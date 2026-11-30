package com.paypulse.research.rollback;

import com.paypulse.research.rollback.crypto.Ed25519AttestationVerifier;
import com.paypulse.research.rollback.model.dto.RollbackDecisionResponse;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.enums.*;
import com.paypulse.research.rollback.service.RollbackGovernanceService;
import org.bouncycastle.util.encoders.Hex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TemporalBoundaryBreachTest {

    @Autowired
    private RollbackGovernanceService governanceService;

    @Autowired
    private Ed25519AttestationVerifier attestationVerifier;

    @Test
    @DisplayName("Verify claim submitted past 24-hour maximum window is DENIED with TEMPORAL_WINDOW_EXPIRED")
    @Transactional
    public void testTemporalWindowExpiredDenied() {
        var keyPair = attestationVerifier.generateKeyPair();
        byte[] payload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-EXPIRED-001".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        // Payment made 26 hours ago (exceeds 24h = 86,400,000 ms)
        long paymentTime = Instant.now().toEpochMilli() - (26 * 3600 * 1000L);

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-TEMPORAL-EXPIRED-001")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(signatureHex)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("30000.00"))
                .debtorAccount("ACC-LATE-BUYER")
                .creditorAccount("ACC-LATE-SELLER")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        RollbackDecisionResponse response = governanceService.evaluateAndExecuteRollback(request, "CORR-WINDOW-EXPIRED");

        assertNotNull(response);
        assertEquals(OutcomePathway.DENY, response.getOutcomePathway());
        assertNotNull(response.getRejectionReason());
        assertTrue(response.getRejectionReason().contains("exceeds maximum policy window"),
                "Rejection reason must indicate temporal window breach");
        assertNull(response.getCompensationTxId(), "No compensation when temporal window is breached");
    }

    @Test
    @DisplayName("Verify claim submitted within 30-second cooling-off period is DENIED with COOLING_OFF_ACTIVE")
    @Transactional
    public void testCoolingOffPeriodActiveDenied() {
        var keyPair = attestationVerifier.generateKeyPair();
        byte[] payload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-COOLING-002".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        // Payment made just 5 seconds ago (within 30s cooling-off period)
        long paymentTime = Instant.now().toEpochMilli() - 5000L;

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-COOLING-OFF-002")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(signatureHex)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("15000.00"))
                .debtorAccount("ACC-RUSH-BUYER")
                .creditorAccount("ACC-RUSH-SELLER")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        RollbackDecisionResponse response = governanceService.evaluateAndExecuteRollback(request, "CORR-COOLING-OFF");

        assertNotNull(response);
        assertEquals(OutcomePathway.DENY, response.getOutcomePathway());
        assertNotNull(response.getRejectionReason());
        assertTrue(response.getRejectionReason().contains("cooling-off period"),
                "Rejection reason must indicate cooling-off active");
        assertNull(response.getCompensationTxId(), "No compensation during cooling-off period");
    }
}
