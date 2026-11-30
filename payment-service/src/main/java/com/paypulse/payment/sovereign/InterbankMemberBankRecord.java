package com.paypulse.payment.sovereign;

/**
 * Balance sheet and solvency profile of a Tier-1 clearing member bank in the interbank network.
 */
public record InterbankMemberBankRecord(
        String bankId,
        String bankName,
        double totalAssetsUsd,
        double tier1CapitalRatioPercent,
        double hqlaBufferUsd,
        double interbankBorrowingUsd,
        double depositRunPercent,
        boolean isSolvent,
        double emergencyLiquidityDrawnUsd
) {}
