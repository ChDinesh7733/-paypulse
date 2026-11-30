package com.paypulse.payment.ach;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AchFileRecord(
    String fileId,
    String immediateDestination,
    String immediateOrigin,
    String destinationName,
    String originName,
    List<AchBatchRecord> batches,
    int totalBatchCount,
    int totalBlockCount,
    int totalEntryCount,
    long fileEntryHash,
    BigDecimal totalDebitAmount,
    BigDecimal totalCreditAmount,
    String nachaFileContent,
    String sha256Checksum,
    Instant createdAt
) {}
