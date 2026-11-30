package com.paypulse.research.atomic;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.crypto.ProofArtifacts;
import com.paypulse.research.atomic.model.dto.CreateEscrowRequest;
import com.paypulse.research.atomic.model.dto.EscrowResponseDto;
import com.paypulse.research.atomic.model.dto.SettlementReceiptDto;
import com.paypulse.research.atomic.model.dto.SubmitProofRequest;
import com.paypulse.research.atomic.model.enums.EscrowStatus;
import com.paypulse.research.atomic.model.enums.SettlementType;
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
public class ValidProofAtomicReleaseTest {

    @Autowired
    private AtomicSettlementService settlementService;

    @Autowired
    private CommitRevealEngine commitRevealEngine;

    @Autowired
    private Groth16VerificationKernel groth16Verifier;

    @Test
    @DisplayName("Verify valid commit-reveal preimage and Groth16 zk-SNARK proof atomically releases escrow to provider")
    @Transactional
    public void testValidProofAtomicRelease() {
        String rawInput = "FINANCIAL_RISK_MONTE_CARLO_SIMULATION_N=100000";
        String salt = "9f8e7d6c5b4a3928170e1f2d3c4b5a60";
        String output = "VAR_99=1420500.00:CVAR_99=1890200.00:CONVERGENCE_EPSILON=0.0001";
        String verifyingKeyHex = "0488abcdef0123456789abcdef0123456789abcdef0123456789abcdef012345";

        // 1. Compute honest salted input commitment: H(rawInput || ":" || salt)
        String inputCommitment = commitRevealEngine.computeCommitment(rawInput, salt);

        // 2. Create Escrow (LOCKED)
        CreateEscrowRequest createRequest = CreateEscrowRequest.builder()
                .idempotencyKey("IDEM-VALID-RELEASE-001")
                .agentAccount("AGENT-QUANT-FUND-01")
                .providerAccount("PROVIDER-GPU-CLUSTER-05")
                .amountUsd(new BigDecimal("15000.00"))
                .inputCommitment(inputCommitment)
                .verifyingKeyHex(verifyingKeyHex)
                .timeoutMs(600_000L) // 10 minutes
                .build();

        EscrowResponseDto escrow = settlementService.createEscrow(createRequest, "CORR-TEST-VALID-CREATE");
        assertNotNull(escrow);
        assertEquals(EscrowStatus.LOCKED, escrow.getStatus());
        assertFalse(escrow.isIdempotentReplay());

        // 3. Provider generates valid Groth16 zk-SNARK proof over (verifyingKey, inputCommitment, output)
        ProofArtifacts proof = groth16Verifier.generateProof(verifyingKeyHex, inputCommitment, output);

        // 4. Submit Proof & Preimage to Escrow
        SubmitProofRequest submitRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(salt)
                .output(output)
                .proofHex(proof.toProofString())
                .build();

        SettlementReceiptDto receipt = settlementService.submitProofAndRelease(submitRequest, "CORR-TEST-VALID-RELEASE");

        // 5. Verify Settlement Receipt
        assertNotNull(receipt);
        assertEquals(escrow.getEscrowId(), receipt.getEscrowId());
        assertEquals(SettlementType.PAYOUT_TO_PROVIDER, receipt.getSettlementType());
        assertEquals("PROVIDER-GPU-CLUSTER-05", receipt.getRecipientAccount());
        assertEquals(new BigDecimal("15000.00"), receipt.getSettledAmountUsd());
        assertNotNull(receipt.getTxReference());
        assertTrue(receipt.getTxReference().startsWith("TX-RELEASE-"));
        assertFalse(receipt.isIdempotentReplay());

        // 6. Verify Escrow State Transition to RELEASED
        EscrowResponseDto updatedEscrow = settlementService.getEscrowById(escrow.getEscrowId());
        assertEquals(EscrowStatus.RELEASED, updatedEscrow.getStatus());
        assertNotNull(updatedEscrow.getReleasedEpochMs());
        assertEquals(receipt.getTxReference(), updatedEscrow.getReleaseTxId());
    }
}
