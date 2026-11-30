package com.paypulse.common.dto;

import com.paypulse.common.enums.Currency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO to fund/top up an existing wallet.
 */
public record WalletTopUpRequest(
        @NotNull(message = "Wallet ID is required")
        UUID walletId,

        @NotNull(message = "Top up amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
        BigDecimal amount,

        @NotNull(message = "Currency is required")
        Currency currency,

        String referenceId
) implements Serializable {
}
