"""
PayPulse :: SMT Proof Guard (Z3 Formal Verification Engine)

Formally verifies payment safety invariants inside the commit path before
any ledger write occurs:
1. Balance Conservation: new_balance == old_balance - amount
2. Solvency: new_balance >= 0 (no overdraft)
3. Spending-Cap Conformance: amount <= spending_cap
4. No Double-Spend: input_nonce has not been consumed previously

Verification Strategy:
Encodes premises and asserts the NEGATION of the safety invariant.
- Solver returns UNSAT => Invariant is mathematically proven to hold unconditionally.
- Solver returns SAT => Counterexample exists; invariant is violated => Reject transaction.
- Solver returns UNKNOWN (timeout) => Fails closed per safety specification.
"""

import time
from typing import Dict, Any, Set, Optional
import z3

# Set of nonces consumed by committed transactions
SPENT_NONCES_REGISTRY: Set[str] = set()

# Feature flag for SMT guard
SMT_GUARD_ENABLED: bool = True

def is_smt_guard_enabled() -> bool:
    return SMT_GUARD_ENABLED

def set_smt_guard_enabled(enabled: bool) -> None:
    global SMT_GUARD_ENABLED
    SMT_GUARD_ENABLED = enabled


def verify_transaction(
    old_balance: float,
    amount: float,
    spending_cap: float = 1000000.0,
    input_nonce: Optional[str] = None,
    spent_nonces: Optional[Set[str]] = None,
    timeout_ms: int = 50,
    force_timeout: bool = False
) -> Dict[str, Any]:
    """
    Formally verifies transaction safety properties using Z3 SMT solver.
    
    Returns a dictionary:
    {
        "proven": bool,
        "status": "PROVEN_UNSAT" | "VIOLATION_DETECTED" | "TIMEOUT_FAIL_CLOSED",
        "timed_out": bool,
        "violation_reason": Optional[str],
        "latency_us": float,
        "formula": str,
        "solver_output": str
    }
    """
    t0 = time.perf_counter_ns()
    
    if spent_nonces is None:
        spent_nonces = SPENT_NONCES_REGISTRY
        
    s = z3.Solver()
    s.set("timeout", timeout_ms)
    
    # Mathematical variables
    OldBal = z3.Real('OldBal')
    Amount = z3.Real('Amount')
    NewBal = z3.Real('NewBal')
    Cap = z3.Real('Cap')
    NonceReused = z3.Bool('NonceReused')
    
    # Check if nonce is reused
    is_nonce_reused = False
    if input_nonce is not None:
        is_nonce_reused = input_nonce in spent_nonces
        
    # Assert concrete premises
    s.add(OldBal == z3.RealVal(str(old_balance)))
    s.add(Amount == z3.RealVal(str(amount)))
    s.add(Cap == z3.RealVal(str(spending_cap)))
    s.add(NonceReused == z3.BoolVal(is_nonce_reused))
    s.add(NewBal == OldBal - Amount)
    
    # Define safety invariant Phi:
    # 1. Balance conservation: NewBal == OldBal - Amount
    # 2. Solvency: NewBal >= 0
    # 3. Spending cap conformance: Amount <= Cap
    # 4. No double-spend: not NonceReused
    invariant = z3.And(
        NewBal == OldBal - Amount,
        NewBal >= 0,
        Amount <= Cap,
        z3.Not(NonceReused)
    )
    
    # Assert the NEGATION of the invariant
    s.add(z3.Not(invariant))
    
    # If simulated force_timeout is requested for testing
    if force_timeout:
        lat_us = (time.perf_counter_ns() - t0) / 1000.0
        return {
            "proven": False,
            "status": "TIMEOUT_FAIL_CLOSED",
            "timed_out": True,
            "violation_reason": f"SMT solver exceeded {timeout_ms}ms budget (reason: timeout). Transaction rejected under fail-closed safety policy.",
            "latency_us": round(lat_us, 2),
            "formula": s.to_smt2(),
            "solver_output": "unknown (timeout)"
        }
        
    check_res = s.check()
    lat_us = (time.perf_counter_ns() - t0) / 1000.0
    formula_smt2 = s.to_smt2()
    
    if check_res == z3.unsat:
        return {
            "proven": True,
            "status": "PROVEN_UNSAT",
            "timed_out": False,
            "violation_reason": None,
            "latency_us": round(lat_us, 2),
            "formula": formula_smt2,
            "solver_output": "unsat"
        }
    elif check_res == z3.sat:
        # Determine specific violation cause for honest auditing
        model = s.model()
        reasons = []
        if old_balance - amount < 0:
            reasons.append(f"Overdraft detected: available {old_balance:.2f} < requested {amount:.2f}")
        if amount > spending_cap:
            reasons.append(f"Spending cap breach: amount {amount:.2f} > cap {spending_cap:.2f}")
        if is_nonce_reused:
            reasons.append(f"Double-spend detected: input nonce '{input_nonce}' has already been consumed")
        if not reasons:
            reasons.append("General safety invariant violation (conservation or non-negativity violated)")
            
        return {
            "proven": False,
            "status": "VIOLATION_DETECTED",
            "timed_out": False,
            "violation_reason": "; ".join(reasons),
            "latency_us": round(lat_us, 2),
            "formula": formula_smt2,
            "solver_output": "sat"
        }
    else:
        # Unknown (timeout or resource exhaustion) -> Fail Closed
        reason = s.reason_unknown()
        return {
            "proven": False,
            "status": "TIMEOUT_FAIL_CLOSED",
            "timed_out": True,
            "violation_reason": f"SMT solver exceeded {timeout_ms}ms budget (reason: {reason}). Transaction rejected under fail-closed safety policy.",
            "latency_us": round(lat_us, 2),
            "formula": formula_smt2,
            "solver_output": f"unknown ({reason})"
        }

def record_consumed_nonce(nonce: str) -> None:
    """Records a nonce in the spent registry upon successful transaction commit."""
    if nonce:
        SPENT_NONCES_REGISTRY.add(nonce)

def reset_nonce_registry() -> None:
    """Resets the spent nonces registry (for testing purposes)."""
    SPENT_NONCES_REGISTRY.clear()
