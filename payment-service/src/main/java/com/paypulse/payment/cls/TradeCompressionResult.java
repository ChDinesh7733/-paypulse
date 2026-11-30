package com.paypulse.payment.cls;

import java.math.BigDecimal;
import java.util.List;

/**
 * Result of a multilateral portfolio compression cycle (triOptima algorithm).
 */
public record TradeCompressionResult(
        BigDecimal preCompressionNotionalUsd,
        BigDecimal postCompressionNotionalUsd,
        BigDecimal reductionPercentage,
        int tradesEliminated,
        List<String> eliminatedInstructionIds,
        long compressedAtEpochMs,
        String summaryMessage
) {}
