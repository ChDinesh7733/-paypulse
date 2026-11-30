-- V1__create_batch_pq_schema.sql
-- Merkle Batch Aggregation & Post-Quantum (ML-DSA-65 FIPS 204) Signature Schema

CREATE TABLE pq_payment_batches (
    batch_id VARCHAR(64) PRIMARY KEY,
    batch_seq BIGINT NOT NULL UNIQUE,
    payment_count INT NOT NULL,
    total_volume_usd NUMERIC(19, 4) NOT NULL,
    merkle_root_hex VARCHAR(64) NOT NULL,
    pq_signature_hex TEXT NOT NULL,
    authority_public_key_hex TEXT NOT NULL,
    pq_algorithm VARCHAR(32) NOT NULL,              -- ML_DSA_65_FIPS_204
    status VARCHAR(32) NOT NULL,                    -- BATCHED, SIGNED, DISPATCHED, SETTLED
    created_epoch_ms BIGINT NOT NULL,
    dispatched_epoch_ms BIGINT,
    rail VARCHAR(32) NOT NULL,                      -- FEDNOW, ACH, INTERNAL_BOOK
    correlation_id VARCHAR(64)
);

CREATE INDEX idx_batch_status ON pq_payment_batches(status);
CREATE INDEX idx_batch_seq ON pq_payment_batches(batch_seq);

CREATE TABLE pq_batched_payments (
    payment_id VARCHAR(64) PRIMARY KEY,
    batch_id VARCHAR(64) NOT NULL,
    leaf_index INT NOT NULL,
    leaf_hash VARCHAR(64) NOT NULL,
    debtor_account VARCHAR(64) NOT NULL,
    creditor_account VARCHAR(64) NOT NULL,
    amount_usd NUMERIC(19, 4) NOT NULL,
    rail VARCHAR(32) NOT NULL,
    created_epoch_ms BIGINT NOT NULL,
    CONSTRAINT fk_payment_batch FOREIGN KEY (batch_id) REFERENCES pq_payment_batches(batch_id)
);

CREATE INDEX idx_payment_batch_id ON pq_batched_payments(batch_id);

CREATE TABLE pq_outbox_events (
    outbox_id VARCHAR(64) PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,                -- BATCH_SIGNED_PQ, RAIL_DISPATCH_ACK
    payload TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,                    -- PENDING, DISPATCHED, FAILED
    created_epoch_ms BIGINT NOT NULL,
    processed_epoch_ms BIGINT,
    correlation_id VARCHAR(64)
);

CREATE INDEX idx_outbox_status ON pq_outbox_events(status);
