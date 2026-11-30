package com.paypulse.payment.cls;

import java.math.BigDecimal;

/**
 * Multilateral net settlement obligation per member and per currency.
 */
public record ClsNetObligation(
        String memberId,
        String memberName,
        String currency,
        BigDecimal grossPayIn,
        BigDecimal grossPayOut,
        BigDecimal netPosition
) {}
