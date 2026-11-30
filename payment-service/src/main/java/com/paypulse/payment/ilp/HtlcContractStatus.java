package com.paypulse.payment.ilp;

/**
 * Lifecycle states of an individual Hash Time-Locked Contract (HTLC) in Interledger.
 */
public enum HtlcContractStatus {
    /** Collateral escrowed awaiting valid SHA-256 pre-image reveal before expiry */
    LOCKED,

    /** Pre-image revealed before timelock; funds released to recipient */
    FULFILLED,

    /** Timelock expired without pre-image reveal; funds refunded back to sender */
    EXPIRED_REFUNDED,

    /** Routing failure or manual cancellation before timelock */
    REVERTED
}
