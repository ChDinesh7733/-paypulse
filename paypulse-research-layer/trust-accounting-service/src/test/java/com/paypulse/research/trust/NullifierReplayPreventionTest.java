package com.paypulse.research.trust;

import com.paypulse.research.trust.crypto.NullifierEngine;
import com.paypulse.research.trust.exception.NullifierAlreadySpentException;
import com.paypulse.research.trust.model.dto.NullifierSpendRequest;
import com.paypulse.research.trust.model.dto.NullifierSpendResponse;
import com.paypulse.research.trust.service.NullifierService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class NullifierReplayPreventionTest {

    @Autowired
    private NullifierService nullifierService;

    @Autowired
    private NullifierEngine nullifierEngine;

    @Test
    @DisplayName("Verify nullifier allows first spend and strictly rejects replay/double-spend")
    @Transactional
    public void testNullifierDoubleSpendRejection() {
        // 1. Generate real cryptographic nullifier
        byte[] secret = "user-secret-signing-key-001".getBytes(StandardCharsets.UTF_8);
        byte[] commitment = "commitment-hash-voucher-7788".getBytes(StandardCharsets.UTF_8);
        byte[] nonce = "nonce-timestamp-99112233".getBytes(StandardCharsets.UTF_8);

        String nullifier = nullifierEngine.deriveNullifier(secret, commitment, nonce);
        assertEquals(64, nullifier.length(), "Derived nullifier must be 64-character SHA-256 hex string");

        NullifierSpendRequest request = NullifierSpendRequest.builder()
                .nullifierHash(nullifier)
                .commitmentHash("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
                .spentByAccount("ACC-QUANT-AGENT-01")
                .amountUsd(new BigDecimal("150000.00"))
                .txReference("TX-SETTLE-001")
                .build();

        // 2. First spend MUST succeed
        NullifierSpendResponse response = nullifierService.verifyAndSpend(request, "CORR-TEST-001");
        assertNotNull(response);
        assertEquals("NULLIFIER_ACCEPTED_AND_SPENT", response.getStatus());
        assertEquals("CRYPTOGRAPHICALLY_VERIFIED_DOUBLE_SPEND_PREVENTED", response.getProofStatus());

        // 3. Second spend with IDENTICAL nullifier MUST throw NullifierAlreadySpentException
        NullifierAlreadySpentException exception = assertThrows(
                NullifierAlreadySpentException.class,
                () -> nullifierService.verifyAndSpend(request, "CORR-TEST-002")
        );

        assertTrue(exception.getMessage().contains("Replay attack or double-spend detected"));
        assertEquals(nullifier, exception.getNullifierHash());
    }

    @Test
    @DisplayName("Verify invalid nullifier format is rejected before DB hit")
    public void testInvalidNullifierFormat() {
        NullifierSpendRequest badRequest = NullifierSpendRequest.builder()
                .nullifierHash("short-invalid-hash")
                .commitmentHash("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
                .spentByAccount("ACC-USER-02")
                .amountUsd(new BigDecimal("500.00"))
                .txReference("TX-FAIL-001")
                .build();

        assertThrows(IllegalArgumentException.class, () -> nullifierService.verifyAndSpend(badRequest, "CORR-TEST-003"));
    }
}
