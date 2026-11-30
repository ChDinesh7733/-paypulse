package com.paypulse.research.trust.crypto;

import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Real Cryptographic Spending Authority Verifier using Ed25519 (RFC 8032).
 * 
 * Verifies that a transaction authorization payload was digitally signed by the
 * private key corresponding to a registered spending authority public key.
 * This provides NON-REPUDIATION and eliminates residual trust in operator identity.
 */
@Component
public class Ed25519AuthorityVerifier {

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Verifies an Ed25519 digital signature over a message using the provided public key hex.
     *
     * @param publicKeyHex 32-byte public key encoded as 64-character hex string
     * @param messageBytes The exact raw bytes of the authorization payload
     * @param signatureHex 64-byte signature encoded as 128-character hex string
     * @return true if the signature is valid; false otherwise
     */
    public boolean verifySignature(String publicKeyHex, byte[] messageBytes, String signatureHex) {
        try {
            byte[] pubKeyBytes = Hex.decode(publicKeyHex);
            byte[] sigBytes = Hex.decode(signatureHex);

            if (pubKeyBytes.length != 32 || sigBytes.length != 64) {
                return false;
            }

            Ed25519PublicKeyParameters pubKeyParams = new Ed25519PublicKeyParameters(pubKeyBytes, 0);
            Ed25519Signer signer = new Ed25519Signer();
            signer.init(false, pubKeyParams);
            signer.update(messageBytes, 0, messageBytes.length);
            return signer.verifySignature(sigBytes);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Helper for tests & demo clients to generate a new valid Ed25519 keypair.
     */
    public KeyPairResult generateKeyPair() {
        Ed25519KeyPairGenerator generator = new Ed25519KeyPairGenerator();
        generator.init(new Ed25519KeyGenerationParameters(secureRandom));
        var pair = generator.generateKeyPair();
        Ed25519PublicKeyParameters pub = (Ed25519PublicKeyParameters) pair.getPublic();
        Ed25519PrivateKeyParameters priv = (Ed25519PrivateKeyParameters) pair.getPrivate();

        return new KeyPairResult(
                Hex.toHexString(pub.getEncoded()),
                Hex.toHexString(priv.getEncoded())
        );
    }

    /**
     * Helper to sign a message using a private key (for tests and verification).
     */
    public String sign(String privateKeyHex, byte[] messageBytes) {
        byte[] privBytes = Hex.decode(privateKeyHex);
        Ed25519PrivateKeyParameters privParams = new Ed25519PrivateKeyParameters(privBytes, 0);
        Ed25519Signer signer = new Ed25519Signer();
        signer.init(true, privParams);
        signer.update(messageBytes, 0, messageBytes.length);
        byte[] signature = signer.generateSignature();
        return Hex.toHexString(signature);
    }

    public record KeyPairResult(String publicKeyHex, String privateKeyHex) {}
}
