package com.paypulse.common.exception;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Thrown when a wallet balance is inadequate to execute a debit or transfer.
 */
public class InsufficientBalanceException extends PayPulseException {

    public InsufficientBalanceException(UUID walletId, BigDecimal requested, BigDecimal available) {
        super("INSUFFICIENT_BALANCE", 
              String.format("Wallet [%s] has insufficient balance. Requested: %s, Available: %s", 
                            walletId, requested, available));
    }

    public InsufficientBalanceException(String message) {
        super("INSUFFICIENT_BALANCE", message);
    }
}
