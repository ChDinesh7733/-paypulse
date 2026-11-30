package com.paypulse.payment.carbon;

import java.math.BigDecimal;

/**
 * Request payload for retiring verified carbon credits and minting cryptographic certificate.
 */
public record RetireCreditsRequest(
        String transactionId,
        String merchantId,
        String projectId,
        BigDecimal tonnesToRetire
) {}
