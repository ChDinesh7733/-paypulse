package com.paypulse.frontier.mesh.model;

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
public class InstitutionalVerifiableCredential {
    private String id;
    private String issuerDid;
    private String subjectDid;
    private String institutionName;
    private String lei;                         // 20-character Legal Entity Identifier
    private String jurisdiction;               // "RBI", "MAS", "EU", "US"
    private String bankingLicenseId;
    private boolean amlAccreditationValid;
    private long issuanceTimestamp;
    private long expirationTimestamp;
    private String proofSignature;

    public boolean isExpired(long currentEpochMs) {
        return currentEpochMs > expirationTimestamp;
    }

    public String computeDigest() {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String data = String.format("%s|%s|%s|%s|%s|%s|%b|%d|%d",
                    id, issuerDid, subjectDid, lei, jurisdiction, bankingLicenseId,
                    amlAccreditationValid, issuanceTimestamp, expirationTimestamp);
            byte[] hash = md.digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
