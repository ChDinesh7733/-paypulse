package com.paypulse.frontier.pqc.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Result of signature verification across Classical and Post-Quantum algorithms.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PqcVerificationVerdict implements Serializable {

    private String paymentReference;
    private CryptoAlgorithmSuite requestedSuite;
    private boolean classicSignatureValid;
    private boolean pqcSignatureValid;
    private boolean overallValid;
    private boolean downgradeDetected;
    private String rejectionReason;
    private double verificationLatencyMs;
    private Instant verifiedAt;
}
