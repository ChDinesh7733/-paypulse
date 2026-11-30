-- ==============================================================================
-- PayPulse Research Layer - Stage A (F5: Residual Trust Accounting)
-- Flyway Migration V2: Seed Honest Residual Trust Registry & Initial Keys
-- ==============================================================================

-- 1. Proven Cryptographic Properties
INSERT INTO trust_properties (
    property_id, name, category, verification_type, cryptographic_primitive,
    assumption_description, risk_bearer, exposure_bound_usd, review_expiry_epoch_ms, audit_status
) VALUES 
(
    'PROP-DOUBLE-SPEND',
    'Cryptographic Replay & Double-Spend Prevention',
    'CONSENSUS',
    'PROVEN',
    'SHA256_NULLIFIER_ACCUMULATOR',
    NULL,
    'NONE_MATHEMATICAL',
    0.0000,
    2000000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-SPEND-AUTHORITY',
    'Non-Repudiable Spending Authority Authorization',
    'AUTHORIZATION',
    'PROVEN',
    'ED25519_DIGITAL_SIGNATURE',
    NULL,
    'NONE_MATHEMATICAL',
    0.0000,
    2000000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-BALANCE-BAND',
    'Intraday Supervisory Balance-Band Solvency',
    'SOLVENCY',
    'PROVEN',
    'COMMITMENT_RANGE_PROOF',
    NULL,
    'NONE_MATHEMATICAL',
    0.0000,
    2000000000000,
    'ACTIVE_VALIDATED'
);

-- 2. Honest Institutional Trust Assumptions (Residual Trust)
INSERT INTO trust_properties (
    property_id, name, category, verification_type, cryptographic_primitive,
    assumption_description, risk_bearer, exposure_bound_usd, review_expiry_epoch_ms, audit_status
) VALUES 
(
    'PROP-TX-ORDERING',
    'Transaction Sequencing & Anti-Front-Running Order',
    'ORDERING',
    'TRUSTED',
    NULL,
    'AWS Aurora PostgreSQL sequential WAL order is honest and not re-ordered, delayed, or front-run by infrastructure.',
    'SETTLEMENT_BANK',
    25000000.0000,
    1798000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-OPERATOR-VISIBILITY',
    'Confidential Intraday Float & Memo Non-Inspection',
    'PRIVACY',
    'TRUSTED',
    NULL,
    'Internal database administrators and cloud DevOps staff cannot collude to inspect or alter in-memory plaintext transaction memos in logs or memory dumps.',
    'PLATFORM_RESERVE',
    10000000.0000,
    1795000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-CENSORSHIP-SURFACE',
    'Network Routing & Clearing Egress Censorship Resistance',
    'CONSENSUS',
    'TRUSTED',
    NULL,
    'Cloud infrastructure and tier-1 ISP gateways will not unilaterally censor or sever network routes to sanctioned clearing participants without legal due process.',
    'MERCHANT_FLOAT',
    5000000.0000,
    1799000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-COUNTERPARTY-LEAK',
    'Correspondent Metadata & Intermediary KYC Privacy',
    'PRIVACY',
    'TRUSTED',
    NULL,
    'Correspondent banking API proxies and mTLS gateways do not leak confidential KYC and beneficiary identities across unencrypted side-channels.',
    'ENTERPRISE_CLIENTS',
    50000000.0000,
    1797000000000,
    'ACTIVE_VALIDATED'
),
(
    'PROP-NON-EXPIRING-PRIVILEGES',
    'Master Cryptographic Key Custody & HSM Privilege Revocation',
    'AUTHORIZATION',
    'TRUSTED',
    NULL,
    'Root signing keys in CloudHSM have not been cloned or preserved by former key custodians with stale or un-rotated administrative privileges.',
    'CENTRAL_CLEARINGHOUSE',
    100000000.0000,
    1794000000000,
    'ACTIVE_VALIDATED'
);

-- 3. Seeded Active Spending Authority Key for Institutional Testing
INSERT INTO spending_authority_keys (
    authority_id, algorithm, public_key_hex, max_single_tx_limit_usd, valid_until_epoch_ms, is_revoked
) VALUES (
    'AUTH-TREASURY-01',
    'ED25519',
    '3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c',
    5000000.0000,
    2000000000000,
    FALSE
);
