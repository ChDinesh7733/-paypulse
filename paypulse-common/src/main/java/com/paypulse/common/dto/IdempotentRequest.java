package com.paypulse.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;

/**
 * Generic contract envelope enforcing idempotency key presence.
 *
 * @param <T> Payload body type
 */
public record IdempotentRequest<T>(
        @NotBlank(message = "Idempotency key must not be blank")
        String idempotencyKey,

        @NotNull(message = "Payload is required")
        @Valid
        T payload
) implements Serializable {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
}
