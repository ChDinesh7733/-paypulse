package com.paypulse.payment.auth;

/**
 * Risk classification levels based on behavioral telemetry and transaction sensitivity.
 */
public enum BiometricRiskLevel {
    /** Typist rhythm consistent with baseline profile; standard authorization */
    LOW_TRUSTED,

    /** Slight deviations in flight time or typing speed; elevated monitoring */
    ELEVATED_MONITOR,

    /** High behavioral deviation (>65%) or high-value wholesale wire; mandatory FIDO2 hardware challenge */
    HIGH_RISK_STEPUP_REQUIRED,

    /** Synthetic script, headless bot, or replay attack detected; immediate rejection */
    BLOCKED_MALICIOUS
}
