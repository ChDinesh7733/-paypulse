package com.paypulse.research.trust.crypto;

import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Real Cryptographic Nullifier Engine.
 * Implements deterministic nullifier derivation:
 * N = SHA-256(secretKeyBytes || commitmentHashBytes || nonceBytes)
 * 
 * In privacy and zero-knowledge architectures (e.g., Zcash, Tornado Cash),
 * a nullifier is published when spending a commitment. Since nullifiers are unique
 * and deterministically derived from a secret, recording spent nullifiers in a
 * set/database prevents double-spending without revealing the underlying account or commitment.
 */
@Component
public class NullifierEngine {

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Compute nullifier from secret, commitment, and nonce.
     */
    public String deriveNullifier(byte[] secretKey, byte[] commitmentHash, byte[] nonce) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(secretKey);
            digest.update(commitmentHash);
            digest.update(nonce);
            return Hex.toHexString(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 message digest not available", e);
        }
    }

    /**
     * Convenience method to derive nullifier from string/hex inputs.
     */
    public String deriveNullifier(String secretKeyHex, String commitmentHashHex, String nonceHex) {
        byte[] secret = Hex.decode(secretKeyHex);
        byte[] commitment = Hex.decode(commitmentHashHex);
        byte[] nonce = Hex.decode(nonceHex);
        return deriveNullifier(secret, commitment, nonce);
    }

    /**
     * Validate whether a string is a valid 64-character lowercase/uppercase hex string.
     */
    public boolean isValidNullifierFormat(String nullifierHash) {
        if (nullifierHash == null || nullifierHash.length() != 64) {
            return false;
        }
        for (int i = 0; i < 64; i++) {
            char c = nullifierHash.charAt(i);
            boolean isHex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!isHex) {
                return false;
            }
        }
        return true;
    }

    /**
     * Generate random 32-byte secret / nonce in hex format for test harness.
     */
    public String generateRandomBytesHex(int numBytes) {
        byte[] bytes = new byte[numBytes];
        secureRandom.nextBytes(bytes);
        return Hex.toHexString(bytes);
    }
}
