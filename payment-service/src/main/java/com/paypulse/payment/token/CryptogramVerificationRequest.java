package com.paypulse.payment.token;

import java.math.BigDecimal;

/**
 * Request payload for Apple Pay / Google Pay dynamic cryptogram decryption and verification.
 */
public record CryptogramVerificationRequest(
    String tokenId,
    String tokenCryptogram, // Base64 encoded dynamic cryptogram (e.g. 3DS / CAVV / TAVV)
    String eci, // Electronic Commerce Indicator: "05" (Full 3DS authenticated), "07" (Attempted)
    String ephemeralPublicKeyHex, // ECDH NIST P-256 ephemeral public key
    BigDecimal transactionAmountUsd,
    String currencyCode
) {
    public CryptogramVerificationRequest {
        if (tokenId == null || tokenId.isBlank()) {
            throw new IllegalArgumentException("Token ID is required for cryptogram verification");
        }
        if (tokenCryptogram == null || tokenCryptogram.isBlank()) {
            throw new IllegalArgumentException("Dynamic cryptogram payload is required");
        }
        if (transactionAmountUsd == null || transactionAmountUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be strictly positive");
        }
    }
}
