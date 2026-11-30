--------------------------- MODULE PaymentLifecycle ---------------------------
(***************************************************************************)
(* Formal TLA+ Specification of the PayPulse Payment Lifecycle.           *)
(*                                                                         *)
(* Models the state machine, balance conservation laws, and invariant    *)
(* boundaries for institutional payments, authorizations, captures,        *)
(* settlements, refunds, and chargebacks.                                  *)
(***************************************************************************)

EXTENDS Integers, Sequences, FiniteSets, TLC

CONSTANTS 
    INITIAL_DEBTOR_BALANCE,
    PAYMENT_AMOUNT

VARIABLES 
    state,              \* Current lifecycle state
    debtorBalance,      \* Buyer account balance
    creditorBalance,    \* Merchant/Seller account balance
    escrowBalance,      \* Clearinghouse escrow float
    authExpired,        \* Boolean flag indicating whether auth TTL expired
    captureCount,       \* Counter enforcing at-most-once capture
    settledOnce,        \* Flag indicating if payment reached SETTLED
    failedOnce          \* Flag indicating if payment reached FAILED

vars == <<state, debtorBalance, creditorBalance, escrowBalance, authExpired, captureCount, settledOnce, failedOnce>>

States == {"INIT", "AUTHORIZED", "CAPTURED", "SETTLED", "FAILED", "REFUNDED", "CHARGEBACK"}

-----------------------------------------------------------------------------
(* Initial State Predicate *)
Init ==
    /\ state = "INIT"
    /\ debtorBalance = INITIAL_DEBTOR_BALANCE
    /\ creditorBalance = 0
    /\ escrowBalance = 0
    /\ authExpired = FALSE
    /\ captureCount = 0
    /\ settledOnce = FALSE
    /\ failedOnce = FALSE

-----------------------------------------------------------------------------
(* State Transition Actions *)

\* 1. Authorize: Holds buyer funds in escrow float
Authorize ==
    /\ state = "INIT"
    /\ debtorBalance >= PAYMENT_AMOUNT
    /\ state' = "AUTHORIZED"
    /\ debtorBalance' = debtorBalance - PAYMENT_AMOUNT
    /\ escrowBalance' = escrowBalance + PAYMENT_AMOUNT
    /\ UNCHANGED <<creditorBalance, authExpired, captureCount, settledOnce, failedOnce>>

\* 2. ExpireAuthorization: Timelock triggers expiration before capture
ExpireAuthorization ==
    /\ state = "AUTHORIZED"
    /\ authExpired = FALSE
    /\ authExpired' = TRUE
    /\ state' = "FAILED"
    /\ failedOnce' = TRUE
    /\ escrowBalance' = escrowBalance - PAYMENT_AMOUNT
    /\ debtorBalance' = debtorBalance + PAYMENT_AMOUNT
    /\ UNCHANGED <<creditorBalance, captureCount, settledOnce>>

\* 3. Capture: Lock authorized funds for settlement (must not be expired)
Capture ==
    /\ state = "AUTHORIZED"
    /\ authExpired = FALSE
    /\ captureCount = 0
    /\ state' = "CAPTURED"
    /\ captureCount' = captureCount + 1
    /\ UNCHANGED <<debtorBalance, creditorBalance, escrowBalance, authExpired, settledOnce, failedOnce>>

\* 4. Settle: Final release of funds from escrow to creditor ledger
Settle ==
    /\ state = "CAPTURED"
    /\ failedOnce = FALSE
    /\ state' = "SETTLED"
    /\ settledOnce' = TRUE
    /\ escrowBalance' = escrowBalance - PAYMENT_AMOUNT
    /\ creditorBalance' = creditorBalance + PAYMENT_AMOUNT
    /\ UNCHANGED <<debtorBalance, authExpired, captureCount, failedOnce>>

\* 5. Fail: Explicit authorization rejection or credit check failure
Fail ==
    /\ state = "INIT"
    /\ state' = "FAILED"
    /\ failedOnce' = TRUE
    /\ UNCHANGED <<debtorBalance, creditorBalance, escrowBalance, authExpired, captureCount, settledOnce>>

\* 6. Refund: Reversal of settled payment back to debtor
Refund ==
    /\ state = "SETTLED"
    /\ captureCount = 1
    /\ creditorBalance >= PAYMENT_AMOUNT
    /\ state' = "REFUNDED"
    /\ creditorBalance' = creditorBalance - PAYMENT_AMOUNT
    /\ debtorBalance' = debtorBalance + PAYMENT_AMOUNT
    /\ UNCHANGED <<escrowBalance, authExpired, captureCount, settledOnce, failedOnce>>

\* 7. Chargeback: Involuntary reversal from creditor to dispute pool
Chargeback ==
    /\ state = "SETTLED"
    /\ captureCount = 1
    /\ creditorBalance >= PAYMENT_AMOUNT
    /\ state' = "CHARGEBACK"
    /\ creditorBalance' = creditorBalance - PAYMENT_AMOUNT
    /\ debtorBalance' = debtorBalance + PAYMENT_AMOUNT
    /\ UNCHANGED <<escrowBalance, authExpired, captureCount, settledOnce, failedOnce>>

-----------------------------------------------------------------------------
(* Next State Relation *)
Next ==
    \/ Authorize
    \/ ExpireAuthorization
    \/ Capture
    \/ Settle
    \/ Fail
    \/ Refund
    \/ Chargeback

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
(* 8 FORMAL SAFETY INVARIANTS *)

\* Invariant 1: No Double Capture
InvNoDoubleCapture == captureCount <= 1

\* Invariant 2: No Refund Without Prior Capture
InvNoRefundWithoutCapture == (state = "REFUNDED") => (captureCount = 1)

\* Invariant 3: No Settlement After Failure
InvNoSettleAfterFail == ~(failedOnce /\ state = "SETTLED")

\* Invariant 4: Strict Balance Conservation Law (Net Zero Financial Drift)
InvBalanceConservation == (debtorBalance + creditorBalance + escrowBalance) = INITIAL_DEBTOR_BALANCE

\* Invariant 5: Authorization Expiry Invariance (Cannot capture expired auth)
InvAuthExpiryInvariance == (authExpired = TRUE) => (state # "CAPTURED")

\* Invariant 6: Non-Negative Ledger Balances
InvNonNegativeBalances == 
    /\ debtorBalance >= 0
    /\ creditorBalance >= 0
    /\ escrowBalance >= 0

\* Invariant 7: Valid Lifecycle State Membership
InvValidStates == state \in States

\* Invariant 8: Terminal Finality (Terminal states cannot revert)
InvTerminalFinality ==
    (state \in {"REFUNDED", "CHARGEBACK", "FAILED"}) => 
        [][state \in {"REFUNDED", "CHARGEBACK", "FAILED"}]_vars

-----------------------------------------------------------------------------
(* 3 FORMAL LIVENESS PROPERTIES *)

\* Liveness 1: Every payment eventually settles or fails
EventuallySettlesOrFails == <>(state \in {"SETTLED", "FAILED"})

\* Liveness 2: Uncaptured authorizations eventually expire
AuthorizationsEventuallyExpire == (state = "AUTHORIZED" /\ ~authExpired) ~> (authExpired = TRUE \/ state = "CAPTURED")

\* Liveness 3: Refunds eventually restore debtor funds
RefundsEventuallyProcess == (state = "REFUNDED") ~> (debtorBalance = INITIAL_DEBTOR_BALANCE)

=============================================================================
