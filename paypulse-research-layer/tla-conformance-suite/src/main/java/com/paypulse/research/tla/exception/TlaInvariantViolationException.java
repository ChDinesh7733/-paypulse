package com.paypulse.research.tla.exception;

import lombok.Getter;

@Getter
public class TlaInvariantViolationException extends RuntimeException {
    private final String invariantName;

    public TlaInvariantViolationException(String invariantName, String message) {
        super(String.format("[%s] Formal TLA+ Invariant Violated: %s", invariantName, message));
        this.invariantName = invariantName;
    }
}
