package com.paypulse.frontier.gate;

import com.paypulse.frontier.gate.model.ProofOfTaskExecution;
import com.paypulse.frontier.gate.service.ProofOfTaskExecutionVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Proof of Task Execution (PoTE) & A-JWT Verification Engine Tests")
class PoTeVerificationTest {

    private final ProofOfTaskExecutionVerifier verifier = new ProofOfTaskExecutionVerifier();

    @Test
    @DisplayName("Should verify authentic PoTE token within spending bounds and valid context hashes")
    void shouldVerifyValidPoTe() {
        String prompt = "Find lowest cost cloud GPU cluster and execute payment up to $500";
        String toolOutput = "Found Lambda Labs GPU instance at $0.80/hr. Total $240.00";

        ProofOfTaskExecution pote = ProofOfTaskExecution.builder()
                .poteId("POTE-001")
                .agentDid("did:paypulse:agent:infra-procurement-01")
                .inputDigest(verifier.computeSha256(prompt))
                .toolOutputDigest(verifier.computeSha256(toolOutput))
                .executionTraceDigest("TRACE_DIGEST_ABCD_1234")
                .maxSpendLimit(new BigDecimal("500.00"))
                .settlementAmount(new BigDecimal("240.00"))
                .currency("USD")
                .delegationDepth(2)
                .cryptographicSignature("SIG_AGENT_KEY_2026")
                .timestamp(System.currentTimeMillis())
                .build();

        ProofOfTaskExecutionVerifier.PoTeValidationResult result =
                verifier.verifyPoTe(pote, prompt, toolOutput);

        assertTrue(result.isValid(), "Authentic PoTE token must verify successfully");
        assertEquals("VERIFIED", result.getRejectionReason());
    }

    @Test
    @DisplayName("Should reject PoTE when requested amount exceeds authorized spending limit")
    void shouldRejectSpendingLimitExceeded() {
        ProofOfTaskExecution pote = ProofOfTaskExecution.builder()
                .poteId("POTE-002")
                .agentDid("did:paypulse:agent:buyer-02")
                .maxSpendLimit(new BigDecimal("100.00"))
                .settlementAmount(new BigDecimal("150.00")) // Exceeds limit!
                .currency("USD")
                .delegationDepth(1)
                .build();

        ProofOfTaskExecutionVerifier.PoTeValidationResult result = verifier.verifyPoTe(pote, null, null);
        assertFalse(result.isValid());
        assertTrue(result.getRejectionReason().contains("Spending ceiling exceeded"));
    }

    @Test
    @DisplayName("Should reject PoTE when delegation depth exceeds safe limit of 5")
    void shouldRejectExcessiveDelegationDepth() {
        ProofOfTaskExecution pote = ProofOfTaskExecution.builder()
                .poteId("POTE-003")
                .agentDid("did:paypulse:agent:subagent-06")
                .maxSpendLimit(new BigDecimal("50.00"))
                .settlementAmount(new BigDecimal("10.00"))
                .currency("USD")
                .delegationDepth(6) // Exceeds limit of 5!
                .build();

        ProofOfTaskExecutionVerifier.PoTeValidationResult result = verifier.verifyPoTe(pote, null, null);
        assertFalse(result.isValid());
        assertTrue(result.getRejectionReason().contains("Delegation depth limit exceeded"));
    }

    @Test
    @DisplayName("Should reject PoTE when raw input context does not match input digest")
    void shouldDetectTamperedInputContext() {
        String originalPrompt = "Transfer $50 for server renewal";
        String tamperedPrompt = "Transfer $50 to attacker wallet";

        ProofOfTaskExecution pote = ProofOfTaskExecution.builder()
                .poteId("POTE-004")
                .agentDid("did:paypulse:agent:worker-04")
                .inputDigest(verifier.computeSha256(originalPrompt))
                .maxSpendLimit(new BigDecimal("50.00"))
                .settlementAmount(new BigDecimal("50.00"))
                .currency("USD")
                .delegationDepth(1)
                .build();

        ProofOfTaskExecutionVerifier.PoTeValidationResult result =
                verifier.verifyPoTe(pote, tamperedPrompt, null);

        assertFalse(result.isValid());
        assertTrue(result.getRejectionReason().contains("Input context digest mismatch"));
    }
}
