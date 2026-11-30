package com.paypulse.payment.auth;

/**
 * Result record from evaluating FIDO2 WebAuthn cryptography and behavioral telemetry.
 */
public record BiometricAuthResult(
        String authId,
        String userId,
        BiometricRiskLevel riskLevel,
        double anomalyScore,
        double meanDwellMs,
        double meanFlightMs,
        boolean stepUpRequired,
        boolean hardwareVerified,
        String status,
        String decisionReason,
        long timestampEpochMs
) {
}
