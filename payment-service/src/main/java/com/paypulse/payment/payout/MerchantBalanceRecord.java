package com.paypulse.payment.payout;

import java.math.BigDecimal;

/**
 * Merchant multi-bucket balance record separating gross, available, and rolling reserve escrow.
 */
public record MerchantBalanceRecord(
    String merchantId,
    String merchantName,
    BigDecimal grossBalance,
    BigDecimal availableBalance,
    BigDecimal rollingReserveBalance,
    String currency,
    double reserveHoldPercent,
    String payoutSchedule
) {}
