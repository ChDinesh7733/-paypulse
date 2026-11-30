package com.paypulse.wallet.dto;

import com.paypulse.common.enums.LedgerEntryType;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Audit view of an immutable ledger transaction entry.
 */
public record LedgerEntryResponse(
        UUID id,
        UUID transactionId,
        UUID walletId,
        LedgerEntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String description,
        String referenceId,
        Instant createdAt
) implements Serializable {
}
