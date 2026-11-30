package com.paypulse.frontier.pqc.model;

/**
 * Supported cryptographic algorithm suites for Post-Quantum Agility.
 */
public enum CryptoAlgorithmSuite {

    /**
     * Legacy Baseline: Classical Ed25519 (RFC 8032)
     * Public Key: 32 bytes, Signature: 64 bytes
     * Vulnerable to Shor's algorithm on cryptanalytically relevant quantum computers (CRQC).
     */
    CLASSIC_ED25519(32, 64, false, true),

    /**
     * Hybrid Composite: Atomic Ed25519 + NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3)
     * Public Key: 1,984 bytes, Combined Signature: 3,357 bytes
     * Requires both classical and lattice-based signatures to verify successfully.
     */
    HYBRID_COMPOSITE(1984, 3357, true, true),

    /**
     * Strict Post-Quantum: NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3) only
     * Public Key: 1,952 bytes, Signature: 3,293 bytes
     * Full post-quantum lattice security (Category 3 / 128-bit quantum security).
     */
    POST_QUANTUM_STRICT(1952, 3293, true, false);

    private final int publicKeySizeBytes;
    private final int signatureSizeBytes;
    private final boolean pqcProtected;
    private final boolean classicProtected;

    CryptoAlgorithmSuite(int publicKeySizeBytes, int signatureSizeBytes, boolean pqcProtected, boolean classicProtected) {
        this.publicKeySizeBytes = publicKeySizeBytes;
        this.signatureSizeBytes = signatureSizeBytes;
        this.pqcProtected = pqcProtected;
        this.classicProtected = classicProtected;
    }

    public int getPublicKeySizeBytes() {
        return publicKeySizeBytes;
    }

    public int getSignatureSizeBytes() {
        return signatureSizeBytes;
    }

    public int getTotalWireOverheadBytes() {
        return publicKeySizeBytes + signatureSizeBytes;
    }

    public boolean isPqcProtected() {
        return pqcProtected;
    }

    public boolean isClassicProtected() {
        return classicProtected;
    }
}
