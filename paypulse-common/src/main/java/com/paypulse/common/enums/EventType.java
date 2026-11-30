package com.paypulse.common.enums;

/**
 * Types of asynchronous event messages streamed over Kafka topics.
 */
public enum EventType {
    PAYMENT_INITIATED,
    PAYMENT_COMPLETED,
    PAYMENT_FAILED,
    PAYMENT_COMPENSATED,
    WALLET_DEBITED,
    WALLET_CREDITED,
    SETTLEMENT_PROCESSED
}
