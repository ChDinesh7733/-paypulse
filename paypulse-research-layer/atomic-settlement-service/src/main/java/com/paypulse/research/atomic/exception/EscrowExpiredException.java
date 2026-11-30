package com.paypulse.research.atomic.exception;

public class EscrowExpiredException extends RuntimeException {
    public EscrowExpiredException(String message) {
        super(message);
    }
}
