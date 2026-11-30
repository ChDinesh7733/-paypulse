package com.paypulse.payment.issuing.b2b;

import java.math.BigDecimal;
import java.util.List;

public record SpendRulePolicy(
    BigDecimal maxSingleTxAmount,
    BigDecimal monthlyVelocityLimit,
    BigDecimal lifetimeSpendCap,
    List<String> allowedMccList, // e.g. ["5734", "7372"] (Computer Software, SaaS)
    List<String> blockedMccList, // e.g. ["7995", "5921"] (Gambling, Liquor)
    String lockedMerchantDescriptor, // e.g. "Amazon Web Services" or null
    boolean allowWeekendSpend
) {}
