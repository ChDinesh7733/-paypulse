# PayPulse Institutional IAM: Role & Permission Matrix (Phase 2)

## 1. Overview
PayPulse employs an institutional-grade Identity and Access Management (IAM) architecture designed for zero-trust financial settlements. The system strictly isolates interactive human sessions from autonomous AI agent delegations.

---

## 2. Password Hashing Specification (RFC 9106)

Passwords are never stored in plaintext. Passwords are salted with 16 bytes of cryptographically secure random bytes and hashed using **Argon2id** (hybrid mode resisting both GPU/ASIC brute-forcing and cache-timing side channels).

| Parameter | Value | Rationale |
| :--- | :---: | :--- |
| **Algorithm** | **Argon2id** | Hybrid data-dependent and data-independent memory access (RFC 9106) |
| **Memory Cost ($m$)** | **$65,536\,\text{KiB}$ ($64\,\text{MiB}$)** | Prevents cost-effective parallel ASIC / FPGA memory fabrication |
| **Time Cost ($t$)** | **$3$ iterations** | Balances high computational work factor with interactive latency SLA |
| **Parallelism ($p$)** | **$4$ lanes / threads** | Saturates modern multi-core institutional server hardware |
| **Salt Length** | **$16$ bytes** | Unique per-user salt generated via CSPRNG (`os.urandom`) |
| **Hash Length** | **$32$ bytes** | 256-bit cryptographic digest output |

---

## 3. Token Lifecycle & Key Rotation

1. **Short-Lived Access Token (JWT)**:
   - **Lifespan**: 15 minutes (`900` seconds).
   - **Signature**: HMAC-SHA256 (`HS256`) signed with active Key ID (`kid: kid_2026_q4_primary`).
   - **Key ID Support**: Verifier dynamically looks up the secret by `kid`, supporting seamless key rollover from `kid_2026_q3_rotation` without invalidating active sessions.
   - **Claims Payload**:
     ```json
     {
       "sub": "usr_merchant",
       "role": "MERCHANT",
       "permissions": ["send:money", "view:own_account", "create:invoice"],
       "iss": "paypulse.finance",
       "aud": "paypulse-platform",
       "kid": "kid_2026_q4_primary",
       "jti": "jti_4c81a29f8c12",
       "iat": 1732780000,
       "exp": 1732780900
     }
     ```
2. **Rotating Refresh Token**:
   - **Lifespan**: 7 days.
   - **Transport**: Stored exclusively in an `httpOnly`, `Secure`, `SameSite=Strict` cookie (`paypulse_refresh_token`).
   - **Rotation**: On every refresh request (`POST /api/v1/auth/refresh`), the presented token is invalidated and a fresh refresh token is issued in the same token family.
   - **Replay Attack Detection**: If an already-consumed refresh token is re-presented by an adversary, the entire token family is immediately revoked, forcing re-authentication.

---

## 4. Rate Limiting, Lockout & Anti-Enumeration

- **Attempt Threshold**: 5 consecutive failed attempts per `{account, ip_address}` within a 15-minute sliding window.
- **Lockout Policy**: On the 5th failed attempt, the account is locked for **15 minutes** (`900` seconds).
- **HTTP Response**: Returns `429 Too Many Requests` with the standard header `Retry-After: 900`.
- **Anti-Enumeration Protection**:
  - Non-existent accounts return the exact same generic error: `"Invalid credentials or unauthorized security token."`
  - To prevent timing-based user enumeration, the server executes a pre-computed dummy Argon2id verification when a user identifier is not found, ensuring indistinguishable response latency (~15ms).

---

## 5. Formal Role & Permission Matrix

| Role | Permitted Actions (`permissions`) | Restricted Actions | Session Type |
| :--- | :--- | :--- | :--- |
| **`MERCHANT`** | `send:money`<br>`view:own_account`<br>`create:invoice` | Cannot read full ledger or approve dual-control transactions | Interactive Web UI |
| **`AUDITOR`** | `read:ledger`<br>`verify:merkle_root`<br>`view:audit_logs`<br>`view:recon` | Cannot initiate or approve money transfers | Interactive Web UI (WORM Read-Only) |
| **`MAKER`** | `initiate:payment`<br>`view:own_account` | Cannot approve high-value payments ($> ₹50,000$) | Interactive Web UI |
| **`CHECKER`** | `approve:dual_control`<br>`reject:dual_control`<br>`view:audit_logs` | Cannot approve transactions they initiated themselves (**Four-Eyes Principle**) | Interactive Web UI |
| **`MAKER_ADMIN` / `ADMIN`** | All permissions, user management, chaos configuration, policy hot-reload | Cannot self-approve transactions they initiated (**Four-Eyes Principle**) | Interactive Web UI |
| **`AI_AGENT`** | `agent:mandate_execute`<br>`read:price_feed` | **Strictly prohibited from interactive UI login sessions** | Machine Token Only (Biscuit / Macaroon) |

---

## 6. Seeded Demo Accounts (Pre-Hashed, Zero Plaintext)

| Identifier | Email | Role | Demo Password | MFA / Hardware Key |
| :--- | :--- | :--- | :--- | :--- |
| `usr_merchant` | `merchant@paypulse.finance` | `MERCHANT` | `MerchantPass2026!` | Disabled |
| `usr_auditor` | `auditor@paypulse.finance` | `AUDITOR` | `AuditorPass2026!` | Disabled |
| `usr_admin` | `admin@paypulse.finance` | `MAKER_ADMIN` | `AdminPass2026!` | **Enabled (TOTP & Passkeys)** |
| `usr_maker_99` | `maker@paypulse.finance` | `MAKER` | `MakerPass2026!` | Disabled |
| `usr_checker_01` | `checker@paypulse.finance` | `CHECKER` | `CheckerPass2026!` | Disabled |
| `agent_procurement` | `agent@machines.paypulse.finance` | `AI_AGENT` | *N/A (Machine Token Only)* | Attenuable Biscuit Token |
