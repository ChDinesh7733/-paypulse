package com.paypulse.payment.ach;

import java.math.BigDecimal;
import java.util.List;

public record AchBatchRecord(
    int batchNumber,
    AchSecCode secCode,
    String companyName,
    String companyId,
    String entryDescription,
    List<AchEntryRecord> entries,
    long entryHash,
    BigDecimal totalDebitAmount,
    BigDecimal totalCreditAmount,
    int entryAndAddendaCount,
    String rawNachaBatchText
) {}
