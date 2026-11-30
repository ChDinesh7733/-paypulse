package com.paypulse.frontier.sce.clip;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClipMessage {

    public enum ClipMessageType {
        INTENT_PREPARE,
        RESERVE_ATTESTATION,
        SETTLEMENT_COMMIT,
        REVERSAL_COMPENSATION
    }

    private String intentId;
    private ClipMessageType messageType;
    private String sourceLedgerId;       // e.g. "LEDGER-CANTON-JPMC"
    private String destinationLedgerId;  // e.g. "LEDGER-BESU-GOLDMAN"
    private BigDecimal amount;
    private String assetSymbol;
    private String conditionHash;        // SHA-256 pre-image commitment for atomic swap
    private long timeoutEpochMs;
    private String cryptographicAttestation; // Attestation signed by ledger sovereign node
    private long timestamp;
}
