package com.paypulse.frontier.pqc.engine;

import com.paypulse.frontier.pqc.model.CompositeKeyPair;
import com.paypulse.frontier.pqc.model.CompositeSignature;
import com.paypulse.frontier.pqc.model.CryptoAlgorithmSuite;
import com.paypulse.frontier.pqc.model.PqcVerificationVerdict;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.util.encoders.Hex;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;

/**
 * Composite Cryptographic Engine uniting Classical (Ed25519) and Post-Quantum (ML-DSA-65) signatures.
 * Enforces dual-verification and anti-downgrade policies.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HybridCompositeSignerEngine {

    private final ClassicSignerEngine classicSigner;
    private final PostQuantumSignerEngine pqcSigner;

    public CompositeKeyPair generateCompositeKeyPair(String participantId, CryptoAlgorithmSuite suite) {
        CompositeKeyPair.CompositeKeyPairBuilder builder = CompositeKeyPair.builder()
                .participantId(participantId)
                .suite(suite);

        int totalBytes = 0;

        if (suite.isClassicProtected()) {
            ClassicSignerEngine.ClassicKeyPair classicPair = classicSigner.generateKeyPair();
            builder.classicPublicKeyHex(classicPair.getPublicKeyHex())
                    .classicPrivateKeyHex(classicPair.getPrivateKeyHex());
            totalBytes += 32;
        }

        if (suite.isPqcProtected()) {
            PostQuantumSignerEngine.PqcKeyPair pqcPair = pqcSigner.generateKeyPair();
            builder.pqcPublicKeyHex(pqcPair.getPublicKeyHex())
                    .pqcPrivateKeyHex(pqcPair.getPrivateKeyHex());
            totalBytes += pqcPair.getPublicKeySizeBytes();
        }

        builder.combinedPublicKeySizeBytes(totalBytes);
        return builder.build();
    }

    public CompositeSignature signPayload(CompositeKeyPair keyPair, byte[] payload) {
        String payloadSha256 = sha256Hex(payload);
        CryptoAlgorithmSuite suite = keyPair.getSuite();

        String classicSig = null;
        String pqcSig = null;
        int wireBytes = 0;

        if (suite.isClassicProtected()) {
            classicSig = classicSigner.sign(keyPair.getClassicPrivateKeyHex(), payload);
            wireBytes += 64;
        }

        if (suite.isPqcProtected()) {
            pqcSig = pqcSigner.sign(keyPair.getPqcPrivateKeyHex(), payload);
            wireBytes += (pqcSig.length() / 2); // Hex string to byte count
        }

        return CompositeSignature.builder()
                .suite(suite)
                .classicSignatureHex(classicSig)
                .pqcSignatureHex(pqcSig)
                .payloadSha256(payloadSha256)
                .wireSignatureSizeBytes(wireBytes)
                .signedAt(Instant.now())
                .build();
    }

    public PqcVerificationVerdict verifyComposite(
            String paymentReference,
            String classicPubHex,
            String pqcPubHex,
            CryptoAlgorithmSuite policyEnforcedSuite,
            CryptoAlgorithmSuite messageSuite,
            byte[] payload,
            String classicSigHex,
            String pqcSigHex
    ) {
        long start = System.nanoTime();

        // 1. Anti-Downgrade Check: If corridor policy enforces HYBRID or PQC, rejecting pure CLASSIC messages
        boolean downgradeDetected = false;
        if (policyEnforcedSuite == CryptoAlgorithmSuite.HYBRID_COMPOSITE && messageSuite == CryptoAlgorithmSuite.CLASSIC_ED25519) {
            downgradeDetected = true;
        } else if (policyEnforcedSuite == CryptoAlgorithmSuite.POST_QUANTUM_STRICT && messageSuite != CryptoAlgorithmSuite.POST_QUANTUM_STRICT) {
            downgradeDetected = true;
        }

        boolean classicValid = false;
        boolean pqcValid = false;

        // 2. Classical Signature Check
        if (messageSuite.isClassicProtected()) {
            classicValid = classicSigner.verify(classicPubHex, payload, classicSigHex);
        } else {
            classicValid = true; // Not required by suite
        }

        // 3. Post-Quantum Signature Check
        if (messageSuite.isPqcProtected()) {
            pqcValid = pqcSigner.verify(pqcPubHex, payload, pqcSigHex);
        } else {
            pqcValid = true; // Not required by suite
        }

        boolean overallValid = !downgradeDetected && classicValid && pqcValid;

        String rejectionReason = null;
        if (downgradeDetected) {
            rejectionReason = "Cryptographic Downgrade Attack Intercepted: Corridor enforces ["
                    + policyEnforcedSuite + "] but presented signature was [" + messageSuite + "]";
        } else if (!classicValid && !pqcValid) {
            rejectionReason = "Both Classical (Ed25519) and Post-Quantum (ML-DSA-65) signatures failed verification";
        } else if (!classicValid) {
            rejectionReason = "Classical (Ed25519) signature failed verification";
        } else if (!pqcValid) {
            rejectionReason = "Post-Quantum (ML-DSA-65) signature failed verification";
        }

        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        return PqcVerificationVerdict.builder()
                .paymentReference(paymentReference)
                .requestedSuite(messageSuite)
                .classicSignatureValid(classicValid)
                .pqcSignatureValid(pqcValid)
                .overallValid(overallValid)
                .downgradeDetected(downgradeDetected)
                .rejectionReason(rejectionReason)
                .verificationLatencyMs(elapsedMs)
                .verifiedAt(Instant.now())
                .build();
    }

    private String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Hex.toHexString(digest.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
