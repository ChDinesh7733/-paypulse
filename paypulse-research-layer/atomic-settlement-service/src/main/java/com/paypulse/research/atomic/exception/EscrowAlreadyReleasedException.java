package com.paypulse.research.atomic.exception;

public class EscrowAlreadyReleasedException extends RuntimeException {
    public EscrowAlreadyReleasedException(String message) {
        super(message);
    }
}
