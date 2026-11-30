package com.paypulse.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.PaymentStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO returned after payment orchestration initiates or concludes.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentInitiateResponse(
        UUID paymentId,
        String idempotencyKey,
        UUID sourceWalletId,
        UUID targetWalletId,
        BigDecimal amount,
        Currency currency,
        PaymentStatus status,
        String message,
        Instant createdAt
) implements Serializable {
}
