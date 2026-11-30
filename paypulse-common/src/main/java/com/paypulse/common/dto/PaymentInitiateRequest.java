package com.paypulse.common.dto;

import com.paypulse.common.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Request DTO to initiate a payment flow in payment-service.
 */
public record PaymentInitiateRequest(
        @NotBlank(message = "Idempotency key is required")
        String idempotencyKey,

        @NotNull(message = "Source wallet ID is required")
        UUID sourceWalletId,

        @NotNull(message = "Target wallet ID is required")
        UUID targetWalletId,

        @NotNull(message = "Payment amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotNull(message = "Currency is required")
        Currency currency,

        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description,

        Map<String, String> metadata
) implements Serializable {
}
