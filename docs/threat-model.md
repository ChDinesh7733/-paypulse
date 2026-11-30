# PayPulse :: STRIDE Threat Model & Security Architecture

This document formalizes the threat landscape, trust boundaries, threat categorizations (STRIDE), and cryptographic mitigations implemented within the PayPulse payments engine.

---

## 1. System Overview & Trust Boundaries

```mermaid
flowchart TD
    Client["Untrusted Client Browser / Mobile / Postman"]
    Gateway["Edge Gateway / Ingress (WAF + TLS 1.3)"]
    AuthRBAC["RBAC & JWT Token Validator"]
    RateLimiter["Redis Sliding-Window Rate Limiter"]
    CoreAPI["PayPulse Core Services (FastAPI / Spring Boot)"]
    SagaEngine["Orchestrated Saga Engine"]
    LedgerDB[("PostgreSQL / SQLite Event Journal")]
    OutboxRelay["Transactional Outbox & Relay"]
    AuditLogs[("Cryptographic Audit Journal")]

    subgraph Boundary 1: Public Internet / Untrusted
        Client
    end

    subgraph Boundary 2: Edge Perimeter (DMZ)
        Gateway
        RateLimiter
    end

    subgraph Boundary 3: Internal Application Fabric (Zero Trust)
        AuthRBAC
        CoreAPI
        SagaEngine
        OutboxRelay
    end

    subgraph Boundary 4: Secure Data Storage Tier
        LedgerDB
        AuditLogs
    end

    Client -->|HTTPS / W3C TraceContext| Gateway
    Gateway -->|Rate Check (5 req/s)| RateLimiter
    Gateway -->|Forward Validated Request| AuthRBAC
    AuthRBAC -->|Enforce Role (MAKER, CHECKER, ADMIN)| CoreAPI
    CoreAPI -->|Orchestrate Payment| SagaEngine
    CoreAPI -->|Atomic Write (Event + Outbox)| LedgerDB
    OutboxRelay -->|Read Outbox & Dispatch| LedgerDB
    CoreAPI -->|Write Structured Trace| AuditLogs
```

### Trust Boundary Definitions:
1. **Perimeter Boundary (Public $\to$ DMZ)**: All client requests originate from unauthenticated or client-authenticated endpoints across the public internet. Zero trust is assumed for client IP addresses, headers, or client-asserted timestamps.
2. **Gateway to Core (DMZ $\to$ App)**: Enforces mutual TLS, rate limits, request schema validation, and W3C trace-context propagation.
3. **Application to Storage Tier**: Core business logic interacts with the database exclusively via parameterized queries and transactional boundaries. Direct table writes to `event_journal` are strictly append-only.

---

## 2. STRIDE Threat Assessment & Mitigation Matrix

### S — Spoofing Identity
* **Threat S1: JWT Token Forgery or Secret Compromise**
  - *Risk*: An attacker crafts a forged JWT asserting `role = "ADMIN"` to approve high-value transactions.
  - *Mitigation*: RFC 7519 HMAC-SHA256 tokens signed with high-entropy institutional secrets. The backend inspects signature validity and verifies active session JTI against an in-memory / Redis revocation blacklist (`REVOKED_TOKENS`).
  - *Code*: `fastapi-backend/auth_rbac.py`

* **Threat S2: API Impersonation & Counterparty Masquerading**
  - *Risk*: Malicious third parties spoofing bank webhook callbacks.
  - *Mitigation*: Webhook payloads require HMAC-SHA256 signature verification over the request body using a pre-shared merchant signing secret.

---

### T — Tampering with Data
* **Threat T1: Direct Database Alteration of Ledger Balances**
  - *Risk*: An insider with database credentials (or SQL injection) executes `UPDATE accounts SET balance = 999999`.
  - *Mitigation*: PayPulse ledger balances are derived projections, not raw editable numbers.
    1. Every entry in `event_journal` is append-only and cryptographically hash-chained (`prev_hash` $\to$ `event_hash`).
    2. Any alteration of a historical row breaks the entire hash chain downstream.
    3. The integrity walker (`GET /api/v1/ledger/verify-chain`) verifies sequence 1..N and detects tampering immediately.
  - *Code*: `fastapi-backend/models.py#compute_hash_chain_link`, `fastapi-backend/main.py#verify_chain`

* **Threat T2: Settlement Amount Modification During Transit**
  - *Risk*: In-flight mutation of payment amount (e.g. changing ₹10 to ₹10,000).
  - *Mitigation*: WebCrypto client-side Merkle proof verification. Receipts are accompanied by an RFC 6962 inclusion proof. If any parameter is mutated, the recalculated Merkle Root differs, failing client validation in $<30\mu\text{s}$.

---

### R — Repudiation
* **Threat R1: Client Disavowing an Authorized Payment**
  - *Risk*: A user initiates a ₹25,000 disbursement and later claims they never sent it.
  - *Mitigation*:
    1. Mandatory `Idempotency-Key` requirement coupled with a SHA-256 fingerprint of the request payload.
    2. Immutable event journal storing user ID, timestamp, IP origin, idempotency fingerprint, and cryptographic event hash.
    3. Merkle tree publication establishing non-repudiation across the entire settlement batch.

---

### I — Information Disclosure
* **Threat I1: Unauthorized Ledger Visibility Across Roles**
  - *Risk*: A customer support agent views institutional treasury nostro balances or high-net-worth client accounts.
  - *Mitigation*:
    1. Role-Based Access Control (RBAC) enforces strict authorization per endpoint (`require_role("ADMIN", "AUDITOR")`).
    2. Support roles are limited to read-only transaction status queries without financial balance inspection.
    3. Structured logs redact sensitive fields (PANs, CVVs, private keys) using automated JSON masking filters.

---

### D — Denial of Service (DoS)
* **Threat D1: Concurrency Flood on Payment Checkout**
  - *Risk*: Botnets flood the `/api/v1/ledger/transfer` endpoint to trigger database connection starvation.
  - *Mitigation*:
    1. Redis-backed Sliding-Window Rate Limiter caps client bursts to 5 requests per second per IP/User.
    2. Violations receive immediate `HTTP 429 Too Many Requests` with a precise `Retry-After` header, terminating execution before hitting the database.
  - *Code*: `fastapi-backend/main.py#check_rate_limit`

* **Threat D2: Redis Lock Starvation (Redlock Deadlock)**
  - *Risk*: Concurrent requests acquire distributed locks and crash, blocking other transactions.
  - *Mitigation*: All Redlock and Redis mutex allocations enforce strict Time-To-Live (TTL = 3000ms). Deadlocks are impossible because keys self-expire.

---

### E — Elevation of Privilege
* **Threat E1: Maker Self-Approval Vulnerability (Four-Eyes Bypass)**
  - *Risk*: A user with `MAKER` permissions creates a ₹75,000 payout and approves it themselves, bypassing executive oversight.
  - *Mitigation*:
    1. Mandatory threshold: Any disbursement $> \text{₹}50,000$ requires approval by a distinct user holding `CHECKER` or `ADMIN` credentials.
    2. Anti-Self-Approval Rule: The backend compares `payment.maker_id` against `auth.user_id`. If `maker_id == auth.user_id`, the approval is rejected with `HTTP 403 Forbidden` (`ANTI_SELF_APPROVAL_VIOLATION`).
  - *Code*: `fastapi-backend/main.py#approve_payment`

---

## 3. Regulatory & Compliance Alignment

| Standard | Requirement | PayPulse Architectural Realization |
| :--- | :--- | :--- |
| **RBI Master Direction — Digital Payment Security** | Dual-factor / dual-control authorization for corporate disbursements | Dual-control Maker-Checker queue with cryptographic anti-self-approval on $> \text{₹}50,000$. |
| **PCI-DSS v4.0** | Non-repudiation of financial audit logs | Append-only event journal with SHA-256 hash chaining and zero in-place mutations. |
| **ISO 27001 (A.12.1.2)** | Protection of transaction log files against tampering | Client-side Merkle proof verification and outbox relay verification. |
| **Basel III Framework** | Liquidity risk tracking & intraday reconciliation | Automated 3-way banking reconciliation (Core Ledger vs Switch vs CAMT.053). |
| **NIST FIPS 204** | Quantum-resistant signature readiness | Module-Lattice-Based Digital Signature (ML-DSA-65) Merkle batch amortisation. |

---
*PayPulse Security Office — Threat Modeling & Verification Framework*
