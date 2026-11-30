package com.paypulse.research.trust;

import com.paypulse.research.trust.crypto.CommitmentRangeVerifier;
import com.paypulse.research.trust.exception.InvalidBalanceBandException;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyRequest;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyResponse;
import com.paypulse.research.trust.service.BalanceBandService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class BalanceBandRangeCheckTest {

    @Autowired
    private BalanceBandService balanceBandService;

    @Autowired
    private CommitmentRangeVerifier rangeVerifier;

    @Test
    @DisplayName("Verify supervisor balance-band range and reject out-of-bounds or forged commitments")
    @Transactional
    public void testBalanceBandVerification() {
        BigDecimal balance = new BigDecimal("2500000.00"); // $2.5M
        String blindingFactor = "a1b2c3d4e5f67890123456789abcdef0a1b2c3d4e5f67890123456789abcdef0";
        BigDecimal lowerBand = new BigDecimal("1000000.00"); // $1.0M
        BigDecimal upperBand = new BigDecimal("5000000.00"); // $5.0M

        // 1. Compute valid commitment
        String commitmentHash = rangeVerifier.computeCommitment(balance, blindingFactor);

        BalanceBandVerifyRequest validRequest = BalanceBandVerifyRequest.builder()
                .participantId("BANK-BARCLAYS-LDN")
                .commitmentHash(commitmentHash)
                .balance(balance)
                .blindingFactorHex(blindingFactor)
                .bandLowerUsd(lowerBand)
                .bandUpperUsd(upperBand)
                .build();

        // 2. In-range verification MUST succeed
        BalanceBandVerifyResponse response = balanceBandService.verifyBalanceBand(validRequest, "CORR-BAND-001");
        assertNotNull(response);
        assertTrue(response.isCommitmentValid());
        assertTrue(response.isWithinRange());
        assertEquals("SUPERVISOR_SOLVENCY_RANGE_VERIFIED", response.getProofStatus());

        // 3. Out-of-bounds balance ($7.5M > $5.0M upper band) MUST fail
        BigDecimal excessBalance = new BigDecimal("7500000.00");
        String excessCommitment = rangeVerifier.computeCommitment(excessBalance, blindingFactor);

        BalanceBandVerifyRequest outOfBoundsRequest = BalanceBandVerifyRequest.builder()
                .participantId("BANK-BARCLAYS-LDN")
                .commitmentHash(excessCommitment)
                .balance(excessBalance)
                .blindingFactorHex(blindingFactor)
                .bandLowerUsd(lowerBand)
                .bandUpperUsd(upperBand)
                .build();

        InvalidBalanceBandException exception = assertThrows(
                InvalidBalanceBandException.class,
                () -> balanceBandService.verifyBalanceBand(outOfBoundsRequest, "CORR-BAND-002")
        );
        assertTrue(exception.getMessage().contains("breaches required supervisory band"));

        // 4. Forged commitment hash MUST fail
        BalanceBandVerifyRequest forgedCommitmentRequest = BalanceBandVerifyRequest.builder()
                .participantId("BANK-BARCLAYS-LDN")
                .commitmentHash("0000000000000000000000000000000000000000000000000000000000000000")
                .balance(balance)
                .blindingFactorHex(blindingFactor)
                .bandLowerUsd(lowerBand)
                .bandUpperUsd(upperBand)
                .build();

        assertThrows(InvalidBalanceBandException.class,
                () -> balanceBandService.verifyBalanceBand(forgedCommitmentRequest, "CORR-BAND-003"));
    }
}
