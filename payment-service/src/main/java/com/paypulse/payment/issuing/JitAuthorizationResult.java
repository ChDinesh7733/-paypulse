package com.paypulse.payment.issuing;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Result of Just-In-Time (JIT) dynamic authorization evaluation with ISO 8583 response code.
 */
public record JitAuthorizationResult(
    boolean approved,
    String decision,
    String iso8583ResponseCode,
    BigDecimal authorizedAmount,
    String approvalCode,
    String holdLedgerTxId,
    long evaluationLatencyMs,
    String reasonDetails,
    Instant timestamp
) {}
