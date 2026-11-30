package com.paypulse.frontier.gate.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentChallenge {
    private String challengeId;
    private String realm;
    private String resourceUri;
    private BigDecimal requiredAmount;
    private String currency;
    private long issuedTimestamp;
    private long expiryTimestamp;
    private String nonce;

    public boolean isExpired(long currentEpochMs) {
        return currentEpochMs > expiryTimestamp;
    }

    public String formatWwwAuthenticateHeader() {
        return String.format("Payment realm=\"%s\", challenge=\"%s\", amount=\"%s\", currency=\"%s\", nonce=\"%s\"",
                realm, challengeId, requiredAmount.toPlainString(), currency, nonce);
    }
}
