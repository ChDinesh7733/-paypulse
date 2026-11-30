package com.paypulse.payment.seclending;

import java.math.BigDecimal;

/**
 * Request payload for booking a new institutional securities loan.
 */
public record BookSecuritiesLoanRequest(
        String loanId,
        String lenderId,
        String borrowerId,
        String isin,
        String securityName,
        long quantity,
        BigDecimal marketPriceUsd,
        BigDecimal borrowFeeBps,
        SecuritiesCollateralType collateralType,
        BigDecimal targetCollateralRatio
) {}
