-- V1__create_atomic_settlement_schema.sql
-- Proof-Gated Atomic Settlement (Agent Payments) Escrow State Machine Schema

CREATE TABLE proof_escrows (
    escrow_id VARCHAR(64) PRIMARY KEY,
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    agent_account VARCHAR(64) NOT NULL,
    provider_account VARCHAR(64) NOT NULL,
    amount_usd NUMERIC(19, 4) NOT NULL,
    input_commitment VARCHAR(64) NOT NULL,
    verifying_key_hex TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,              -- LOCKED, PROOF_SUBMITTED, RELEASED, EXPIRED, REFUNDED
    created_epoch_ms BIGINT NOT NULL,
    expiry_epoch_ms BIGINT NOT NULL,
    released_epoch_ms BIGINT,
    refunded_epoch_ms BIGINT,
    submitted_output TEXT,
    submitted_salt VARCHAR(64),
    submitted_proof_hex TEXT,
    release_tx_id VARCHAR(64),
    correlation_id VARCHAR(64)
);

CREATE INDEX idx_escrows_status ON proof_escrows(status);
CREATE INDEX idx_escrows_expiry ON proof_escrows(expiry_epoch_ms);

CREATE TABLE escrow_settlement_receipts (
    receipt_id VARCHAR(64) PRIMARY KEY,
    escrow_id VARCHAR(64) NOT NULL,
    recipient_account VARCHAR(64) NOT NULL,
    settled_amount_usd NUMERIC(19, 4) NOT NULL,
    settlement_epoch_ms BIGINT NOT NULL,
    settlement_type VARCHAR(32) NOT NULL,     -- PAYOUT_TO_PROVIDER, REFUND_TO_AGENT
    proof_digest VARCHAR(64) NOT NULL,
    tx_reference VARCHAR(64) NOT NULL,
    correlation_id VARCHAR(64),
    CONSTRAINT fk_receipt_escrow FOREIGN KEY (escrow_id) REFERENCES proof_escrows(escrow_id)
);

CREATE INDEX idx_receipt_escrow_id ON escrow_settlement_receipts(escrow_id);
