package com.paypulse.payment.zkp;

/**
 * Real-time operational metrics for the ZKP Identity Engine.
 */
public record ZkIdentityStats(
        long totalCredentialsIssued,
        long activeCredentialsCount,
        long revokedCredentialsCount,
        long totalProofsVerified,
        long successfulVerificationsCount,
        long zeroPiiBreachesCount,
        String activeMerkleRoot,
        String revocationAccumulatorHash
) {}
