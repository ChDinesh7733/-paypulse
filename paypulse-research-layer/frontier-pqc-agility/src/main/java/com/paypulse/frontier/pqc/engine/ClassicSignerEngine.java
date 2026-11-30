package com.paypulse.frontier.pqc.engine;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Classical Cryptographic Engine: RFC 8032 Ed25519.
 * Public Key: 32 bytes, Private Key: 32 bytes, Signature: 64 bytes.
 */
@Slf4j
@Component
public class ClassicSignerEngine {

    @Getter
    @AllArgsConstructor
    public static class ClassicKeyPair {
        private final String publicKeyHex;
        private final String privateKeyHex;
    }

    public ClassicKeyPair generateKeyPair() {
        SecureRandom random = new SecureRandom();
        Ed25519KeyPairGenerator generator = new Ed25519KeyPairGenerator();
        generator.init(new Ed25519KeyGenerationParameters(random));

        AsymmetricCipherKeyPair keyPair = generator.generateKeyPair();
        Ed25519PublicKeyParameters pub = (Ed25519PublicKeyParameters) keyPair.getPublic();
        Ed25519PrivateKeyParameters priv = (Ed25519PrivateKeyParameters) keyPair.getPrivate();

        String pubHex = Hex.toHexString(pub.getEncoded());
        String privHex = Hex.toHexString(priv.getEncoded());

        log.debug("Generated Ed25519 classical key pair. PubKey: {} bytes", pub.getEncoded().length);
        return new ClassicKeyPair(pubHex, privHex);
    }

    public String sign(String privateKeyHex, byte[] message) {
        try {
            byte[] privBytes = Hex.decode(privateKeyHex);
            Ed25519PrivateKeyParameters priv = new Ed25519PrivateKeyParameters(privBytes, 0);

            Ed25519Signer signer = new Ed25519Signer();
            signer.init(true, priv);
            signer.update(message, 0, message.length);

            byte[] sigBytes = signer.generateSignature();
            return Hex.toHexString(sigBytes);
        } catch (Exception e) {
            log.error("Ed25519 signing failed: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate Ed25519 signature", e);
        }
    }

    public boolean verify(String publicKeyHex, byte[] message, String signatureHex) {
        if (publicKeyHex == null || signatureHex == null || message == null) {
            return false;
        }
        try {
            byte[] pubBytes = Hex.decode(publicKeyHex);
            byte[] sigBytes = Hex.decode(signatureHex);

            if (pubBytes.length != 32 || sigBytes.length != 64) {
                return false;
            }

            Ed25519PublicKeyParameters pub = new Ed25519PublicKeyParameters(pubBytes, 0);
            Ed25519Signer verifier = new Ed25519Signer();
            verifier.init(false, pub);
            verifier.update(message, 0, message.length);

            return verifier.verifySignature(sigBytes);
        } catch (Exception e) {
            log.warn("Ed25519 verification failed with exception: {}", e.getMessage());
            return false;
        }
    }
}
