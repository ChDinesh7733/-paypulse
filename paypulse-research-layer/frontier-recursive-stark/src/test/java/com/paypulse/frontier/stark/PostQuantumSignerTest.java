package com.paypulse.frontier.stark;

import com.paypulse.frontier.stark.crypto.PostQuantumSigner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NIST FIPS 204 ML-DSA-65 Post-Quantum Cryptographic Signer Tests")
class PostQuantumSignerTest {

    private final PostQuantumSigner signer = new PostQuantumSigner();

    @Test
    @DisplayName("Should generate valid ML-DSA-65 keypair, sign payload, and verify successfully")
    void shouldGenerateSignAndVerify() {
        PostQuantumSigner.PqcKeyPair keyPair = signer.generateKeyPair();
        assertNotNull(keyPair);
        assertNotNull(keyPair.getPublicKeyHex());
        assertNotNull(keyPair.getPrivateKeyHex());
        assertTrue(keyPair.getPublicKeySizeBytes() > 1000, "ML-DSA-65 public key size must be ~1952 bytes");

        byte[] payload = "CANONICAL_BLOCK_STARK_ROOT_HASH_2026".getBytes(StandardCharsets.UTF_8);
        String signatureHex = signer.sign(keyPair.getPrivateKeyHex(), payload);
        assertNotNull(signatureHex);
        assertFalse(signatureHex.isEmpty());

        boolean verified = signer.verify(keyPair.getPublicKeyHex(), payload, signatureHex);
        assertTrue(verified, "Valid ML-DSA-65 signature must verify against matching public key");
    }

    @Test
    @DisplayName("Should reject tampered payload or mismatched public key")
    void shouldRejectTamperedPayload() {
        PostQuantumSigner.PqcKeyPair keyPair = signer.generateKeyPair();
        byte[] payload = "ORIGINAL_AUTHENTIC_PAYLOAD".getBytes(StandardCharsets.UTF_8);
        String signatureHex = signer.sign(keyPair.getPrivateKeyHex(), payload);

        byte[] tamperedPayload = "TAMPERED_FRAUDULENT_PAYLOAD".getBytes(StandardCharsets.UTF_8);
        boolean tamperedVerified = signer.verify(keyPair.getPublicKeyHex(), tamperedPayload, signatureHex);
        assertFalse(tamperedVerified, "Tampered payload must fail verification");

        PostQuantumSigner.PqcKeyPair otherKeyPair = signer.generateKeyPair();
        boolean wrongKeyVerified = signer.verify(otherKeyPair.getPublicKeyHex(), payload, signatureHex);
        assertFalse(wrongKeyVerified, "Mismatched public key must fail verification");
    }
}
