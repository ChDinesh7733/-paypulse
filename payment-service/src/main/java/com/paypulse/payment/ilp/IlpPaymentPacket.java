package com.paypulse.payment.ilp;

import java.math.BigDecimal;
import java.util.List;

/**
 * Record representing an end-to-end W3C / RFC 4204 Interledger Payment Packet.
 */
public record IlpPaymentPacket(
        String packetId,
        String originatorAddress,
        String destinationAddress,
        String conditionHashHex,
        String preimageHex,
        BigDecimal totalSourceAmount,
        String sourceCurrency,
        BigDecimal destinationAmount,
        String destinationCurrency,
        BigDecimal totalConnectorFees,
        List<IlpHopRecord> hops,
        long createdAtEpochMs,
        String status
) {
}
