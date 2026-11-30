package com.paypulse.research.tla.conformance;

import lombok.Getter;

/**
 * 10 SEEDED BUGS that TLC Model Checking and Conformance Testing Catch.
 */
@Getter
public enum SeededBugType {
    DOUBLE_CAPTURE_RACE(
            "Double-Capture Race Condition",
            "Permits capturing an already captured payment, leading to duplicate debiting",
            "InvNoDoubleCapture"
    ),
    REFUND_BEFORE_CAPTURE(
            "Refund Before Capture Anomaly",
            "Permits executing a refund from AUTHORIZED state before funds were ever captured",
            "InvNoRefundWithoutCapture"
    ),
    SETTLE_AFTER_FAIL(
            "Settlement After Failure Anomaly",
            "Permits transitioning to SETTLED for a payment that previously entered FAILED state",
            "InvNoSettleAfterFail"
    ),
    BALANCE_INFLATION(
            "Balance Conservation Drift (Money Printing)",
            "Credits merchant account without debiting debtor or escrow float, breaking conservation",
            "InvBalanceConservation"
    ),
    STALE_AUTH_CAPTURE(
            "Stale Authorization Capture",
            "Permits capturing an authorization whose TTL window has expired",
            "InvAuthExpiryInvariance"
    ),
    CHARGEBACK_WITHOUT_SETTLEMENT(
            "Chargeback on Unsettled Transaction",
            "Permits dispute chargeback on a transaction that never reached SETTLED finality",
            "InvNoRefundWithoutCapture"
    ),
    IDEMPOTENCY_OVERWRITE(
            "Idempotency Ledger Overwrite",
            "Mutates ledger balances on duplicate request rather than returning idempotent cached state",
            "InvBalanceConservation"
    ),
    TERMINAL_STATE_REOPENING(
            "Terminal Finality Breach",
            "Re-opens a REFUNDED or FAILED payment back into AUTHORIZED state",
            "InvTerminalFinality"
    ),
    NEGATIVE_AMOUNT_SETTLEMENT(
            "Negative Amount Settlement Exploit",
            "Processes a negative payment amount, creating unauthorized credit balances",
            "InvNonNegativeBalances"
    ),
    CIRCULAR_TRANSITION_CYCLE(
            "Circular State Transition Cycle",
            "Permits jumping from terminal SETTLED state directly back to INIT",
            "InvTerminalFinality"
    );

    private final String bugName;
    private final String description;
    private final String expectedInvariantViolated;

    SeededBugType(String bugName, String description, String expectedInvariantViolated) {
        this.bugName = bugName;
        this.description = description;
        this.expectedInvariantViolated = expectedInvariantViolated;
    }
}
