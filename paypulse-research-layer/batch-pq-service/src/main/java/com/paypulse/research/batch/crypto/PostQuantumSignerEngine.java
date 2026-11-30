package com.paypulse.research.batch.crypto;

import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.pqc.crypto.crystals.dilithium.*;
import org.bouncycastle.util.encoders.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Real Post-Quantum Cryptographic Engine: NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3).
 *
 * Implements lattice-based digital signatures resistant to both classical computers
 * and quantum cryptanalysis (Shor's and Grover's algorithms).
 *
 * PARAMETERS:
 * - Security Level: NIST Category 3 (128 bits post-quantum security)
 * - Public Key Size: 1,952 bytes
 * - Private Key Size: 4,000 bytes
 * - Signature Size: 3,293 bytes (~3.3 KB)
 */
@Component
public class PostQuantumSignerEngine {

    private static final Logger log = LoggerFactory.getLogger(PostQuantumSignerEngine.class);
    public static final String ALGORITHM_NAME = "ML_DSA_65_FIPS_204";

    public PqKeyPair generateKeyPair() {
        SecureRandom random = new SecureRandom();
        DilithiumKeyPairGenerator generator = new DilithiumKeyPairGenerator();
        generator.init(new DilithiumKeyGenerationParameters(random, DilithiumParameters.dilithium3));

        AsymmetricCipherKeyPair keyPair = generator.generateKeyPair();
        DilithiumPublicKeyParameters pub = (DilithiumPublicKeyParameters) keyPair.getPublic();
        DilithiumPrivateKeyParameters priv = (DilithiumPrivateKeyParameters) keyPair.getPrivate();

        String pubHex = Hex.toHexString(pub.getEncoded());
        String privHex = Hex.toHexString(priv.getEncoded());

        log.info("[ML_DSA_65_KEYGEN] Generated post-quantum keypair. PubKey length: {} bytes, PrivKey length: {} bytes",
                pub.getEncoded().length, priv.getEncoded().length);

        return new PqKeyPair(pubHex, privHex, pub.getEncoded().length);
    }

    public String sign(String privateKeyHex, byte[] message) {
        try {
            byte[] privBytes = Hex.decode(privateKeyHex);
            DilithiumPrivateKeyParameters priv = new DilithiumPrivateKeyParameters(DilithiumParameters.dilithium3, privBytes, null);

            DilithiumSigner signer = new DilithiumSigner();
            signer.init(true, priv);

            byte[] signature = signer.generateSignature(message);
            log.info("[ML_DSA_65_SIGN] Signed message of {} bytes. PQ signature length: {} bytes",
                    message.length, signature.length);

            return Hex.toHexString(signature);
        } catch (Exception e) {
            log.error("[ML_DSA_65_SIGN_FAILED] Post-quantum signing failed: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate ML-DSA-65 post-quantum signature", e);
        }
    }

    public boolean verifySignature(String publicKeyHex, byte[] message, String signatureHex) {
        try {
            byte[] pubBytes = Hex.decode(publicKeyHex);
            byte[] sigBytes = Hex.decode(signatureHex);

            DilithiumPublicKeyParameters pub = new DilithiumPublicKeyParameters(DilithiumParameters.dilithium3, pubBytes);

            DilithiumSigner verifier = new DilithiumSigner();
            verifier.init(false, pub);

            boolean isValid = verifier.verifySignature(message, sigBytes);
            if (isValid) {
                log.info("[ML_DSA_65_VERIFY_SUCCESS] Post-quantum signature valid over {} bytes payload", message.length);
            } else {
                log.warn("[ML_DSA_65_VERIFY_FAILED] Signature invalid over payload");
            }
            return isValid;
        } catch (Exception e) {
            log.warn("[ML_DSA_65_VERIFY_ERROR] Post-quantum verification error: {}", e.getMessage());
            return false;
        }
    }

    public record PqKeyPair(String publicKeyHex, String privateKeyHex, int publicKeyBytes) {}
}
