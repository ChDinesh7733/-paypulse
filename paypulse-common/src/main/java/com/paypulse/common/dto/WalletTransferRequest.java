package com.paypulse.common.dto;

import com.paypulse.common.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO for inter-wallet funds transfer requests.
 */
public record WalletTransferRequest(
        @NotNull(message = "Source wallet ID is required")
        UUID sourceWalletId,

        @NotNull(message = "Target wallet ID is required")
        UUID targetWalletId,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Transfer amount must be at least 0.01")
        BigDecimal amount,

        @NotNull(message = "Currency is required")
        Currency currency,

        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description,

        String referenceId
) implements Serializable {
}
