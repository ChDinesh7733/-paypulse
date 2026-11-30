package com.paypulse.research.trust;

import com.paypulse.research.trust.crypto.Ed25519AuthorityVerifier;
import com.paypulse.research.trust.exception.InvalidSpendingAuthorityException;
import com.paypulse.research.trust.exception.SpendingLimitExceededException;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyRequest;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyResponse;
import com.paypulse.research.trust.model.entity.SpendingAuthorityKeyEntity;
import com.paypulse.research.trust.repository.SpendingAuthorityKeyRepository;
import com.paypulse.research.trust.service.SpendingAuthorityService;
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
public class SpendingAuthorityCryptoTest {

    @Autowired
    private SpendingAuthorityService authorityService;

    @Autowired
    private SpendingAuthorityKeyRepository keyRepository;

    @Autowired
    private Ed25519AuthorityVerifier ed25519Verifier;

    @Test
    @DisplayName("Verify real Ed25519 spending authority signature and reject tampered payload or limit breaches")
    @Transactional
    public void testSpendingAuthorityVerification() {
        // 1. Generate real Ed25519 keypair
        Ed25519AuthorityVerifier.KeyPairResult keyPair = ed25519Verifier.generateKeyPair();
        String authorityId = "AUTH-PROV-TEST-99";

        SpendingAuthorityKeyEntity keyEntity = SpendingAuthorityKeyEntity.builder()
                .authorityId(authorityId)
                .algorithm("ED25519")
                .publicKeyHex(keyPair.publicKeyHex())
                .maxSingleTxLimitUsd(new BigDecimal("1000000.00")) // $1M limit
                .validUntilEpochMs(Instant.now().toEpochMilli() + 3600000L) // +1 hr
                .isRevoked(false)
                .build();
        keyRepository.save(keyEntity);

        // 2. Sign an authorized disbursement message
        byte[] payload = "DISBURSE:ACCOUNT=INST-JPM-01:AMOUNT=250000.00:CURR=USD:NONCE=889911".getBytes(StandardCharsets.UTF_8);
        String signatureHex = ed25519Verifier.sign(keyPair.privateKeyHex(), payload);

        SpendingAuthorityVerifyRequest validRequest = SpendingAuthorityVerifyRequest.builder()
                .authorityId(authorityId)
                .payloadBytesHex(Hex.toHexString(payload))
                .signatureHex(signatureHex)
                .amountUsd(new BigDecimal("250000.00"))
                .build();

        // 3. Valid signature & within limit MUST succeed
        SpendingAuthorityVerifyResponse response = authorityService.verifyAuthoritySignature(validRequest, "CORR-AUTH-001");
        assertNotNull(response);
        assertTrue(response.isSignatureValid());
        assertTrue(response.isAuthorizedWithinLimit());
        assertEquals("AUTHORIZATION_PROVEN_CRYPTOGRAPHICALLY", response.getVerificationStatus());

        // 4. Tamper with message (attacker alters destination account or amount)
        byte[] tamperedPayload = "DISBURSE:ACCOUNT=ATTACKER-EVIL:AMOUNT=250000.00:CURR=USD:NONCE=889911".getBytes(StandardCharsets.UTF_8);
        SpendingAuthorityVerifyRequest tamperedRequest = SpendingAuthorityVerifyRequest.builder()
                .authorityId(authorityId)
                .payloadBytesHex(Hex.toHexString(tamperedPayload))
                .signatureHex(signatureHex)
                .amountUsd(new BigDecimal("250000.00"))
                .build();

        assertThrows(InvalidSpendingAuthorityException.class,
                () -> authorityService.verifyAuthoritySignature(tamperedRequest, "CORR-AUTH-002"));

        // 5. Amount exceeding maximum limit ($2.5M requested vs $1.0M limit) MUST throw SpendingLimitExceededException
        SpendingAuthorityVerifyRequest limitBreachRequest = SpendingAuthorityVerifyRequest.builder()
                .authorityId(authorityId)
                .payloadBytesHex(Hex.toHexString(payload))
                .signatureHex(signatureHex)
                .amountUsd(new BigDecimal("2500000.00"))
                .build();

        assertThrows(SpendingLimitExceededException.class,
                () -> authorityService.verifyAuthoritySignature(limitBreachRequest, "CORR-AUTH-003"));
    }
}
