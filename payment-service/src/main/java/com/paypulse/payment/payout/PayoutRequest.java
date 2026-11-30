package com.paypulse.payment.payout;

import java.math.BigDecimal;

/**
 * Merchant payout disbursement dispatch request.
 */
public record PayoutRequest(
    String merchantId,
    BigDecimal amount,
    PayoutRail rail,
    String destinationAccountMasked
) {}
