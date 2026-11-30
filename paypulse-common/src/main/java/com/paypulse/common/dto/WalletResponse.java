package com.paypulse.common.dto;

import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.WalletStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Public view DTO representing a wallet and its available ledger balance.
 */
public record WalletResponse(
        UUID walletId,
        UUID userId,
        BigDecimal balance,
        Currency currency,
        WalletStatus status,
        Instant createdAt,
        Instant updatedAt
) implements Serializable {
}
