package com.paypulse.research.atomic.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateEscrowRequest {

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    @NotBlank(message = "agentAccount is required")
    private String agentAccount;

    @NotBlank(message = "providerAccount is required")
    private String providerAccount;

    @NotNull(message = "amountUsd is required")
    @DecimalMin(value = "0.01", message = "Escrow amount must be at least 0.01 USD")
    private BigDecimal amountUsd;

    @NotBlank(message = "inputCommitment is required")
    private String inputCommitment;

    @NotBlank(message = "verifyingKeyHex is required")
    private String verifyingKeyHex;

    @NotNull(message = "timeoutMs is required")
    private Long timeoutMs;
}
