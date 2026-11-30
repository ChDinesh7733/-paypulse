package com.paypulse.payment.issuing.b2b;

import java.math.BigDecimal;
import java.time.Instant;

public record B2bVirtualCardRecord(
    String cardId,
    String corporateAccountId,
    String cardholderName,
    String department,
    B2bCardType cardType,
    B2bCardStatus cardStatus,
    String maskedPan,
    String cardToken,
    String expiryMonthYear,
    SpendRulePolicy spendPolicy,
    BigDecimal lifetimeSpend,
    BigDecimal pendingHolds,
    BigDecimal availableLimit,
    Instant createdAt
) {}
