package com.paypulse.payment.cbdc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/**
 * Programmable Purpose-Bound Money (PBM) token with MCC whitelisting and automated expiry clawback.
 */
public record PurposeBoundToken(
    String tokenId,
    String issuerAuthority,
    String beneficiaryAccountId,
    BigDecimal amountUsd,
    Set<String> whitelistedMccs, // e.g. ["5411", "5499"] for Groceries/Food, ["8099"] for Medical
    Instant expiryTimestamp,
    boolean isRedeemed,
    boolean isClawedBack,
    Instant mintedAt,
    String status
) {}
