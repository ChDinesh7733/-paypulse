package com.paypulse.payment.auth;

import java.math.BigDecimal;
import java.util.List;

/**
 * Authorization request payload containing continuous behavioral telemetry and hardware signatures.
 */
public record BiometricAuthRequest(
        String userId,
        String actionType,
        BigDecimal amountUsd,
        List<KeystrokeSample> telemetrySamples,
        String challengeNonce,
        String clientSignatureHex,
        Long signatureCounter
) {
}
