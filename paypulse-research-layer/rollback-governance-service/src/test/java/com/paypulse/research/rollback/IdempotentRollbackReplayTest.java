package com.paypulse.research.rollback;

import com.paypulse.research.rollback.crypto.Ed25519AttestationVerifier;
import com.paypulse.research.rollback.model.dto.RollbackDecisionResponse;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.entity.SagaCompensationEntity;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class IdempotentRollbackReplayTest {

    @Autowired
    private RollbackGovernanceService governanceService;

    @Autowired
    private SagaCompensationRepository compensationRepository;

    @Autowired
    private Ed25519AttestationVerifier attestationVerifier;

    @Test
    @DisplayName("Verify identical idempotency key yields cached response with 0 duplicate ledger debits")
    @Transactional
    public void testIdempotentRollbackReplay() {
        var keyPair = attestationVerifier.generateKeyPair();
        byte[] payload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-ORDER-77001:AMOUNT=40000".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        long paymentTime = Instant.now().toEpochMilli() - (3 * 60 * 1000L); // 3 minutes ago
        String idempotencyKey = "IDEM-REPLAY-EXACT-001";

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(signatureHex)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("40000.00"))
                .debtorAccount("ACC-REPLAY-BUYER")
                .creditorAccount("ACC-REPLAY-SELLER")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        // First Execution
        RollbackDecisionResponse firstResponse = governanceService.evaluateAndExecuteRollback(request, "CORR-FIRST-TRY");
        assertNotNull(firstResponse);
        assertEquals(OutcomePathway.AUTO_ROLLBACK, firstResponse.getOutcomePathway());
        assertFalse(firstResponse.isIdempotentReplay(), "First call must not be marked as replay");
        assertNotNull(firstResponse.getCompensationTxId());

        // Second Execution with exact same idempotencyKey
        RollbackDecisionResponse replayResponse = governanceService.evaluateAndExecuteRollback(request, "CORR-SECOND-TRY");
        assertNotNull(replayResponse);
        assertTrue(replayResponse.isIdempotentReplay(), "Second call must be marked as idempotent replay");
        assertEquals(firstResponse.getRequestId(), replayResponse.getRequestId(), "Request ID must match");
        assertEquals(firstResponse.getCompensationTxId(), replayResponse.getCompensationTxId(), "Compensation Tx ID must match");
        assertEquals(firstResponse.getOutcomePathway(), replayResponse.getOutcomePathway(), "Outcome pathway must match");

        // Verify that only ONE compensation transaction exists for this request (no duplicate debits)
        List<SagaCompensationEntity> compensations = compensationRepository.findAll().stream()
                .filter(c -> c.getRollbackRequestId().equals(firstResponse.getRequestId()))
                .toList();

        assertEquals(1, compensations.size(), "Strictly one compensation record must exist for this request ID");
    }
}
