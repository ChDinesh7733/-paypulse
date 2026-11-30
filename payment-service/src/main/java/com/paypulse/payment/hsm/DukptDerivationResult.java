package com.paypulse.payment.hsm;

import java.time.Instant;

public record DukptDerivationResult(
    String bdkId,
    String ksnHex,
    long transactionCounter,
    String derivedPekKcv,
    String encryptedPinBlockHex,
    Instant timestamp
) {}
