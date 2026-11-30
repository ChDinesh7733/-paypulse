package com.paypulse.frontier.gate.service;

import com.paypulse.frontier.gate.model.ProofOfTaskExecution;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Slf4j
@Service
public class ProofOfTaskExecutionVerifier {

    public static class PoTeValidationResult {
        private final boolean valid;
        private final String rejectionReason;

        public PoTeValidationResult(boolean valid, String rejectionReason) {
            this.valid = valid;
            this.rejectionReason = rejectionReason;
        }

        public boolean isValid() {
            return valid;
        }

        public String getRejectionReason() {
            return rejectionReason;
        }
    }

    /**
     * Verifies the authenticity and boundary constraints of a Proof of Task Execution (PoTE) token.
     */
    public PoTeValidationResult verifyPoTe(ProofOfTaskExecution pote, String rawInputContext, String rawToolOutputs) {
        if (pote == null) {
            return new PoTeValidationResult(false, "Missing PoTE token");
        }

        // 1. Enforce max spend limit bounds
        if (pote.getSettlementAmount() != null && pote.getMaxSpendLimit() != null) {
            if (pote.getSettlementAmount().compareTo(pote.getMaxSpendLimit()) > 0) {
                return new PoTeValidationResult(false, String.format(
                        "Spending ceiling exceeded: Requested %s %s exceeds authorized maximum %s %s",
                        pote.getSettlementAmount(), pote.getCurrency(), pote.getMaxSpendLimit(), pote.getCurrency()));
            }
        }

        // 2. Enforce delegation depth ceiling (max allowed depth: 5)
        if (pote.getDelegationDepth() > 5) {
            return new PoTeValidationResult(false, "Delegation depth limit exceeded (depth=" +
                    pote.getDelegationDepth() + ", maxAllowed=5)");
        }

        // 3. Verify input context hash integrity if provided
        if (rawInputContext != null && pote.getInputDigest() != null) {
            String computedInputHash = computeSha256(rawInputContext);
            if (!computedInputHash.equalsIgnoreCase(pote.getInputDigest())) {
                return new PoTeValidationResult(false, "Input context digest mismatch. Prompt tampered.");
            }
        }

        // 4. Verify tool output hash integrity if provided
        if (rawToolOutputs != null && pote.getToolOutputDigest() != null) {
            String computedToolHash = computeSha256(rawToolOutputs);
            if (!computedToolHash.equalsIgnoreCase(pote.getToolOutputDigest())) {
                return new PoTeValidationResult(false, "Tool execution output digest mismatch. Execution falsified.");
            }
        }

        log.info("[PoTE-VERIFIER] PoTE {} verified successfully for agent {}", pote.getPoteId(), pote.getAgentDid());
        return new PoTeValidationResult(true, "VERIFIED");
    }

    public String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
