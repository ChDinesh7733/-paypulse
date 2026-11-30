package com.paypulse.payment.repo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Record representing an institutional SIFMA / ICMA Global Master Repurchase Agreement (GMRA) trade.
 */
public record RepoTradeRecord(
        String tradeId,
        String borrowerParty,
        String lenderParty,
        BigDecimal cashAmountUsd,
        BigDecimal repoRatePercent,
        int termDays,
        long startDateEpochMs,
        long maturityDateEpochMs,
        BigDecimal repurchasePriceUsd,
        BigDecimal accruedInterestUsd,
        List<PledgedCollateralItem> pledgedCollateral,
        BigDecimal totalCollateralMarketValueUsd,
        BigDecimal totalValueAfterHaircutUsd,
        BigDecimal marginCoverageRatio,
        BigDecimal marginDeficitUsd,
        RepoTradeStatus status,
        Long settledAtEpochMs
) {
}
