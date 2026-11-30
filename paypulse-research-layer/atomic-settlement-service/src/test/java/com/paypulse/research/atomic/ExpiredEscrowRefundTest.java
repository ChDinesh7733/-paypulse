package com.paypulse.research.atomic;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.crypto.ProofArtifacts;
import com.paypulse.research.atomic.exception.EscrowExpiredException;
import com.paypulse.research.atomic.model.dto.*;
import com.paypulse.research.atomic.model.entity.ProofEscrowEntity;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import com.paypulse.research.atomic.model.enums.SettlementType;
import com.paypulse.research.atomic.repository.EscrowSettlementReceiptRepository;
import com.paypulse.research.atomic.repository.ProofEscrowRepository;
import com.paypulse.research.atomic.service.AtomicSettlementService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class ExpiredEscrowRefundTest {

    @Autowired
    private AtomicSettlementService settlementService;

    @Autowired
    private ProofEscrowRepository escrowRepository;

    @Autowired
    private EscrowSettlementReceiptRepository receiptRepository;

    @Autowired
    private CommitRevealEngine commitRevealEngine;

    @Autowired
    private Groth16VerificationKernel groth16Verifier;

    @Test
    @DisplayName("Verify expired escrow rejects late proof submission and refunds agent with timelock settlement receipt")
    @Transactional
    public void testExpiredEscrowRejectionAndRefund() {
        String rawInput = "FINANCIAL_SENTIMENT_ANALYSIS_LARGE_CORPUS";
        String salt = "fedcba9876543210fedcba9876543210";
        String output = "SENTIMENT_SCORE=+0.82:CONFIDENCE=0.991";
        String verifyingKeyHex = "0488abcdef0123456789abcdef0123456789abcdef0123456789abcdef012345";

        String commitment = commitRevealEngine.computeCommitment(rawInput, salt);

        CreateEscrowRequest createRequest = CreateEscrowRequest.builder()
                .idempotencyKey("IDEM-EXPIRED-REFUND-001")
                .agentAccount("AGENT-OMEGA-05")
                .providerAccount("PROVIDER-GPU-05")
                .amountUsd(new BigDecimal("8000.00"))
                .inputCommitment(commitment)
                .verifyingKeyHex(verifyingKeyHex)
                .timeoutMs(100_000L)
                .build();

        EscrowResponseDto escrow = settlementService.createEscrow(createRequest, "CORR-EXPIRED-CREATE");

        // Manually adjust expiry to 5 minutes in the past
        ProofEscrowEntity entity = escrowRepository.findById(escrow.getEscrowId()).orElseThrow();
        entity.setExpiryEpochMs(Instant.now().toEpochMilli() - (5 * 60 * 1000L));
        escrowRepository.save(entity);

        // 1. Attempt to submit valid proof after expiry -> must throw EscrowExpiredException
        ProofArtifacts proof = groth16Verifier.generateProof(verifyingKeyHex, commitment, output);
        SubmitProofRequest submitRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(salt)
                .output(output)
                .proofHex(proof.toProofString())
                .build();

        assertThrows(
                EscrowExpiredException.class,
                () -> settlementService.submitProofAndRelease(submitRequest, "CORR-LATE-SUBMISSION")
        );

        // 2. Trigger automated timelock refund to agent
        RefundResponseDto refund = settlementService.expireAndRefund(escrow.getEscrowId(), "CORR-TIMELOCK-REFUND");

        assertNotNull(refund);
        assertEquals(EscrowStatus.REFUNDED, refund.getStatus());
        assertEquals("AGENT-OMEGA-05", refund.getRefundedToAccount());
        assertEquals(new BigDecimal("8000.00"), refund.getRefundedAmountUsd());
        assertNotNull(refund.getRefundReceiptId());
        assertTrue(refund.getRefundReceiptId().startsWith("RCP-REFUND-"));
        assertTrue(refund.getTxReference().startsWith("TX-REFUND-"));

        // 3. Verify in database: status is REFUNDED and receipt is recorded
        ProofEscrowEntity dbEscrow = escrowRepository.findById(escrow.getEscrowId()).orElseThrow();
        assertEquals(EscrowStatus.REFUNDED, dbEscrow.getStatus());
        assertNotNull(dbEscrow.getRefundedEpochMs());

        var receipt = receiptRepository.findByEscrowId(escrow.getEscrowId());
        assertTrue(receipt.isPresent());
        assertEquals(SettlementType.REFUND_TO_AGENT, receipt.get().getSettlementType());
        assertEquals("AGENT-OMEGA-05", receipt.get().getRecipientAccount());
        assertEquals(new BigDecimal("8000.00"), receipt.get().getSettledAmountUsd());
    }
}
