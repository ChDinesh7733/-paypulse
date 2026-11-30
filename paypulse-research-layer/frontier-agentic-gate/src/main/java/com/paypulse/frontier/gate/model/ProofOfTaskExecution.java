package com.paypulse.frontier.gate.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProofOfTaskExecution {
    private String poteId;
    private String agentDid;               // e.g. "did:paypulse:agent:shopping-bot-99"
    private String inputDigest;            // SHA-256 hash of agent input prompt / context
    private String toolOutputDigest;       // SHA-256 hash of tool call outputs / external receipts
    private String executionTraceDigest;   // SHA-256 hash of complete step-by-step trace
    private BigDecimal maxSpendLimit;      // Max allowed authorization threshold
    private BigDecimal settlementAmount;   // Actual requested amount
    private String currency;
    private int delegationDepth;           // Depth in multi-agent delegation tree
    private String cryptographicSignature; // Signature from issuing principal or agent key
    private long timestamp;

    public String computeDigest() {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String data = String.format("%s|%s|%s|%s|%s|%s|%d|%d",
                    poteId, agentDid, inputDigest, toolOutputDigest, executionTraceDigest,
                    settlementAmount != null ? settlementAmount.toPlainString() : "0",
                    delegationDepth, timestamp);
            byte[] hash = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
