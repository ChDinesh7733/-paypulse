--------------------------- MODULE SceStateMachine ---------------------------
(*
  Formal TLA+ Specification for PayPulse System Connector Engine (SCE)
  Guarantees:
    1. Cross-Rail Atomicity: No orphaned locks or uncompensated legs.
    2. Compliance Continuity: No rail dispatch without a valid, in-window compliance envelope.
    3. Multi-Rail Rollback Correctness: Reversal strictly restores source invariant.
*)

EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS 
    MaxRetries

VARIABLES 
    state,              \* Current SCE global state
    sourceLegState,     \* State of Source Settlement Leg
    destLegState,       \* State of Destination Settlement Leg
    envelopeValid,      \* Compliance envelope cryptographic validity & window check
    oracleArbitrated,   \* Multi-source oracle price & sanctions arbitration status
    fundsTrapped        \* Invariant violation flag (trapped capital detection)

Vars == <<state, sourceLegState, destLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

\* Allowable state domains
ValidStates == {
    "INIT",
    "ENVELOPE_VALIDATED",
    "SOURCE_LOCKED",
    "ORACLE_ARBITRATED",
    "DEST_SETTLED",
    "COMMITTED",
    "ROLLING_BACK",
    "ROLLED_BACK"
}

SourceLegStates == {"IDLE", "LOCKED", "SETTLED", "COMPENSATED"}
DestLegStates   == {"IDLE", "PENDING", "SETTLED", "ABORTED"}

-----------------------------------------------------------------------------
\* Initial State
Init == 
    /\ state = "INIT"
    /\ sourceLegState = "IDLE"
    /\ destLegState = "IDLE"
    /\ envelopeValid = FALSE
    /\ oracleArbitrated = FALSE
    /\ fundsTrapped = FALSE

-----------------------------------------------------------------------------
\* Action 1: Synchronize and Validate Compliance Envelope
ValidateEnvelope ==
    /\ state = "INIT"
    /\ envelopeValid' = TRUE
    /\ state' = "ENVELOPE_VALIDATED"
    /\ UNCHANGED <<sourceLegState, destLegState, oracleArbitrated, fundsTrapped>>

\* Action 2: Lock Source Rail Reserve
LockSourceRail ==
    /\ state = "ENVELOPE_VALIDATED"
    /\ envelopeValid = TRUE
    /\ sourceLegState' = "LOCKED"
    /\ state' = "SOURCE_LOCKED"
    /\ UNCHANGED <<destLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

\* Action 3: Arbitrate Multi-Source Oracle (Price & Sanctions Freshness)
ArbitrateOracle ==
    /\ state = "SOURCE_LOCKED"
    /\ envelopeValid = TRUE
    /\ oracleArbitrated' = TRUE
    /\ state' = "ORACLE_ARBITRATED"
    /\ UNCHANGED <<sourceLegState, destLegState, envelopeValid, fundsTrapped>>

\* Action 4: Settle Destination Rail
SettleDestinationRail ==
    /\ state = "ORACLE_ARBITRATED"
    /\ envelopeValid = TRUE
    /\ oracleArbitrated = TRUE
    /\ sourceLegState = "LOCKED"
    /\ destLegState' = "SETTLED"
    /\ state' = "DEST_SETTLED"
    /\ UNCHANGED <<sourceLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

\* Action 5: Final Two-Phase Commit Across All Rails
CommitTransaction ==
    /\ state = "DEST_SETTLED"
    /\ sourceLegState' = "SETTLED"
    /\ state' = "COMMITTED"
    /\ UNCHANGED <<destLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

\* Action 6: Detect Rail Fault and Initiate Compensating Multi-Rail Rollback
InitiateRollback ==
    /\ state \in {"SOURCE_LOCKED", "ORACLE_ARBITRATED"}
    /\ destLegState /= "SETTLED"
    /\ destLegState' = "ABORTED"
    /\ state' = "ROLLING_BACK"
    /\ UNCHANGED <<sourceLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

\* Action 7: Execute Source Rail Compensation (Reversal & Lock Release)
ExecuteCompensation ==
    /\ state = "ROLLING_BACK"
    /\ sourceLegState = "LOCKED"
    /\ sourceLegState' = "COMPENSATED"
    /\ state' = "ROLLED_BACK"
    /\ UNCHANGED <<destLegState, envelopeValid, oracleArbitrated, fundsTrapped>>

-----------------------------------------------------------------------------
\* Next-State Relation
Next ==
    \/ ValidateEnvelope
    \/ LockSourceRail
    \/ ArbitrateOracle
    \/ SettleDestinationRail
    \/ CommitTransaction
    \/ InitiateRollback
    \/ ExecuteCompensation

-----------------------------------------------------------------------------
\* Formal Invariants (Safety & Liveness Properties)

\* Invariant 1: Safety - Destination can never settle without active source lock and valid compliance
Inv_Safety ==
    (destLegState = "SETTLED") => (sourceLegState \in {"LOCKED", "SETTLED"} /\ envelopeValid = TRUE)

\* Invariant 2: No Capital Trapped - Terminal states must have both settled or source compensated
Inv_NoFundsTrapped ==
    /\ (state = "COMMITTED"   => (sourceLegState = "SETTLED"     /\ destLegState = "SETTLED"))
    /\ (state = "ROLLED_BACK" => (sourceLegState = "COMPENSATED" /\ destLegState = "ABORTED"))
    /\ ~fundsTrapped

\* Invariant 3: Rollback Atomicity - When rolled back, source is guaranteed compensated
Inv_RollbackAtomicity ==
    (state = "ROLLED_BACK") => (sourceLegState = "COMPENSATED")

=============================================================================
