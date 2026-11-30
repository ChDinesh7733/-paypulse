package com.paypulse.research.atomic;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.crypto.ProofArtifacts;
import com.paypulse.research.atomic.exception.InvalidCommitmentException;
import com.paypulse.research.atomic.model.dto.CreateEscrowRequest;
import com.paypulse.research.atomic.model.dto.EscrowResponseDto;
import com.paypulse.research.atomic.model.dto.SubmitProofRequest;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import com.paypulse.research.atomic.service.AtomicSettlementService;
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
public class InvalidCommitmentRejectionTest {

    @Autowired
    private AtomicSettlementService settlementService;

    @Autowired
    private CommitRevealEngine commitRevealEngine;

    @Autowired
    private Groth16VerificationKernel groth16Verifier;

    @Test
    @DisplayName("Verify tampered salt or altered rawInput fails commit-reveal and raises InvalidCommitmentException")
    @Transactional
    public void testTamperedSaltRejected() {
        String rawInput = "DEEP_LEARNING_INFERENCE_BATCH_33";
        String honestSalt = "11223344556677889900aabbccddeeff";
        String tamperedSalt = "11223344556677889900aabbccddeef0"; // Last character tampered
        String output = "OUTPUT_PROBABILITIES=[0.94,0.03,0.03]";
        String verifyingKeyHex = "0488abcdef0123456789abcdef0123456789abcdef0123456789abcdef012345";

        String honestCommitment = commitRevealEngine.computeCommitment(rawInput, honestSalt);

        CreateEscrowRequest createRequest = CreateEscrowRequest.builder()
                .idempotencyKey("IDEM-TAMPER-SALT-001")
                .agentAccount("AGENT-BETA-02")
                .providerAccount("PROVIDER-GPU-02")
                .amountUsd(new BigDecimal("5000.00"))
                .inputCommitment(honestCommitment)
                .verifyingKeyHex(verifyingKeyHex)
                .timeoutMs(300_000L)
                .build();

        EscrowResponseDto escrow = settlementService.createEscrow(createRequest, "CORR-TAMPER-SALT-CREATE");

        ProofArtifacts proof = groth16Verifier.generateProof(verifyingKeyHex, honestCommitment, output);

        // Submit with tampered salt
        SubmitProofRequest submitRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(tamperedSalt) // Tampered!
                .output(output)
                .proofHex(proof.toProofString())
                .build();

        InvalidCommitmentException ex = assertThrows(
                InvalidCommitmentException.class,
                () -> settlementService.submitProofAndRelease(submitRequest, "CORR-TAMPER-SALT-SUBMIT")
        );

        assertTrue(ex.getMessage().contains("commitment check failed"));

        // Escrow must remain in LOCKED status
        EscrowResponseDto stillLocked = settlementService.getEscrowById(escrow.getEscrowId());
        assertEquals(EscrowStatus.LOCKED, stillLocked.getStatus());
        assertNull(stillLocked.getReleaseTxId());
    }
}
