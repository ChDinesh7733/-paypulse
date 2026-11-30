---------------------------- MODULE HoldLifecycle ----------------------------
(***************************************************************************)
(* PayPulse Frontier Lab :: Stage 5 - Machine-Checked Hold Lifecycle       *)
(* Formal TLA+ specification of two-phase payment authorization holds.     *)
(* Author: PayPulse Formal Methods Group                                   *)
(***************************************************************************)
EXTENDS Naturals, Sequences, TLC

CONSTANTS 
    MaxHoldAmount,
    InitialCustomerBalance

VARIABLES 
    state,
    availableBalance,
    escrowedAmount,
    capturedAmount,
    authorizedAmount

vars == <<state, availableBalance, escrowedAmount, capturedAmount, authorizedAmount>>

States == {"INITIAL", "AUTHORIZED", "PARTIALLY_CAPTURED", "FULLY_CAPTURED", "RELEASED", "EXPIRED"}

-----------------------------------------------------------------------------

Init ==
    /\ state = "INITIAL"
    /\ availableBalance = InitialCustomerBalance
    /\ escrowedAmount = 0
    /\ capturedAmount = 0
    /\ authorizedAmount = 0

AuthorizeHold(amount) ==
    /\ state = "INITIAL"
    /\ amount > 0
    /\ amount <= MaxHoldAmount
    /\ availableBalance >= amount
    /\ state' = "AUTHORIZED"
    /\ authorizedAmount' = amount
    /\ escrowedAmount' = amount
    /\ availableBalance' = availableBalance - amount
    /\ UNCHANGED capturedAmount

CapturePartial(amount) ==
    /\ state \in {"AUTHORIZED", "PARTIALLY_CAPTURED"}
    /\ amount > 0
    /\ (capturedAmount + amount) < authorizedAmount
    /\ state' = "PARTIALLY_CAPTURED"
    /\ capturedAmount' = capturedAmount + amount
    /\ escrowedAmount' = escrowedAmount - amount
    /\ UNCHANGED <<availableBalance, authorizedAmount>>

CaptureFinal(amount) ==
    /\ state \in {"AUTHORIZED", "PARTIALLY_CAPTURED"}
    /\ amount > 0
    /\ (capturedAmount + amount) <= authorizedAmount
    /\ state' = "FULLY_CAPTURED"
    /\ capturedAmount' = capturedAmount + amount
    /\ availableBalance' = availableBalance + (escrowedAmount - amount)
    /\ escrowedAmount' = 0
    /\ UNCHANGED authorizedAmount

ReleaseHold ==
    /\ state \in {"AUTHORIZED", "PARTIALLY_CAPTURED"}
    /\ state' = "RELEASED"
    /\ availableBalance' = availableBalance + escrowedAmount
    /\ escrowedAmount' = 0
    /\ UNCHANGED <<capturedAmount, authorizedAmount>>

ExpireHold ==
    /\ state \in {"AUTHORIZED", "PARTIALLY_CAPTURED"}
    /\ state' = "EXPIRED"
    /\ availableBalance' = availableBalance + escrowedAmount
    /\ escrowedAmount' = 0
    /\ UNCHANGED <<capturedAmount, authorizedAmount>>

Next ==
    \/ \E a \in 1..MaxHoldAmount : AuthorizeHold(a)
    \/ \E c \in 1..MaxHoldAmount : CapturePartial(c)
    \/ \E f \in 1..MaxHoldAmount : CaptureFinal(f)
    \/ ReleaseHold
    \/ ExpireHold

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
(* Formal Safety Invariants *)

TypeOK ==
    /\ state \in States
    /\ availableBalance >= 0
    /\ escrowedAmount >= 0
    /\ capturedAmount >= 0
    /\ authorizedAmount >= 0

BalancePreservation ==
    availableBalance + escrowedAmount + capturedAmount = InitialCustomerBalance

NoOverCapture ==
    capturedAmount <= authorizedAmount

TerminalStateIntegrity ==
    (state \in {"FULLY_CAPTURED", "RELEASED", "EXPIRED"}) => (escrowedAmount = 0)

=============================================================================
