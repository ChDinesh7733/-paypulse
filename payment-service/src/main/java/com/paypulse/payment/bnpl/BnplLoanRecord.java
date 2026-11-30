package com.paypulse.payment.bnpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BnplLoanRecord(
    String loanId,
    String customerId,
    String customerName,
    String customerEmail,
    String merchantId,
    String merchantName,
    BigDecimal totalPurchaseAmount,
    BigDecimal downPaymentAmount,
    BigDecimal merchantDisbursedAmount,
    BigDecimal merchantFee,
    BigDecimal totalFinancedAmount,
    BigDecimal interestRateApr,
    BigDecimal totalInterestCharged,
    BigDecimal totalRepayable,
    BigDecimal totalPaidSoFar,
    BigDecimal remainingBalance,
    BnplLoanPlanType planType,
    BnplLoanStatus status,
    int creditScore,
    BigDecimal riskScore,
    List<BnplTrancheSchedule> tranches,
    Instant createdAt,
    Instant maturedAt
) {}
