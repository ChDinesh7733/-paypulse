package com.paypulse.payment.token;

import java.time.Instant;

/**
 * Result of Apple Pay / Google Pay dynamic cryptogram verification and liability shift determination.
 */
public record CryptogramVerificationResult(
    String verificationId,
    String tokenId,
    boolean isValid,
    String eci,
    boolean liabilityShiftGranted, // Fraud chargeback protection
    int authApprovalUpliftBps, // e.g. 320 bps = +3.20% higher acceptance rate
    String paymentAccountReference, // PAR
    String failureReason,
    Instant verificationTimestamp,
    String cryptographicAuditSignature
) {}
