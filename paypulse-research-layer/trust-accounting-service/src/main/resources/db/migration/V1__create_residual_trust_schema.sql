-- ==============================================================================
-- PayPulse Research Layer - Stage A (F5: Residual Trust Accounting)
-- Flyway Migration V1: Core Residual Trust Schema
-- ==============================================================================

CREATE TABLE trust_properties (
    property_id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    category VARCHAR(64) NOT NULL,
    verification_type VARCHAR(16) NOT NULL,
    cryptographic_primitive VARCHAR(64),
    assumption_description VARCHAR(4000),
    risk_bearer VARCHAR(64) NOT NULL,
    exposure_bound_usd NUMERIC(19, 4) NOT NULL,
    review_expiry_epoch_ms BIGINT NOT NULL,
    audit_status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0
);

CREATE TABLE spent_nullifiers (
    nullifier_hash VARCHAR(64) PRIMARY KEY,
    commitment_hash VARCHAR(64) NOT NULL,
    spent_by_account VARCHAR(64) NOT NULL,
    amount_usd NUMERIC(19, 4) NOT NULL,
    tx_reference VARCHAR(64) NOT NULL,
    spent_epoch_ms BIGINT NOT NULL,
    correlation_id VARCHAR(64) NOT NULL
);
CREATE INDEX idx_spent_nullifiers_account ON spent_nullifiers(spent_by_account);

CREATE TABLE spending_authority_keys (
    authority_id VARCHAR(64) PRIMARY KEY,
    algorithm VARCHAR(32) NOT NULL,
    public_key_hex VARCHAR(128) NOT NULL,
    max_single_tx_limit_usd NUMERIC(19, 4) NOT NULL,
    valid_until_epoch_ms BIGINT NOT NULL,
    is_revoked BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE balance_band_commitments (
    commitment_id VARCHAR(64) PRIMARY KEY,
    participant_id VARCHAR(64) NOT NULL,
    commitment_hash VARCHAR(128) NOT NULL,
    band_lower_usd NUMERIC(19, 4) NOT NULL,
    band_upper_usd NUMERIC(19, 4) NOT NULL,
    is_valid BOOLEAN NOT NULL,
    verified_epoch_ms BIGINT NOT NULL
);
