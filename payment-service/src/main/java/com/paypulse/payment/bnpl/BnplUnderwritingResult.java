package com.paypulse.payment.bnpl;

import java.math.BigDecimal;

public record BnplUnderwritingResult(
    boolean approved,
    BigDecimal approvedCreditLimit,
    BigDecimal riskScore,
    String riskTier,
    BigDecimal estimatedDtiRatio,
    String decisionReason
) {}
