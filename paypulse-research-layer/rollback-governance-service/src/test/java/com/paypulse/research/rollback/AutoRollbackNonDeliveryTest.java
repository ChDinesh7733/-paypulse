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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class AutoRollbackNonDeliveryTest {

    @Autowired
    private RollbackGovernanceService governanceService;

    @Autowired
    private SagaCompensationRepository compensationRepository;

    @Autowired
    private Ed25519AttestationVerifier attestationVerifier;

    @Test
    @DisplayName("Verify 'Paid and Never Delivered' signed claim triggers AUTO_ROLLBACK and executes Saga compensation")
    @Transactional
    public void testAutoRollbackNonDelivery() {
        // 1. Generate Ed25519 keypair for trigger authority (e.g. Escrow Oracle)
        var keyPair = attestationVerifier.generateKeyPair();

        // 2. Build signed non-delivery attestation payload
        byte[] payload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-ORDER-8812:TIMEOUT_EPOCH=1795000000:MERKLE_ROOT=0x8899".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        // Payment made 5 minutes ago (cooling off > 30s and < 24h)
        long paymentTime = Instant.now().toEpochMilli() - (5 * 60 * 1000L);

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-NON-DELIVERY-001")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(signatureHex)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("75000.00"))
                .debtorAccount("ACC-BUYER-01")
                .creditorAccount("ACC-SELLER-01")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        // 3. Evaluate & Execute
        RollbackDecisionResponse response = governanceService.evaluateAndExecuteRollback(request, "CORR-TEST-NON-DELIV");

        // 4. Assertions: Must be AUTO_ROLLBACK
        assertNotNull(response);
        assertEquals(OutcomePathway.AUTO_ROLLBACK, response.getOutcomePathway());
        assertEquals("RULE-NON-DELIVERY", response.getMatchedRuleId());
        assertNotNull(response.getCompensationTxId(), "Compensation transaction ID must be present");
        assertTrue(response.getCompensationTxId().startsWith("TX-REV-"));

        // 5. Verify Saga compensation entity in database
        Optional<SagaCompensationEntity> compensation = compensationRepository.findByRollbackRequestId(response.getRequestId());
        assertTrue(compensation.isPresent());
        assertEquals(SagaStatus.COMPENSATED_SUCCESS, compensation.get().getSagaStatus());
        assertEquals(new BigDecimal("75000.00"), compensation.get().getReversalAmountUsd());
        assertEquals("ACC-SELLER-01", compensation.get().getSourceAccount());
        assertEquals("ACC-BUYER-01", compensation.get().getDestinationAccount());
    }
}
