package com.paypulse.research.rollback;

import com.paypulse.research.rollback.crypto.Ed25519AttestationVerifier;
import com.paypulse.research.rollback.exception.InvalidAttestationSignatureException;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.enums.EvidenceStandard;
import com.paypulse.research.rollback.model.enums.RollbackCondition;
import com.paypulse.research.rollback.model.enums.TriggerAuthority;
import com.paypulse.research.rollback.service.RollbackGovernanceService;
import org.bouncycastle.util.encoders.Hex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TamperedAttestationRejectionTest {

    @Autowired
    private RollbackGovernanceService governanceService;

    @Autowired
    private Ed25519AttestationVerifier attestationVerifier;

    @Test
    @DisplayName("Verify tampered payload byte causes cryptographic failure and raises InvalidAttestationSignatureException")
    public void testTamperedPayloadByteRejected() {
        var keyPair = attestationVerifier.generateKeyPair();
        byte[] originalPayload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-ORDER-991:AMOUNT=50000".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), originalPayload);

        // Tamper 1 byte in payload (e.g. change 50000 to 90000)
        byte[] tamperedPayload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-ORDER-991:AMOUNT=90000".getBytes(StandardCharsets.UTF_8);

        long paymentTime = Instant.now().toEpochMilli() - (60 * 1000L);

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-TAMPER-PAYLOAD-001")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(tamperedPayload))
                .attestationSignatureHex(signatureHex) // Signature was over originalPayload!
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("90000.00"))
                .debtorAccount("ACC-TAMPER-BUYER")
                .creditorAccount("ACC-TAMPER-SELLER")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        InvalidAttestationSignatureException ex = assertThrows(
                InvalidAttestationSignatureException.class,
                () -> governanceService.evaluateAndExecuteRollback(request, "CORR-TAMPER-PAYLOAD")
        );

        assertTrue(ex.getMessage().contains("Cryptographic Ed25519 signature verification failed"));
    }

    @Test
    @DisplayName("Verify corrupted signature string is rejected with InvalidAttestationSignatureException")
    public void testCorruptedSignatureRejected() {
        var keyPair = attestationVerifier.generateKeyPair();
        byte[] payload = "ATTESTATION:NON_DELIVERY:TX_ID=TX-ORDER-992".getBytes(StandardCharsets.UTF_8);
        String signatureHex = attestationVerifier.sign(keyPair.privateKeyHex(), payload);

        // Corrupt signature by flipping last 2 hex characters
        String corruptedSig = signatureHex.substring(0, signatureHex.length() - 2) + "00";

        long paymentTime = Instant.now().toEpochMilli() - (60 * 1000L);

        RollbackSubmissionRequest request = RollbackSubmissionRequest.builder()
                .idempotencyKey("IDEM-TAMPER-SIG-002")
                .triggerAuthority(TriggerAuthority.CLIENT)
                .conditionCode(RollbackCondition.NON_DELIVERY)
                .evidenceType(EvidenceStandard.SIGNED_ATTESTATION)
                .attestationPayloadHex(Hex.toHexString(payload))
                .attestationSignatureHex(corruptedSig)
                .authorityPublicKeyHex(keyPair.publicKeyHex())
                .amountUsd(new BigDecimal("50000.00"))
                .debtorAccount("ACC-TAMPER-BUYER")
                .creditorAccount("ACC-TAMPER-SELLER")
                .paymentTimestampEpochMs(paymentTime)
                .build();

        assertThrows(
                InvalidAttestationSignatureException.class,
                () -> governanceService.evaluateAndExecuteRollback(request, "CORR-CORRUPTED-SIG")
        );
    }
}
