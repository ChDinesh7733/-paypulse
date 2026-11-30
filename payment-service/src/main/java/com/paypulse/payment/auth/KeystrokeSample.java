package com.paypulse.payment.auth;

/**
 * High-resolution keystroke timing telemetry sample.
 */
public record KeystrokeSample(
        double dwellTimeMs,
        double flightTimeMs,
        String keyName
) {
}
