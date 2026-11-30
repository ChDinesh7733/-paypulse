package com.paypulse.payment.bnpl;

import java.math.BigDecimal;

public record BnplUnderwritingRequest(
    String customerId,
    String customerName,
    String customerEmail,
    String merchantId,
    String merchantName,
    BigDecimal purchaseAmount,
    BnplLoanPlanType planType,
    BigDecimal monthlyIncome,
    BigDecimal monthlyExistingDebt,
    int selfReportedCreditScore
) {}
