package com.paypulse.frontier.guard.model;

/**
 * High-assurance financial invariants evaluated in first-order logic.
 */
public enum InvariantType {
    /**
     * Exact balance conservation: Sum(Debits) == Sum(Credits) + PlatformFee.
     * Prevents creation or destruction of fractional capital.
     */
    CONSERVATION_OF_MONEY,

    /**
     * Double-spend and overdraft immunity: PostBalance(Sender) >= MinBalance >= 0.
     * Prevents negative balances or unbacked ledger holds.
     */
    SOLVENCY_NO_OVERDRAFT,

    /**
     * Mandatory capability cap conformance:
     * Amount <= SingleLimit AND (DailyCumulative + Amount) <= DailyLimit.
     */
    MANDATE_SPENDING_CAP
}
