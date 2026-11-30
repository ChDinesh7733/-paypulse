package com.paypulse.payment.repo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request payload to book an institutional SIFMA GMRA Repurchase Agreement trade.
 */
public record BookRepoTradeRequest(
        String borrowerParty,
        String lenderParty,
        BigDecimal cashAmountUsd,
        BigDecimal repoRatePercent,
        int termDays,
        List<CollateralItemInput> collateralList
) {
}
