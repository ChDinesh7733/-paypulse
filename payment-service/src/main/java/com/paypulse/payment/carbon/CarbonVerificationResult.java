package com.paypulse.payment.carbon;

import java.math.BigDecimal;

/**
 * Result of cryptographic Merkle proof verification for a retirement certificate.
 */
public record CarbonVerificationResult(
        boolean valid,
        String certificateId,
        String serialNumber,
        BigDecimal tonnesRetired,
        String leafHash,
        String merkleRootHash,
        int proofDepth,
        String verificationMessage
) {}
