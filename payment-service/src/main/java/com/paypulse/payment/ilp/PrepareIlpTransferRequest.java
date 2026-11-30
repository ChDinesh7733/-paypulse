package com.paypulse.payment.ilp;

import java.math.BigDecimal;

/**
 * Request payload to prepare an atomic multi-hop Interledger transfer.
 */
public record PrepareIlpTransferRequest(
        String originatorAddress,
        String destinationAddress,
        BigDecimal amount,
        String sourceCurrency,
        String destinationCurrency
) {
}
