-- ==============================================================================
-- PayPulse Research Layer - Stage B (F4: Risk-Bounded Rollback Governance)
-- Flyway Migration V1: Rollback Governance Schema
-- ==============================================================================

CREATE TABLE rollback_policies (
    policy_id VARCHAR(64) PRIMARY KEY,
    version VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    policy_yaml VARCHAR(4000) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE rollback_requests (
    request_id VARCHAR(64) PRIMARY KEY,
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    trigger_authority VARCHAR(64) NOT NULL,
    condition_code VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL,
    attestation_payload_hex VARCHAR(4000) NOT NULL,
    attestation_signature_hex VARCHAR(128) NOT NULL,
    authority_public_key_hex VARCHAR(64) NOT NULL,
    amount_usd NUMERIC(19, 4) NOT NULL,
    debtor_account VARCHAR(64) NOT NULL,
    creditor_account VARCHAR(64) NOT NULL,
    outcome_pathway VARCHAR(32) NOT NULL,
    compensation_tx_id VARCHAR(64),
    adjudication_case_id VARCHAR(64),
    rejection_reason VARCHAR(512),
    is_idempotent_replayed BOOLEAN DEFAULT FALSE,
    created_epoch_ms BIGINT NOT NULL,
    correlation_id VARCHAR(64) NOT NULL
);
CREATE INDEX idx_rollback_requests_idempotency ON rollback_requests(idempotency_key);

CREATE TABLE saga_compensations (
    compensation_id VARCHAR(64) PRIMARY KEY,
    rollback_request_id VARCHAR(64) NOT NULL,
    reversal_amount_usd NUMERIC(19, 4) NOT NULL,
    source_account VARCHAR(64) NOT NULL,
    destination_account VARCHAR(64) NOT NULL,
    saga_status VARCHAR(32) NOT NULL,
    reversal_ledger_tx_id VARCHAR(64) NOT NULL,
    executed_epoch_ms BIGINT NOT NULL
);
CREATE INDEX idx_saga_compensations_request ON saga_compensations(rollback_request_id);
