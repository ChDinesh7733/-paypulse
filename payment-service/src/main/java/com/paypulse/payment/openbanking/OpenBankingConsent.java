package com.paypulse.payment.openbanking;

import java.time.Instant;
import java.util.Set;

/**
 * Persisted Open Banking consent grant conforming to PSD2 90-day time-bound authorization rules.
 */
public record OpenBankingConsent(
    String consentId,
    String customerId,
    String institutionId,
    Set<ConsentScope> scopes,
    ConsentStatus status,
    Instant authorizedAt,
    Instant expiresAt,
    String pkceChallenge,
    String accessTokenHash,
    String biometricMethod
) {}
