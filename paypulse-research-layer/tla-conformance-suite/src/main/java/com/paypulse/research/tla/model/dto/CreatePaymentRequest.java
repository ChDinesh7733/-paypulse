package com.paypulse.research.tla.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePaymentRequest {

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    @NotBlank(message = "debtorAccount is required")
    private String debtorAccount;

    @NotBlank(message = "creditorAccount is required")
    private String creditorAccount;

    @NotNull(message = "amountUsd is required")
    @DecimalMin(value = "0.01", message = "Amount must be strictly positive")
    private BigDecimal amountUsd;

    @NotNull(message = "authTtlMs is required")
    private Long authTtlMs;
}
