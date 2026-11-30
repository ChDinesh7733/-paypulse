-- V2__seed_demo_escrow.sql
-- Seed demonstration active escrow for autonomous agent computation

INSERT INTO proof_escrows (
    escrow_id,
    idempotency_key,
    agent_account,
    provider_account,
    amount_usd,
    input_commitment,
    verifying_key_hex,
    status,
    created_epoch_ms,
    expiry_epoch_ms,
    released_epoch_ms,
    refunded_epoch_ms,
    submitted_output,
    submitted_salt,
    submitted_proof_hex,
    release_tx_id,
    correlation_id
) VALUES (
    'ESCROW-DEMO-AGENT-01',
    'IDEM-ESCROW-SEED-001',
    'AGENT-ALPHA-BUYER',
    'PROVIDER-GPU-CLUSTER-09',
    2500.0000,
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    '0488a1b2c3d4e5f678901234567890abcdef1234567890abcdef1234567890abcdef',
    'LOCKED',
    1795000000000,
    1895000000000,
    NULL,
    NULL,
    NULL,
    NULL,
    NULL,
    NULL,
    'CORR-SEED-ESCROW'
);
