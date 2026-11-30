package com.paypulse.frontier.sce.model;

public enum RailType {
    RTGS_INSTITUTIONAL,       // High-value, zero-counterparty risk (e.g. Fedwire, RBI RTGS, TARGET2)
    FAST_PAYMENT_SYSTEM,      // High-throughput, sub-second (e.g. FedNow, UPI, SEPA Instant)
    DLT_PROGRAMMABLE_CBDC,    // Smart-contract atomic DvP/PvP (Hyperledger Besu, Canton, Onyx)
    BRIDGELESS_CLIP_LEDGER    // Sovereign cross-border ledger via CLIP attestation (no bridge token)
}
