package com.paypulse.payment.swift.gpi;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record GpiTransactionRecord(
    String uetr, // RFC 4122 UUID v4
    String instructionId,
    String debtorName,
    String debtorIban,
    String debtorBic,
    String creditorName,
    String creditorIban,
    String creditorBic,
    BigDecimal instructedAmount,
    BigDecimal settledAmount,
    String currency,
    BigDecimal totalDeductions,
    GpiPaymentStatus currentStatus,
    GpiServiceLevel serviceLevel,
    List<GpiCorrespondentHop> hops,
    long totalTransitDurationMs,
    String pacs002XmlReport,
    Instant initiatedAt,
    Instant settledAt
) {}
