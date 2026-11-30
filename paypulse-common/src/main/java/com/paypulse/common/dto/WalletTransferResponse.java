package com.paypulse.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.PaymentStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Result DTO returned upon executing a wallet transfer.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WalletTransferResponse(
        UUID transferId,
        UUID sourceWalletId,
        UUID targetWalletId,
        BigDecimal amount,
        Currency currency,
        BigDecimal sourceBalanceAfter,
        BigDecimal targetBalanceAfter,
        PaymentStatus status,
        String referenceId,
        Instant timestamp
) implements Serializable {
}
