package com.paypulse.payment.cls;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Direct CLS Settlement Member Bank account representation.
 */
public record ClsSettlementMember(
        String memberId,
        String memberName,
        String bicCode,
        Map<String, BigDecimal> currencyBalances,
        boolean isActive
) {}
