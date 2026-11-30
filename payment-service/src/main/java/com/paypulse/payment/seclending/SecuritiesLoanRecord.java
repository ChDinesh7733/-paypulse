package com.paypulse.payment.seclending;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Institutional Securities Loan record under ISLA GMSLA master terms.
 */
public record SecuritiesLoanRecord(
        String loanId,
        String lenderId,
        String lenderName,
        String borrowerId,
        String borrowerName,
        String isin,
        String securityName,
        long quantity,
        BigDecimal marketPriceUsd,
        BigDecimal notionalValueUsd,
        BigDecimal collateralPledgedUsd,
        BigDecimal collateralRatioPercent,
        BigDecimal borrowFeeBps,
        BigDecimal accruedFeeUsd,
        SecuritiesLoanStatus status,
        LocalDate loanDate,
        LocalDate recallDueDate,
        SecuritiesCollateralType collateralType
) {}
