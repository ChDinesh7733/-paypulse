package com.paypulse.payment.issuing;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Persisted corporate card record with masked PAN, spend limits, and real-time state.
 */
public record IssuedCardRecord(
    String cardId,
    String cardholderName,
    String maskedPan,
    String cardBrand,
    CardType cardType,
    CardLifecycleState state,
    int expiryMonth,
    int expiryYear,
    CardSpendControl spendControl,
    BigDecimal currentMonthlySpent,
    String currency,
    Instant createdAt,
    Instant lastAuthorizedAt
) {}
