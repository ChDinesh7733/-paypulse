package com.paypulse.research.rollback.exception;

public class InvalidAttestationSignatureException extends RuntimeException {
    public InvalidAttestationSignatureException(String message) {
        super(message);
    }
}
