package com.paypulse.research.rollback;

import com.paypulse.research.rollback.crypto.Ed25519AttestationVerifier;
import com.paypulse.research.rollback.model.dto.RollbackDecisionResponse;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.enums.*;
import com.paypulse.research.rollback.repository.SagaCompensationRepository;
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
public class AdjudicationDeliveredUnsatisfactoryTest {

    @Autowired
    private RollbackGovernanceService governanceService;

    @Autowired
    private SagaCompensationRepository compensationRepository;

    @Autowired
    private Ed25519AttestationVerifier attestationVerifier;

    @Test
    @DisplayName("Verify 'Delivered but Unsatisfactory' claims route to ADJUDICATION and block automated Saga rollback")
    @Transactional
    public void testAdjudicationDeliveredUnsatisfactory() {
        // 1. Generate Ed25519 keypair for trigger authority
        var keyPair = attestationVerifier.generateKeyPair();

        // 2. Build signed claim payload for subjective dissatisfaction
        byte[] payload = "CLAIM:DELIVERED_UNSATISFACTORY:ORDER_REF=ORD-77441:LATENCY_DEGRADED=true:REPORT_HASH=0xABCD".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        // Payment made 15 minutes ago (within 24h window and past 30s cooling off)
        long paymentTime = Instant.now().toEpochMilli() - (15 * 60 * 1000L);

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-UNSATISFACTORY-001")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.DELIVERED_UNSATISFACTORY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(signatureHex)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("120000.00"))
                .debtorAccount("ACC-BUYER-02")
                .creditorAccount("ACC-SELLER-02")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        // 3. Evaluate & Execute
        RollbackDecisionResponse response = governanceService.evaluateAndExecuteRollback(request, "CORR-TEST-ADJUDICATE");

        // 4. Assertions: Must route to ADJUDICATION
        assertNotNull(response);
        assertEquals(OutcomePathway.ADJUDICATION, response.getOutcomePathway());
        assertEquals("RULE-DELIVERED-UNSATISFACTORY", response.getMatchedRuleId());
        assertNotNull(response.getAdjudicationCaseId(), "Adjudication Case ID must be assigned");
        assertTrue(response.getAdjudicationCaseId().startsWith("ADJUDICATE-"));

        // 5. Critical Invariant: Auto-rollback compensation MUST NOT be executed for subjective disputes
        assertNull(response.getCompensationTxId(), "Compensation transaction ID must be null for adjudication");
        assertTrue(compensationRepository.findByRollbackRequestId(response.getRequestId()).isEmpty(),
                "No Saga compensation entity may be created when claim is routed to adjudication tribunal");
    }
}
