package com.paypulse.frontier.sce.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceEnvelope {

    private String envelopeId;
    private String gtxId;
    private String lei;                         // 20-character Legal Entity Identifier (ISO 17442)
    private String sanctionsScreenPassToken;    // Cryptographic attestation token of sanctions clearance
    private String originatorDid;               // W3C DID of originator institution
    private String beneficiaryDid;              // W3C DID of beneficiary institution
    private String pricingAttestationSignature; // Oracle attestation that pricing is within valid spread
    private AssetProfile.Jurisdiction jurisdiction;
    private long issuedEpochMs;
    private long validityWindowMs;              // Default 120,000 ms (2 minutes)
    private String envelopeDigest;              // SHA-256 integrity hash of compliance fields

    /**
     * Verifies that the compliance envelope has not expired relative to the current clock.
     */
    public boolean isWindowValid(long currentEpochMs) {
        if (validityWindowMs <= 0) {
            return false;
        }
        return (currentEpochMs >= issuedEpochMs) && (currentEpochMs <= (issuedEpochMs + validityWindowMs));
    }

    /**
     * Computes deterministic SHA-256 digest of envelope fields for cryptographic tamper detection.
     */
    public String calculateDigest() {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String payload = String.format("%s|%s|%s|%s|%s|%s|%s|%d|%d",
                    envelopeId, gtxId, lei != null ? lei : "",
                    sanctionsScreenPassToken, originatorDid, beneficiaryDid,
                    jurisdiction != null ? jurisdiction.name() : "",
                    issuedEpochMs, validityWindowMs);
            byte[] hash = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 digest algorithm unavailable", e);
        }
    }

    /**
     * Checks if the envelope's current digest matches the recorded digest.
     */
    public boolean verifyIntegrity() {
        if (envelopeDigest == null) {
            return false;
        }
        return envelopeDigest.equalsIgnoreCase(calculateDigest());
    }
}
