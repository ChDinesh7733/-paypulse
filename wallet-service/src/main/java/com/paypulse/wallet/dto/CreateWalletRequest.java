package com.paypulse.wallet.dto;

import com.paypulse.common.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request to provision a new account wallet.
 */
public record CreateWalletRequest(
        @NotNull(message = "User ID is required")
        UUID userId,

        @NotNull(message = "Currency is required")
        Currency currency,

        @DecimalMin(value = "0.00", message = "Initial balance cannot be negative")
        BigDecimal initialBalance
) implements Serializable {
}
