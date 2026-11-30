-- V1__create_tla_payment_schema.sql
-- Formally Verified TLA+ Payment Lifecycle State Machine Schema

CREATE TABLE tla_payments (
    payment_id VARCHAR(64) PRIMARY KEY,
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    debtor_account VARCHAR(64) NOT NULL,
    creditor_account VARCHAR(64) NOT NULL,
    amount_usd NUMERIC(19, 4) NOT NULL,
    state VARCHAR(32) NOT NULL,              -- INIT, AUTHORIZED, CAPTURED, SETTLED, FAILED, REFUNDED, CHARGEBACK
    auth_expired BOOLEAN NOT NULL DEFAULT FALSE,
    capture_count INT NOT NULL DEFAULT 0,
    auth_expiry_epoch_ms BIGINT NOT NULL,
    created_epoch_ms BIGINT NOT NULL,
    updated_epoch_ms BIGINT NOT NULL,
    settled_epoch_ms BIGINT,
    correlation_id VARCHAR(64)
);

CREATE INDEX idx_tla_payments_state ON tla_payments(state);
CREATE INDEX idx_tla_payments_expiry ON tla_payments(auth_expiry_epoch_ms);

CREATE TABLE tla_payment_transitions (
    transition_id VARCHAR(64) PRIMARY KEY,
    payment_id VARCHAR(64) NOT NULL,
    from_state VARCHAR(32) NOT NULL,
    to_state VARCHAR(32) NOT NULL,
    action VARCHAR(64) NOT NULL,
    transition_epoch_ms BIGINT NOT NULL,
    invariant_check_passed BOOLEAN NOT NULL,
    correlation_id VARCHAR(64),
    CONSTRAINT fk_trans_payment FOREIGN KEY (payment_id) REFERENCES tla_payments(payment_id)
);

CREATE INDEX idx_trans_payment_id ON tla_payment_transitions(payment_id);
