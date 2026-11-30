package com.paypulse.common.enums;

/**
 * Saga step tracking status for distributed transaction orchestration.
 */
public enum SagaStepStatus {
    PENDING,
    STARTED,
    SUCCEEDED,
    FAILED,
    COMPENSATING,
    COMPENSATED
}
