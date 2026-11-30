package com.paypulse.payment.instant;

import java.math.BigDecimal;
import java.time.Instant;

public record InstantPaymentResponse(
    String msgId,
    String e2eId,
    InstantRailType railType,
    PaymentStatusCode statusCode,
    StipMode stipMode,
    long executionDurationMs,
    BigDecimal amountUsd,
    String payerVpa,
    String payeeVpa,
    String clearingReference,
    Instant settlementTimestamp,
    String pacs002Xml,
    String message
) {}
