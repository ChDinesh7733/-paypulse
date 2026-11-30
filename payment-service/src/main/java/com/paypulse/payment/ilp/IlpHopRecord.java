package com.paypulse.payment.ilp;

import java.math.BigDecimal;

/**
 * Record representing an individual ledger hop and its associated HTLC lock.
 */
public record IlpHopRecord(
        int hopIndex,
        String contractId,
        String ledgerId,
        String senderAddress,
        String receiverAddress,
        BigDecimal lockedAmount,
        String currency,
        BigDecimal connectorFee,
        long timelockEpochMs,
        HtlcContractStatus status,
        Long fulfilledAtEpochMs
) {
}
