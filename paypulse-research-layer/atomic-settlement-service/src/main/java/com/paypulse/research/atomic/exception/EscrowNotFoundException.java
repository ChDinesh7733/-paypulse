package com.paypulse.research.atomic.exception;

public class EscrowNotFoundException extends RuntimeException {
    public EscrowNotFoundException(String message) {
        super(message);
    }
}
