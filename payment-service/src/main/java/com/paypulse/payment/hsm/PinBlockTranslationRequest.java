package com.paypulse.payment.hsm;

public record PinBlockTranslationRequest(
    String sourceZpkId,
    String targetZpkId,
    String sourceEncryptedPinBlockHex,
    String panAccount,
    PinBlockFormat format
) {}
