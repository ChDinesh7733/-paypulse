package com.paypulse.research.batch;

import com.paypulse.research.batch.crypto.PostQuantumSignerEngine;
import org.bouncycastle.util.encoders.Hex;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Test 1: NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3) Post-Quantum Cryptographic Engine")
class PqSignatureVerificationTest {

    private final PostQuantumSignerEngine signerEngine = new PostQuantumSignerEngine();

    @Test
    @DisplayName("Should generate valid NIST FIPS 204 ML-DSA-65 keypair, sign Merkle root, and verify signature")
    void shouldGenerateKeyPairSignAndVerifySuccessfully() {
        // 1. Key Generation
        PostQuantumSignerEngine.PqKeyPair keyPair = signerEngine.generateKeyPair();
        assertNotNull(keyPair.publicKeyHex());
        assertNotNull(keyPair.privateKeyHex());

        // NIST FIPS 204 ML-DSA-65 public key is exactly 1,952 bytes (3,904 hex characters)
        assertEquals(1952, keyPair.publicKeyBytes());
        assertEquals(3904, keyPair.publicKeyHex().length());

        // 2. Sign Merkle Root
        byte[] merkleRoot = Hex.decode("a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90");
        String signatureHex = signerEngine.sign(keyPair.privateKeyHex(), merkleRoot);

        assertNotNull(signatureHex);
        byte[] sigBytes = Hex.decode(signatureHex);
        // NIST FIPS 204 ML-DSA-65 signature is 3,309 bytes (6,618 hex characters) in BouncyCastle Dilithium3
        assertEquals(3309, sigBytes.length);
        assertEquals(6618, signatureHex.length());

        // 3. Verify Signature
        boolean valid = signerEngine.verifySignature(keyPair.publicKeyHex(), merkleRoot, signatureHex);
        assertTrue(valid, "ML-DSA-65 signature over original Merkle root must verify successfully");
    }

    @Test
    @DisplayName("Should reject signature if payload is modified by even 1 single bit")
    void shouldRejectSignatureWhenPayloadIsTampered() {
        PostQuantumSignerEngine.PqKeyPair keyPair = signerEngine.generateKeyPair();
        byte[] originalPayload = "PayPulse-Batch-Merkle-Root-2026".getBytes(StandardCharsets.UTF_8);
        String signatureHex = signerEngine.sign(keyPair.privateKeyHex(), originalPayload);

        // Tamper 1 bit in payload
        byte[] tamperedPayload = "PayPulse-Batch-Merkle-Root-2026".getBytes(StandardCharsets.UTF_8);
        tamperedPayload[0] ^= 0x01; // flip 1 bit

        boolean valid = signerEngine.verifySignature(keyPair.publicKeyHex(), tamperedPayload, signatureHex);
        assertFalse(valid, "ML-DSA-65 must strictly reject signature if payload is modified by 1 bit");
    }

    @Test
    @DisplayName("Should reject signature if signature bytes are tampered")
    void shouldRejectSignatureWhenSignatureBytesAreCorrupted() {
        PostQuantumSignerEngine.PqKeyPair keyPair = signerEngine.generateKeyPair();
        byte[] payload = "Critical-Settlement-Root-Hash".getBytes(StandardCharsets.UTF_8);
        String signatureHex = signerEngine.sign(keyPair.privateKeyHex(), payload);

        // Corrupt 1 hex char of the signature
        char originalChar = signatureHex.charAt(100);
        char corruptChar = (originalChar == 'a') ? 'b' : 'a';
        String corruptedSignature = signatureHex.substring(0, 100) + corruptChar + signatureHex.substring(101);

        boolean valid = signerEngine.verifySignature(keyPair.publicKeyHex(), payload, corruptedSignature);
        assertFalse(valid, "ML-DSA-65 must fail verification if signature bytes are tampered");
    }
}
