package com.paypulse.frontier.pqc.engine;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.pqc.crypto.crystals.dilithium.*;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Post-Quantum Cryptographic Engine: NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3).
 * Security Level: NIST Category 3 (128-bit quantum security).
 * Public Key: 1,952 bytes, Private Key: 4,000 bytes, Signature: ~3,293 bytes.
 */
@Slf4j
@Component
public class PostQuantumSignerEngine {

    @Getter
    @AllArgsConstructor
    public static class PqcKeyPair {
        private final String publicKeyHex;
        private final String privateKeyHex;
        private final int publicKeySizeBytes;
    }

    public PqcKeyPair generateKeyPair() {
        SecureRandom random = new SecureRandom();
        DilithiumKeyPairGenerator generator = new DilithiumKeyPairGenerator();
        generator.init(new DilithiumKeyGenerationParameters(random, DilithiumParameters.dilithium3));

        AsymmetricCipherKeyPair keyPair = generator.generateKeyPair();
        DilithiumPublicKeyParameters pub = (DilithiumPublicKeyParameters) keyPair.getPublic();
        DilithiumPrivateKeyParameters priv = (DilithiumPrivateKeyParameters) keyPair.getPrivate();

        String pubHex = Hex.toHexString(pub.getEncoded());
        String privHex = Hex.toHexString(priv.getEncoded());

        log.debug("Generated ML-DSA-65 post-quantum key pair. PubKey: {} bytes", pub.getEncoded().length);
        return new PqcKeyPair(pubHex, privHex, pub.getEncoded().length);
    }

    public String sign(String privateKeyHex, byte[] message) {
        try {
            byte[] privBytes = Hex.decode(privateKeyHex);
            DilithiumPrivateKeyParameters priv = new DilithiumPrivateKeyParameters(DilithiumParameters.dilithium3, privBytes, null);

            DilithiumSigner signer = new DilithiumSigner();
            signer.init(true, priv);

            byte[] signature = signer.generateSignature(message);
            return Hex.toHexString(signature);
        } catch (Exception e) {
            log.error("ML-DSA-65 signing failed: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate ML-DSA-65 signature", e);
        }
    }

    public boolean verify(String publicKeyHex, byte[] message, String signatureHex) {
        if (publicKeyHex == null || signatureHex == null || message == null) {
            return false;
        }
        try {
            byte[] pubBytes = Hex.decode(publicKeyHex);
            byte[] sigBytes = Hex.decode(signatureHex);

            DilithiumPublicKeyParameters pub = new DilithiumPublicKeyParameters(DilithiumParameters.dilithium3, pubBytes);
            DilithiumSigner verifier = new DilithiumSigner();
            verifier.init(false, pub);

            return verifier.verifySignature(message, sigBytes);
        } catch (Exception e) {
            log.warn("ML-DSA-65 verification failed with exception: {}", e.getMessage());
            return false;
        }
    }
}
