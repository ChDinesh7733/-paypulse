package com.paypulse.payment.hsm;

import java.time.Instant;

public record HsmKeyRecord(
    String keyId,
    String keyLabel,
    KeyType keyType,
    String algorithm,
    String keyUnderLmkHex,
    String kcvHex, // 6 hex digits Key Check Value
    String authorizedUsage,
    String status,
    Instant createdAt
) {}
