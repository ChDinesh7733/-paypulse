package com.paypulse.payment.carbon;

import java.math.BigDecimal;
import java.util.List;

/**
 * Immutable cryptographic certificate of carbon retirement with Merkle proof.
 */
public record CarbonRetirementCertificate(
        String certificateId,
        String transactionId,
        String merchantId,
        String projectId,
        String projectName,
        CarbonRegistryType registry,
        String serialNumber,
        BigDecimal tonnesRetired,
        BigDecimal costUsd,
        String merkleRootHash,
        List<String> merkleProofPath,
        long retiredAtEpochMs,
        String sha256CertificateFingerprint
) {}
