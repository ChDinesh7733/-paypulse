package com.paypulse.research.atomic;

import com.paypulse.research.atomic.crypto.CommitRevealEngine;
import com.paypulse.research.atomic.crypto.Groth16VerificationKernel;
import com.paypulse.research.atomic.crypto.ProofArtifacts;
import com.paypulse.research.atomic.exception.InvalidProofException;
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
public class CorruptedProofRejectionTest {

    @Autowired
    private AtomicSettlementService settlementService;

    @Autowired
    private CommitRevealEngine commitRevealEngine;

    @Autowired
    private Groth16VerificationKernel groth16Verifier;

    @Test
    @DisplayName("Verify corrupted proof curve points or forged output raises InvalidProofException and preserves LOCKED status")
    @Transactional
    public void testCorruptedProofCurvePointRejected() {
        String rawInput = "CRYPTO_PORTFOLIO_ARBITRAGE_PATH_FINDING";
        String salt = "aabbccddeeff00112233445566778899";
        String honestOutput = "CYCLE=EUR-USD-GBP:PROFIT_BPS=14.5";
        String forgedOutput = "CYCLE=EUR-USD-GBP:PROFIT_BPS=999.9"; // Claiming fabricated high yield
        String verifyingKeyHex = "0488abcdef0123456789abcdef0123456789abcdef0123456789abcdef012345";

        String commitment = commitRevealEngine.computeCommitment(rawInput, salt);

        CreateEscrowRequest createRequest = CreateEscrowRequest.builder()
                .idempotencyKey("IDEM-TAMPER-PROOF-001")
                .agentAccount("AGENT-DELTA-04")
                .providerAccount("PROVIDER-GPU-04")
                .amountUsd(new BigDecimal("22000.00"))
                .inputCommitment(commitment)
                .verifyingKeyHex(verifyingKeyHex)
                .timeoutMs(400_000L)
                .build();

        EscrowResponseDto escrow = settlementService.createEscrow(createRequest, "CORR-TAMPER-PROOF-CREATE");

        // Proof was generated for honestOutput
        ProofArtifacts proof = groth16Verifier.generateProof(verifyingKeyHex, commitment, honestOutput);

        // Case 1: Submit honest proof with forged output -> algebraic constraint failure
        SubmitProofRequest forgedOutputRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(salt)
                .output(forgedOutput) // Forged!
                .proofHex(proof.toProofString())
                .build();

        InvalidProofException ex = assertThrows(
                InvalidProofException.class,
                () -> settlementService.submitProofAndRelease(forgedOutputRequest, "CORR-TAMPER-FORGED-OUT")
        );
        assertTrue(ex.getMessage().contains("Groth16 zk-SNARK proof verification failed"));

        // Case 2: Corrupt curve point C in proof
        String corruptedProofString = proof.getPointAHex() + ":" + proof.getPointBHex() + ":" +
                proof.getPointCHex().substring(0, 62) + "ff";

        SubmitProofRequest corruptedPointRequest = SubmitProofRequest.builder()
                .escrowId(escrow.getEscrowId())
                .rawInput(rawInput)
                .salt(salt)
                .output(honestOutput)
                .proofHex(corruptedProofString)
                .build();

        assertThrows(
                InvalidProofException.class,
                () -> settlementService.submitProofAndRelease(corruptedPointRequest, "CORR-TAMPER-POINT-C")
        );

        // Escrow must still remain locked
        EscrowResponseDto stillLocked = settlementService.getEscrowById(escrow.getEscrowId());
        assertEquals(EscrowStatus.LOCKED, stillLocked.getStatus());
        assertNull(stillLocked.getReleaseTxId());
    }
}
