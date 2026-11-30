package com.paypulse.research.rollback.crypto;

import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Real Cryptographic Ed25519 Attestation & Execution Trace Verifier.
 * 
 * Verifies that the dispute attestation payload was digitally signed by an authorized
 * trigger authority (e.g., Client, Counterparty, or Escrow Oracle) before governance evaluation.
 */
@Component
public class Ed25519AttestationVerifier {

    private final SecureRandom secureRandom = new SecureRandom();

    public boolean verifySignature(String publicKeyHex, byte[] payloadBytes, String signatureHex) {
        try {
            byte[] pubKeyBytes = Hex.decode(publicKeyHex);
            byte[] sigBytes = Hex.decode(signatureHex);

            if (pubKeyBytes.length != 32 || sigBytes.length != 64) {
                return false;
            }

            Ed25519PublicKeyParameters pubKeyParams = new Ed25519PublicKeyParameters(pubKeyBytes, 0);
            Ed25519Signer signer = new Ed25519Signer();
            signer.init(false, pubKeyParams);
            signer.update(payloadBytes, 0, payloadBytes.length);
            return signer.verifySignature(sigBytes);
        } catch (Exception e) {
            return false;
        }
    }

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

    public String sign(String privateKeyHex, byte[] payloadBytes) {
        byte[] privBytes = Hex.decode(privateKeyHex);
        Ed25519PrivateKeyParameters privParams = new Ed25519PrivateKeyParameters(privBytes, 0);
        Ed25519Signer signer = new Ed25519Signer();
        signer.init(true, privParams);
        signer.update(payloadBytes, 0, payloadBytes.length);
        byte[] signature = signer.generateSignature();
        return Hex.toHexString(signature);
    }

    public record KeyPairResult(String publicKeyHex, String privateKeyHex) {}
}
