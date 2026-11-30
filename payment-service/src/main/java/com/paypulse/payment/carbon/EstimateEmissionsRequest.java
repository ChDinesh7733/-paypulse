package com.paypulse.payment.carbon;

import java.math.BigDecimal;

/**
 * Request payload for estimating transaction emissions and neutralization cost.
 */
public record EstimateEmissionsRequest(
        String transactionId,
        BigDecimal amountUsd,
        String mccCode
) {}
