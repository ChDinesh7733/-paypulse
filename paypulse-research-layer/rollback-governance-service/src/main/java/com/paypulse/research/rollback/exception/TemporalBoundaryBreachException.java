package com.paypulse.research.rollback.exception;

public class TemporalBoundaryBreachException extends RuntimeException {
    public TemporalBoundaryBreachException(String message) {
        super(message);
    }
}
