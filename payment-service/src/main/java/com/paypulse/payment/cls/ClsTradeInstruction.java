package com.paypulse.payment.cls;

import java.math.BigDecimal;

/**
 * Institutional CLS Foreign Exchange Trade Instruction record.
 */
public record ClsTradeInstruction(
        String instructionId,
        String memberA,
        String memberB,
        String currencyBought,
        BigDecimal amountBought,
        String currencySold,
        BigDecimal amountSold,
        BigDecimal fxRate,
        String valueDate,
        ClsTradeStatus status,
        long submittedAtEpochMs,
        String matchedInstructionId
) {}
