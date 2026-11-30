package com.paypulse.research.atomic;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.crypto.ProofArtifacts;
import com.paypulse.research.atomic.model.dto.*;
import com.paypulse.research.atomic.model.entity.EscrowSettlementReceiptEntity;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import com.paypulse.research.atomic.model.enums.SettlementType;
import com.paypulse.research.atomic.repository.EscrowSettlementReceiptRepository;
import com.paypulse.research.atomic.service.AtomicSettlementService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class IdempotentProofReplayTest {

    @Autowired
    private AtomicSettlementService settlementService;

    @Autowired
    private EscrowSettlementReceiptRepository receiptRepository;

    @Autowired
    private CommitRevealEngine commitRevealEngine;

    @Autowired
    private Groth16VerificationKernel groth16Verifier;

    @Test
    @DisplayName("Verify duplicate proof submissions return cached settlement receipt with 0 duplicate provider payouts")
    @Transactional
    public void testIdempotentProofReplay() {
        String rawInput = "FED_NOW_TRANSACTION_GRAPH_ANALYSIS";
        String salt = "3344556677889900aabbccddeeff0011";
        String output = "CYCLE_FOUND=false:MAX_DEGREE=4";
        String verifyingKeyHex = "0488abcdef0123456789abcdef0123456789abcdef0123456789abcdef012345";

        String commitment = commitRevealEngine.computeCommitment(rawInput, salt);

        CreateEscrowRequest createRequest = CreateEscrowRequest.builder()
                .idempotencyKey("IDEM-REPLAY-PROOF-001")
                .agentAccount("AGENT-GAMMA-03")
                .providerAccount("PROVIDER-GPU-03")
                .amountUsd(new BigDecimal("18500.00"))
                .inputCommitment(commitment)
                .verifyingKeyHex(verifyingKeyHex)
                .timeoutMs(500_000L)
                .build();

        EscrowResponseDto escrow = settlementService.createEscrow(createRequest, "CORR-REPLAY-PROOF-CREATE");

        ProofArtifacts proof = groth16Verifier.generateProof(verifyingKeyHex, commitment, output);

        SubmitProofRequest submitRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(salt)
                .output(output)
                .proofHex(proof.toProofString())
                .build();

        // 1. First submission
        SettlementReceiptDto firstReceipt = settlementService.submitProofAndRelease(submitRequest, "CORR-FIRST-RELEASE");
        assertNotNull(firstReceipt);
        assertFalse(firstReceipt.isIdempotentReplay(), "First call must not be marked as replay");
        assertEquals(SettlementType.PAYOUT_TO_PROVIDER, firstReceipt.getSettlementType());
        assertEquals(new BigDecimal("18500.00"), firstReceipt.getSettledAmountUsd());

        // 2. Second submission with identical proof
        SettlementReceiptDto secondReceipt = settlementService.submitProofAndRelease(submitRequest, "CORR-SECOND-RELEASE");
        assertNotNull(secondReceipt);
        assertTrue(secondReceipt.isIdempotentReplay(), "Second call must be marked as replay");
        assertEquals(firstReceipt.getReceiptId(), secondReceipt.getReceiptId(), "Receipt ID must match");
        assertEquals(firstReceipt.getTxReference(), secondReceipt.getTxReference(), "Tx Reference must match");
        assertEquals(firstReceipt.getSettledAmountUsd(), secondReceipt.getSettledAmountUsd(), "Amount must match");

        // 3. Database Invariant Check: Exactly 1 receipt in DB (0 double payouts)
        List<EscrowSettlementReceiptEntity> receipts = receiptRepository.findAll().stream()
                .filter(r -> r.getEscrowId().equals(escrow.getEscrowId()))
                .toList();

        assertEquals(1, receipts.size(), "Strictly one payout receipt must exist in database for this escrow");
    }
}
