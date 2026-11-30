package com.paypulse.common.exception;

/**
 * Thrown when payment settlement or authorization processing fails.
 */
public class PaymentFailedException extends PayPulseException {

    public PaymentFailedException(String message) {
        super("PAYMENT_FAILED", message);
    }

    public PaymentFailedException(String message, Throwable cause) {
        super("PAYMENT_FAILED", message, cause);
    }
}
