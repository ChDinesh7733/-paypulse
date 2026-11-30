package com.paypulse.research.atomic.crypto;

import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * Real Cryptographic Commit-Reveal Engine using SHA-256.
 *
 * Implements the Provider input commitment scheme:
 * Commitment = SHA-256(rawInput || ":" || salt)
 */
@Component
public class CommitRevealEngine {

    public String computeCommitment(String rawInput, String salt) {
        Objects.requireNonNull(rawInput, "rawInput cannot be null");
        Objects.requireNonNull(salt, "salt cannot be null");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String preimage = rawInput + ":" + salt;
            byte[] hash = digest.digest(preimage.getBytes(StandardCharsets.UTF_8));
            return Hex.toHexString(hash).toLowerCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public boolean verifyCommitment(String rawInput, String salt, String expectedCommitmentHex) {
        if (rawInput == null || salt == null || expectedCommitmentHex == null) {
            return false;
        }
        String computed = computeCommitment(rawInput, salt);
        // Constant-time comparison to prevent timing attacks
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.UTF_8),
                expectedCommitmentHex.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }
}
