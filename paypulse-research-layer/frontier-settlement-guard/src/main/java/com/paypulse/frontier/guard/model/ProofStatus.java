package com.paypulse.frontier.guard.model;

/**
 * Formal verification verdict status from the SMT solver.
 *
 * PROVED_UNSAT: The negation of our financial safety invariants is UNSATISFIABLE.
 *               This represents a rigorous mathematical proof that NO violation can occur.
 *
 * VIOLATED_SAT: The violation condition is SATISFIABLE.
 *               The solver found an input assignment that breaks financial invariants.
 */
public enum ProofStatus {
    PROVED_UNSAT,
    VIOLATED_SAT,
    TIMEOUT,
    SOLVER_ERROR
}
