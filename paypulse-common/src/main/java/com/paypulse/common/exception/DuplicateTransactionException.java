package com.paypulse.common.exception;

/**
 * Thrown when an idempotency violation or duplicate transaction attempt is detected.
 */
public class DuplicateTransactionException extends PayPulseException {

    public DuplicateTransactionException(String idempotencyKey) {
        super("DUPLICATE_TRANSACTION", 
              String.format("Duplicate request detected for idempotency key [%s]", idempotencyKey));
    }

    public DuplicateTransactionException(String idempotencyKey, String message) {
        super("DUPLICATE_TRANSACTION", message);
    }
}
