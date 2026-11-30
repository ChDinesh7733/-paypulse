package com.paypulse.payment.hsm;

import java.time.Instant;

public record PinBlockTranslationResult(
    String translationId,
    String sourceZpkId,
    String sourceZpkKcv,
    String targetZpkId,
    String targetZpkKcv,
    String sourceEncryptedPinBlockHex,
    String targetEncryptedPinBlockHex,
    String panMasked,
    PinBlockFormat format,
    String hsmCommandCode,
    long executionLatencyMicros,
    String isoResponseCode,
    String tamperAuditDigest,
    Instant timestamp
) {}
