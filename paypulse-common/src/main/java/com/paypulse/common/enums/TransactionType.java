package com.paypulse.common.enums;

/**
 * Domain transaction classifications supported by PayPulse.
 */
public enum TransactionType {
    WALLET_TOPUP,
    WALLET_WITHDRAWAL,
    P2P_TRANSFER,
    MERCHANT_PAYMENT,
    REFUND,
    COMPENSATION
}
