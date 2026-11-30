package com.paypulse.frontier.pqc.engine;

import com.paypulse.frontier.pqc.model.CompositeKeyPair;
import com.paypulse.frontier.pqc.model.CompositeSignature;
import com.paypulse.frontier.pqc.model.CryptoAlgorithmSuite;
import com.paypulse.frontier.pqc.model.PqcVerificationVerdict;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class HybridCompositeSignerEngineTest {

    private ClassicSignerEngine classicSigner;
    private PostQuantumSignerEngine pqcSigner;
    private HybridCompositeSignerEngine hybridSigner;

    private final byte[] samplePayload = "PAYMENT:FEDNOW:SENDER_JPM:RECEIVER_BOFA:50000.00:USD:REF-12345"
            .getBytes(StandardCharsets.UTF_8);

    @BeforeEach
    void setUp() {
        classicSigner = new ClassicSignerEngine();
        pqcSigner = new PostQuantumSignerEngine();
        hybridSigner = new HybridCompositeSignerEngine(classicSigner, pqcSigner);
    }

    @Test
    @DisplayName("Classical (Ed25519): Sign and verify with tamper detection")
    void testClassicSigningAndVerification() {
        ClassicSignerEngine.ClassicKeyPair pair = classicSigner.generateKeyPair();
        assertNotNull(pair.getPublicKeyHex());
        assertEquals(64, pair.getPublicKeyHex().length()); // 32 bytes in hex

        String sig = classicSigner.sign(pair.getPrivateKeyHex(), samplePayload);
        assertNotNull(sig);
        assertEquals(128, sig.length()); // 64 bytes in hex

        // Positive verification
        assertTrue(classicSigner.verify(pair.getPublicKeyHex(), samplePayload, sig));

        // Tampered payload
        byte[] tampered = "TAMPERED_PAYLOAD".getBytes(StandardCharsets.UTF_8);
        assertFalse(classicSigner.verify(pair.getPublicKeyHex(), tampered, sig));
    }

    @Test
    @DisplayName("Post-Quantum (ML-DSA-65): Sign and verify with lattice tamper detection")
    void testPostQuantumSigningAndVerification() {
        PostQuantumSignerEngine.PqcKeyPair pair = pqcSigner.generateKeyPair();
        assertNotNull(pair.getPublicKeyHex());
        assertEquals(1952, pair.getPublicKeySizeBytes());

        String sig = pqcSigner.sign(pair.getPrivateKeyHex(), samplePayload);
        assertNotNull(sig);
        assertTrue(sig.length() > 6000); // ~3,293 bytes in hex (~6,586 hex chars)

        // Positive verification
        assertTrue(pqcSigner.verify(pair.getPublicKeyHex(), samplePayload, sig));

        // Tampered payload
        byte[] tampered = "TAMPERED_PAYLOAD".getBytes(StandardCharsets.UTF_8);
        assertFalse(pqcSigner.verify(pair.getPublicKeyHex(), tampered, sig));
    }

    @Test
    @DisplayName("Hybrid Composite: Generates dual keys and verifies both Ed25519 and ML-DSA-65")
    void testHybridCompositeSigningAndDualVerification() {
        CompositeKeyPair pair = hybridSigner.generateCompositeKeyPair("test_node_1", CryptoAlgorithmSuite.HYBRID_COMPOSITE);

        assertNotNull(pair.getClassicPublicKeyHex());
        assertNotNull(pair.getPqcPublicKeyHex());
        assertEquals(1984, pair.getCombinedPublicKeySizeBytes()); // 32 + 1952

        CompositeSignature signature = hybridSigner.signPayload(pair, samplePayload);
        assertNotNull(signature.getClassicSignatureHex());
        assertNotNull(signature.getPqcSignatureHex());

        PqcVerificationVerdict verdict = hybridSigner.verifyComposite(
                "REF-12345",
                pair.getClassicPublicKeyHex(),
                pair.getPqcPublicKeyHex(),
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                samplePayload,
                signature.getClassicSignatureHex(),
                signature.getPqcSignatureHex()
        );

        assertTrue(verdict.isOverallValid());
        assertTrue(verdict.isClassicSignatureValid());
        assertTrue(verdict.isPqcSignatureValid());
        assertFalse(verdict.isDowngradeDetected());
        assertNull(verdict.getRejectionReason());
        assertTrue(verdict.getVerificationLatencyMs() >= 0.0);
    }

    @Test
    @DisplayName("Hybrid Composite: Corrupting classical Ed25519 fails overall verification")
    void testHybridComposite_TamperedClassic_FailsOverallVerification() {
        CompositeKeyPair pair = hybridSigner.generateCompositeKeyPair("test_node_2", CryptoAlgorithmSuite.HYBRID_COMPOSITE);
        CompositeSignature signature = hybridSigner.signPayload(pair, samplePayload);

        // Corrupt first byte of classic signature
        String corruptedClassic = (signature.getClassicSignatureHex().startsWith("00") ? "ff" : "00")
                + signature.getClassicSignatureHex().substring(2);

        PqcVerificationVerdict verdict = hybridSigner.verifyComposite(
                "REF-12345",
                pair.getClassicPublicKeyHex(),
                pair.getPqcPublicKeyHex(),
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                samplePayload,
                corruptedClassic,
                signature.getPqcSignatureHex()
        );

        assertFalse(verdict.isOverallValid());
        assertFalse(verdict.isClassicSignatureValid());
        assertTrue(verdict.isPqcSignatureValid());
        assertNotNull(verdict.getRejectionReason());
        assertTrue(verdict.getRejectionReason().contains("Classical (Ed25519)"));
    }

    @Test
    @DisplayName("Hybrid Composite: Corrupting post-quantum ML-DSA-65 fails overall verification")
    void testHybridComposite_TamperedPqc_FailsOverallVerification() {
        CompositeKeyPair pair = hybridSigner.generateCompositeKeyPair("test_node_3", CryptoAlgorithmSuite.HYBRID_COMPOSITE);
        CompositeSignature signature = hybridSigner.signPayload(pair, samplePayload);

        // Corrupt first byte of PQC signature
        String corruptedPqc = (signature.getPqcSignatureHex().startsWith("00") ? "ff" : "00")
                + signature.getPqcSignatureHex().substring(2);

        PqcVerificationVerdict verdict = hybridSigner.verifyComposite(
                "REF-12345",
                pair.getClassicPublicKeyHex(),
                pair.getPqcPublicKeyHex(),
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                samplePayload,
                signature.getClassicSignatureHex(),
                corruptedPqc
        );

        assertFalse(verdict.isOverallValid());
        assertTrue(verdict.isClassicSignatureValid());
        assertFalse(verdict.isPqcSignatureValid());
        assertNotNull(verdict.getRejectionReason());
        assertTrue(verdict.getRejectionReason().contains("Post-Quantum (ML-DSA-65)"));
    }

    @Test
    @DisplayName("Anti-Downgrade: Presenting classical signature on hybrid corridor is intercepted")
    void testAntiDowngradeProtection_InterceptsClassicWhenHybridRequired() {
        CompositeKeyPair pair = hybridSigner.generateCompositeKeyPair("test_node_4", CryptoAlgorithmSuite.CLASSIC_ED25519);
        CompositeSignature signature = hybridSigner.signPayload(pair, samplePayload);

        // Policy requires HYBRID_COMPOSITE, but message presents CLASSIC_ED25519
        PqcVerificationVerdict verdict = hybridSigner.verifyComposite(
                "REF-DOWNGRADE-1",
                pair.getClassicPublicKeyHex(),
                null,
                CryptoAlgorithmSuite.HYBRID_COMPOSITE,
                CryptoAlgorithmSuite.CLASSIC_ED25519,
                samplePayload,
                signature.getClassicSignatureHex(),
                null
        );

        assertFalse(verdict.isOverallValid());
        assertTrue(verdict.isDowngradeDetected());
        assertNotNull(verdict.getRejectionReason());
        assertTrue(verdict.getRejectionReason().contains("Downgrade"));
    }
}
