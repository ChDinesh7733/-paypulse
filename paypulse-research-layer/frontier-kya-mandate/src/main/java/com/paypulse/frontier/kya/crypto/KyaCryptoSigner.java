package com.paypulse.frontier.kya.crypto;

import com.paypulse.frontier.kya.model.AgentIdentity;
import com.paypulse.frontier.kya.model.AgentType;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ed25519 cryptographic signing and verification engine for KYA principals and agents.
 * Evaluates digital signatures across multi-hop delegation chains.
 */
@Slf4j
@Component
public class KyaCryptoSigner {

    private final Map<String, KeyPair> localKeyStore = new ConcurrentHashMap<>();
    private final Map<String, PublicKey> registeredPublicKeys = new ConcurrentHashMap<>();

    @PostConstruct
    public void initCanonicalActors() {
        // Register human principal Alice and canonical AI agents
        registerActor("principal_alice", AgentType.HUMAN_PRINCIPAL, "Alice Capital Owner");
        registerActor("agent_alpha_treasury", AgentType.AUTONOMOUS_TREASURY_AGENT, "Treasury Sweeper Bot");
        registerActor("agent_beta_payout", AgentType.MICRO_PAYOUT_WORKER, "Disbursement Worker Bot");
        registerActor("agent_gamma_router", AgentType.SUB_ROUTING_AGENT, "Micro Routing Sub-Bot");
        log.info("Initialized Ed25519 identities for canonical KYA actors.");
    }

    public AgentIdentity registerActor(String actorId, AgentType type, String description) {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
            KeyPair kp = kpg.generateKeyPair();
            localKeyStore.put(actorId, kp);
            registeredPublicKeys.put(actorId, kp.getPublic());

            String pubKeyBase64 = Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
            return AgentIdentity.builder()
                    .agentId(actorId)
                    .agentType(type)
                    .publicKeyBase64(pubKeyBase64)
                    .humanOwnerId(type == AgentType.HUMAN_PRINCIPAL ? actorId : "principal_alice")
                    .description(description)
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Ed25519 key pair for actor: " + actorId, e);
        }
    }

    public String sign(String actorId, String payload) {
        KeyPair kp = localKeyStore.get(actorId);
        if (kp == null) {
            throw new IllegalArgumentException("Private key not found for actor: " + actorId);
        }
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(kp.getPrivate());
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(sig.sign());
        } catch (Exception e) {
            throw new RuntimeException("Signing error for actor: " + actorId, e);
        }
    }

    public boolean verify(String actorId, String payload, String signatureBase64) {
        if (signatureBase64 == null || payload == null) return false;
        PublicKey pubKey = registeredPublicKeys.get(actorId);
        if (pubKey == null) {
            log.warn("Public key not registered for actor: {}", actorId);
            return false;
        }
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(pubKey);
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            byte[] decodedSig = Base64.getDecoder().decode(signatureBase64);
            return sig.verify(decodedSig);
        } catch (Exception e) {
            log.warn("Ed25519 verification failed for actor {}: {}", actorId, e.getMessage());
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

    public String getPublicKeyBase64(String actorId) {
        PublicKey pk = registeredPublicKeys.get(actorId);
        return pk != null ? Base64.getEncoder().encodeToString(pk.getEncoded()) : null;
    }
}
