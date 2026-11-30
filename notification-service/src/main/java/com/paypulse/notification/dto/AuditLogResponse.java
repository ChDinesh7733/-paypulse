package com.paypulse.notification.dto;

import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.EventType;
import com.paypulse.common.enums.PaymentStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID eventId,
        UUID transactionId,
        String idempotencyKey,
        EventType eventType,
        PaymentStatus status,
        BigDecimal amount,
        Currency currency,
        UUID sourceWalletId,
        UUID targetWalletId,
        String failureReason,
        Instant eventTimestamp,
        Instant recordedAt
) implements Serializable {
}
