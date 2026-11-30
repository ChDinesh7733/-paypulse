package com.paypulse.research.trust.crypto;

import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Supervisor Balance-Band Commitment & Range Verifier.
 * 
 * [CLASSIFICATION: SCALED-DOWN CRYPTOGRAPHIC MECHANISM]
 * 
 * REAL PART:
 * 1. Cryptographic binding: Computes salted commitment H(balance || ":" || blindingFactor)
 *    ensuring the participant cannot open the commitment to an arbitrary balance.
 * 2. Range validation: Mathematically checks that bandLowerUsd <= balance <= bandUpperUsd.
 * 
 * GAP TO PRODUCTION:
 * In a full production zero-knowledge deployment (e.g., Bulletproofs or zk-SNARK Groth16),
 * the participant would send a zk-proof that their committed balance c = g^v * h^r satisfies
 * v in [L, U] WITHOUT revealing the plaintext balance 'v' to the supervisor at all.
 * Here, the balance is opened to the supervisory endpoint along with the blinding factor
 * so the supervisor validates both the cryptographic commitment and the range constraint.
 */
@Component
public class CommitmentRangeVerifier {

    /**
     * Compute salted SHA-256 commitment of balance.
     */
    public String computeCommitment(BigDecimal balance, String blindingFactorHex) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String payload = balance.stripTrailingZeros().toPlainString() + ":" + blindingFactorHex.toLowerCase();
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return Hex.toHexString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Verify commitment binding and range constraint.
     */
    public boolean verifyCommitmentAndRange(
            String expectedCommitmentHash,
            BigDecimal balance,
            String blindingFactorHex,
            BigDecimal bandLowerUsd,
            BigDecimal bandUpperUsd
    ) {
        if (expectedCommitmentHash == null || balance == null || blindingFactorHex == null ||
                bandLowerUsd == null || bandUpperUsd == null) {
            return false;
        }

        // 1. Verify cryptographic binding
        String computedCommitment = computeCommitment(balance, blindingFactorHex);
        if (!computedCommitment.equalsIgnoreCase(expectedCommitmentHash)) {
            return false;
        }

        // 2. Verify range bounds: bandLowerUsd <= balance <= bandUpperUsd
        boolean aboveLower = balance.compareTo(bandLowerUsd) >= 0;
        boolean belowUpper = balance.compareTo(bandUpperUsd) <= 0;

        return aboveLower && belowUpper;
    }
}
