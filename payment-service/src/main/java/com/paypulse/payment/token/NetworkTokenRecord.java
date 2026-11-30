package com.paypulse.payment.token;

import java.time.Instant;

/**
 * Record representing a provisioned EMVCo Network Token with DPAN, PAR, and device metadata.
 */
public record NetworkTokenRecord(
    String tokenId,
    String maskedDpan,
    String fpanLast4,
    String cardBrand,
    String paymentAccountReference, // PAR: 29-character global persistent identifier
    NetworkTokenType tokenType,
    TokenLifecycleState state,
    String tokenRequestorId,
    String deviceIdentifier,
    int deviceTrustScore, // 0 - 100
    Instant provisionedAt,
    Instant lastUsedAt
) {}
