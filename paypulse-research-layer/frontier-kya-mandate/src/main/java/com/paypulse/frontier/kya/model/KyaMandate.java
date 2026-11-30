package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Cryptographic mandate certificate conferring spending authority to an agent.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KyaMandate implements Serializable {

    private String mandateId;
    private String parentMandateId; // null if Root Mandate signed by human principal
    private String issuerId;        // Principal ID or Delegating Parent Agent ID
    private String subjectAgentId;  // Agent ID receiving authority
    private MandateScope scope;
    private Instant validFrom;
    private Instant expiresAt;
    private int depth;              // 0 for Root, 1 for child, etc.
    private String canonicalDigest; // SHA-256 digest of core mandate attributes
    private String issuerSignature; // Ed25519 signature by issuer

    public String computeCanonicalPayload() {
        String amountStr = "NONE";
        if (scope != null && scope.getMaxSingleAmount() != null) {
            amountStr = scope.getMaxSingleAmount().stripTrailingZeros().toPlainString();
        }
        String currencyStr = (scope != null && scope.getCurrency() != null) ? scope.getCurrency() : "UNKNOWN";
        long fromEpoch = validFrom != null ? validFrom.toEpochMilli() : 0L;
        long toEpoch = expiresAt != null ? expiresAt.toEpochMilli() : 0L;

        return String.format("%s|%s|%s|%s|%s|%s|%d|%d|%d",
                mandateId,
                parentMandateId != null ? parentMandateId : "ROOT",
                issuerId,
                subjectAgentId,
                currencyStr,
                amountStr,
                fromEpoch,
                toEpoch,
                depth
        );
    }
}
