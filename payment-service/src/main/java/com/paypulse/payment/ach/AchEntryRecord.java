package com.paypulse.payment.ach;

import java.math.BigDecimal;
import java.time.Instant;

public record AchEntryRecord(
    String entryId,
    String traceNumber,
    String individualName,
    String routingNumber,
    String accountNumber,
    BigDecimal amount,
    AchTransactionCode transactionCode,
    AchSecCode secCode,
    String paymentDescription,
    String status,
    AchReturnCode returnCode,
    int retryCount,
    Instant createdAt,
    Instant settledAt
) {}
