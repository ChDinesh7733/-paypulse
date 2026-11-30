package com.paypulse.common.events;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.EventType;
import com.paypulse.common.enums.PaymentStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable Kafka Event Record streamed on the 'payment-events' topic.
 * Represents all payment state transitions, audit steps, and settlement activities.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionEvent(
        UUID eventId,
        UUID transactionId,
        String idempotencyKey,
        UUID sourceWalletId,
        UUID targetWalletId,
        BigDecimal amount,
        Currency currency,
        PaymentStatus status,
        EventType eventType,
        Instant timestamp,
        String failureReason,
        Map<String, String> metadata
) implements Serializable {

    public static TransactionEvent ofInitiated(
            UUID transactionId,
            String idempotencyKey,
            UUID sourceWalletId,
            UUID targetWalletId,
            BigDecimal amount,
            Currency currency,
            Map<String, String> metadata
    ) {
        return new TransactionEvent(
                UUID.randomUUID(),
                transactionId,
                idempotencyKey,
                sourceWalletId,
                targetWalletId,
                amount,
                currency,
                PaymentStatus.PENDING,
                EventType.PAYMENT_INITIATED,
                Instant.now(),
                null,
                metadata != null ? metadata : Collections.emptyMap()
        );
    }

    public static TransactionEvent ofCompleted(
            UUID transactionId,
            String idempotencyKey,
            UUID sourceWalletId,
            UUID targetWalletId,
            BigDecimal amount,
            Currency currency,
            Map<String, String> metadata
    ) {
        return new TransactionEvent(
                UUID.randomUUID(),
                transactionId,
                idempotencyKey,
                sourceWalletId,
                targetWalletId,
                amount,
                currency,
                PaymentStatus.COMPLETED,
                EventType.PAYMENT_COMPLETED,
                Instant.now(),
                null,
                metadata != null ? metadata : Collections.emptyMap()
        );
    }

    public static TransactionEvent ofFailed(
            UUID transactionId,
            String idempotencyKey,
            UUID sourceWalletId,
            UUID targetWalletId,
            BigDecimal amount,
            Currency currency,
            String failureReason,
            Map<String, String> metadata
    ) {
        return new TransactionEvent(
                UUID.randomUUID(),
                transactionId,
                idempotencyKey,
                sourceWalletId,
                targetWalletId,
                amount,
                currency,
                PaymentStatus.FAILED,
                EventType.PAYMENT_FAILED,
                Instant.now(),
                failureReason,
                metadata != null ? metadata : Collections.emptyMap()
        );
    }
}
