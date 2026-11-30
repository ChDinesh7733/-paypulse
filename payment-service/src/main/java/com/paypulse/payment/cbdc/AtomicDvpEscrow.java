package com.paypulse.payment.cbdc;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Atomic Delivery versus Payment (DvP) smart settlement escrow for digital assets and CBDC cash.
 */
public record AtomicDvpEscrow(
    String escrowId,
    String buyerAccountId,
    String sellerAccountId,
    BigDecimal cbdcAmountUsd,
    String assetIdentifier, // e.g. "US-TREASURY-10Y-NOTE-CUSIP-912828"
    int assetQuantity,
    String status, // CREATED, CASH_LOCKED, ASSET_LOCKED, SETTLED_FINAL, ROLLBACK_REFUNDED
    Instant createdAt,
    Instant settledAt,
    String settlementProofHash
) {}
