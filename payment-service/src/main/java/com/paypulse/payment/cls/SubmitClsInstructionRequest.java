package com.paypulse.payment.cls;

import java.math.BigDecimal;

/**
 * Request payload for submitting a new CLS FX trade instruction.
 */
public record SubmitClsInstructionRequest(
        String instructionId,
        String memberA,
        String memberB,
        String currencyBought,
        BigDecimal amountBought,
        String currencySold,
        BigDecimal amountSold,
        String valueDate
) {}
