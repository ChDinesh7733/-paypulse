package com.paypulse.payment.issuing;

import java.math.BigDecimal;

/**
 * Incoming real-time card swipe / e-commerce authorization request from card schemes (Visa/Mastercard).
 */
public record JitAuthorizationRequest(
    String cardId,
    BigDecimal amount,
    String currency,
    String merchantName,
    String mcc,
    String merchantCountry,
    String posEntryMode
) {}
