package com.paypulse.payment.issuing.b2b;

import java.math.BigDecimal;
import java.time.Instant;

public record B2bAuthorizationResponse(
    String authorizationId,
    String cardId,
    String status, // "APPROVED" or "DECLINED"
    String isoResponseCode, // "00", "51", "54", "57"
    String decisionReason,
    BigDecimal approvedAmount,
    BigDecimal remainingAvailableLimit,
    B2bCardStatus cardStatusPostAuth,
    long policyEvaluationLatencyMs,
    Instant timestamp
) {}
