package com.paypulse.common.exception;

/**
 * Thrown when a distributed transaction Saga orchestration step fails,
 * triggering compensating transactions.
 */
public class SagaExecutionException extends PayPulseException {

    private final String sagaId;
    private final String failedStep;

    public SagaExecutionException(String sagaId, String failedStep, String message) {
        super("SAGA_EXECUTION_ERROR", 
              String.format("Saga [%s] failed at step [%s]: %s", sagaId, failedStep, message));
        this.sagaId = sagaId;
        this.failedStep = failedStep;
    }

    public SagaExecutionException(String sagaId, String failedStep, String message, Throwable cause) {
        super("SAGA_EXECUTION_ERROR", 
              String.format("Saga [%s] failed at step [%s]: %s", sagaId, failedStep, message), cause);
        this.sagaId = sagaId;
        this.failedStep = failedStep;
    }

    public String getSagaId() {
        return sagaId;
    }

    public String getFailedStep() {
        return failedStep;
    }
}
