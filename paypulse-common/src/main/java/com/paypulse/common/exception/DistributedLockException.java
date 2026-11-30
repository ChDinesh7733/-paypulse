package com.paypulse.common.exception;

/**
 * Thrown when acquiring a distributed Redis lock fails (e.g., lock timeout / high contention).
 */
public class DistributedLockException extends PayPulseException {

    public DistributedLockException(String lockKey) {
        super("LOCK_ACQUISITION_FAILED", 
              String.format("Failed to acquire distributed lock for resource [%s] after configured wait timeout", lockKey));
    }

    public DistributedLockException(String lockKey, Throwable cause) {
        super("LOCK_ACQUISITION_FAILED", 
              String.format("Distributed locking error on key [%s]", lockKey), cause);
    }
}
