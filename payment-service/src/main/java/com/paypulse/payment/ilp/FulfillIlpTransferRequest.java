package com.paypulse.payment.ilp;

/**
 * Request payload containing the SHA-256 pre-image secret to fulfill an Interledger packet.
 */
public record FulfillIlpTransferRequest(
        String packetId,
        String preimageHex
) {
}
