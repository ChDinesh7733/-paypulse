-- =============================================================================
-- PayPulse: Production PostgreSQL FinTech Schema & Immutability DDL
-- Database Systems: wallet_db, payment_db, audit_db
-- Compliance: Double-Entry Bookkeeping, Transactional Outbox, Append-Only Auditing
-- =============================================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- =============================================================================
-- 1. WALLET SERVICE (wallet_db)
-- =============================================================================

-- Table: Wallets (Multi-Currency Vaults)
CREATE TABLE IF NOT EXISTS wallets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0, -- Optimistic locking fencing token (@Version)
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_wallet_balance_positive CHECK (balance >= 0),
    CONSTRAINT chk_wallet_currency_iso CHECK (currency IN ('INR', 'USD', 'EUR', 'GBP', 'AED', 'SGD')),
    CONSTRAINT chk_wallet_status CHECK (status IN ('ACTIVE', 'FROZEN', 'SUSPENDED', 'CLOSED'))
);

CREATE INDEX idx_wallets_user_id ON wallets (user_id);
CREATE INDEX idx_wallets_status ON wallets (status) WHERE status = 'ACTIVE';

-- Table: Ledger Entries (Append-Only Double-Entry Journal Legs)
CREATE TABLE IF NOT EXISTS ledger_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_id UUID NOT NULL,
    wallet_id UUID NOT NULL REFERENCES wallets(id),
    entry_type VARCHAR(6) NOT NULL, -- 'DEBIT' or 'CREDIT'
    amount NUMERIC(19, 4) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    balance_after NUMERIC(19, 4) NOT NULL,
    merkle_leaf_hash VARCHAR(64) NOT NULL, -- SHA-256 cryptographic digest of entry state
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_ledger_entry_type CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_ledger_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_ledger_transaction_id ON ledger_entries (transaction_id);
CREATE INDEX idx_ledger_wallet_created ON ledger_entries (wallet_id, created_at DESC);
CREATE INDEX idx_ledger_merkle_hash ON ledger_entries (merkle_leaf_hash);

-- TRIGGER: Strict Append-Only Enforcement (Prevents UPDATE or DELETE)
CREATE OR REPLACE FUNCTION enforce_ledger_immutability()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'SECURITY CRITICAL: Mutation of ledger_entries is strictly forbidden. Financial records are immutable.';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_ledger_no_mutation ON ledger_entries;
CREATE TRIGGER trg_ledger_no_mutation
BEFORE UPDATE OR DELETE ON ledger_entries
FOR EACH ROW EXECUTE FUNCTION enforce_ledger_immutability();


-- =============================================================================
-- 2. PAYMENT SERVICE (payment_db)
-- =============================================================================

-- Table: Payment Orders (Saga Orchestration State Machine)
CREATE TABLE IF NOT EXISTS payment_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    source_wallet_id UUID NOT NULL,
    target_wallet_id UUID NOT NULL,
    amount NUMERIC(19, 4) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    saga_step VARCHAR(64) NOT NULL DEFAULT 'INITIATED',
    error_message TEXT,
    metadata JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_payment_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_payment_status CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'ROLLED_BACK'))
);

CREATE UNIQUE INDEX idx_payment_idempotency_key ON payment_orders (idempotency_key);
CREATE INDEX idx_payment_source_wallet ON payment_orders (source_wallet_id, created_at DESC);
CREATE INDEX idx_payment_status ON payment_orders (status);

-- Table: Transactional Outbox Events (Dual-Write Resolution to Kafka)
CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(64) NOT NULL, -- 'PAYMENT', 'WALLET', 'DISPUTE'
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(64) NOT NULL,     -- 'PAYMENT_INITIATED', 'PAYMENT_SETTLED', etc.
    partition_key VARCHAR(64) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- 'PENDING', 'PROCESSED', 'FAILED'
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSED', 'FAILED'))
);

-- PARTIAL INDEX: High-throughput polling index for Outbox Worker
CREATE INDEX idx_outbox_pending_poll 
ON outbox_events (created_at ASC) 
WHERE status = 'PENDING';

CREATE INDEX idx_outbox_aggregate ON outbox_events (aggregate_type, aggregate_id);


-- =============================================================================
-- 3. NOTIFICATION & AUDIT SERVICE (audit_db)
-- =============================================================================

-- Table: Audit Electronic Receipts (SHA-256 PDF Registry)
CREATE TABLE IF NOT EXISTS audit_receipts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL UNIQUE,
    sha256_digital_stamp VARCHAR(64) NOT NULL,
    pdf_storage_url TEXT,
    recipient_email VARCHAR(255),
    issued_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_audit_payment_id ON audit_receipts (payment_id);
CREATE INDEX idx_audit_sha256_stamp ON audit_receipts (sha256_digital_stamp);

-- Table: Webhook DLQ Logs
CREATE TABLE IF NOT EXISTS webhook_dlq_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL,
    merchant_id UUID NOT NULL,
    endpoint_url TEXT NOT NULL,
    signature_hmac VARCHAR(128) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 5,
    last_error TEXT,
    dlq_status VARCHAR(20) NOT NULL DEFAULT 'QUARANTINED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT chk_dlq_status CHECK (dlq_status IN ('QUARANTINED', 'RE_DRIVEN', 'DISCARDED'))
);

CREATE INDEX idx_webhook_dlq_merchant ON webhook_dlq_logs (merchant_id, created_at DESC);
