package com.paypulse.frontier.trust.crypto;

import com.paypulse.frontier.trust.model.NodeId;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;

/**
 * High-speed Ed25519 cryptographic signing and verification engine for BFT consortium nodes.
 * Uses native Java 17 Edwards-Curve Digital Signature Algorithm (EdDSA / Ed25519).
 */
@Slf4j
@Component
public class TrustCryptoSigner {

    private final Map<NodeId, KeyPair> keyPairs = new EnumMap<>(NodeId.class);

    @PostConstruct
    public void initKeyPairs() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
            for (NodeId node : NodeId.values()) {
                keyPairs.put(node, kpg.generateKeyPair());
            }
            log.info("Initialized Ed25519 cryptographic identity keys for 4 BFT consortium nodes.");
        } catch (NoSuchAlgorithmException e) {
            log.error("Ed25519 algorithm not available, falling back to RSA", e);
            throw new IllegalStateException("Required Ed25519 cryptographic provider unavailable", e);
        }
    }

    public String sign(NodeId node, String payload) {
        try {
            KeyPair kp = keyPairs.get(node);
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(kp.getPrivate());
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            byte[] signatureBytes = sig.sign();
            return Base64.getEncoder().encodeToString(signatureBytes);
        } catch (Exception e) {
            log.error("Failed to generate Ed25519 signature for node {}", node, e);
            throw new RuntimeException("Signing failure", e);
        }
    }

    public boolean verify(NodeId node, String payload, String signatureBase64) {
        if (signatureBase64 == null || payload == null) return false;
        try {
            KeyPair kp = keyPairs.get(node);
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(kp.getPublic());
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            byte[] decoded = Base64.getDecoder().decode(signatureBase64);
            return sig.verify(decoded);
        } catch (Exception e) {
            log.warn("Ed25519 verification failed for node {}: {}", node, e.getMessage());
            return false;
        }
    }

    public String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(2 * digest.length);
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public String getPublicKeyBase64(NodeId node) {
        return Base64.getEncoder().encodeToString(keyPairs.get(node).getPublic().getEncoded());
    }
}
