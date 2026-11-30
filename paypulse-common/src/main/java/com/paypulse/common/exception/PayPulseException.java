package com.paypulse.common.exception;

import java.time.Instant;

/**
 * Root domain exception for all PayPulse platform errors.
 */
public class PayPulseException extends RuntimeException {

    private final String errorCode;
    private final Instant timestamp;

    public PayPulseException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.timestamp = Instant.now();
    }

    public PayPulseException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.timestamp = Instant.now();
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
