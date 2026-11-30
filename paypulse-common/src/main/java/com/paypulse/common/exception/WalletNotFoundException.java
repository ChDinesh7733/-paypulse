package com.paypulse.common.exception;

import java.util.UUID;

/**
 * Thrown when a queried or targeted wallet does not exist in the ledger system.
 */
public class WalletNotFoundException extends PayPulseException {

    public WalletNotFoundException(UUID walletId) {
        super("WALLET_NOT_FOUND", String.format("Wallet [%s] does not exist", walletId));
    }

    public WalletNotFoundException(String message) {
        super("WALLET_NOT_FOUND", message);
    }
}
