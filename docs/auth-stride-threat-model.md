# PayPulse Enterprise IAM: STRIDE Threat Model & Security Hardening
**Document Version:** 1.0.0 (Production Review)  
**Standard:** Microsoft STRIDE Threat Modeling Framework / RFC 9106 / W3C WebAuthn Level 3 / NIST SP 800-63B  
**Target:** Institutional Settlement Engine Zero-Trust IAM Enclave  

---

## 1. System Overview & Trust Boundaries

The PayPulse Enterprise IAM architecture authenticates institutional actors (Merchants, Compliance Auditors, Treasury Officers, and Autonomous AI Agents) accessing multi-million-rupee settlement rails. 

### Data Flow Diagram & Trust Boundaries

```
[ Institutional Browser / Client ]
              |
====== TRUST BOUNDARY 1: Public Internet / Edge Ingress ======
              | (TLS 1.3, Anti-CSRF, Strict-Transport-Security, X-Frame-Options: DENY)
              v
[ FastAPI Enterprise IAM Gateway & Reverse Proxy ]
   |                  |                       |
   | (Argon2id)       | (AES-256-GCM)         | (HMAC-SHA256 Chained)
   v                  v                       v
[ User Directory ] [ MFA / Passkey Store ] [ Capability Mandate Engine ]
   |                  |                       |
====== TRUST BOUNDARY 2: Protected Internal Enclave ======
   |                  |                       |
   +------------------+-----------------------+
                      |
                      v
          [ Redis Session Cache & TTL ]
          - Sliding-Window Rate Limiter (5 attempts / 15m)
          - JTI & Token Family Revocation Blacklist
          - Session Risk History & Geo-Velocity Cache
          - Mandate Revocation Store
```

---

## 2. STRIDE Threat Assessment & Countermeasures

| Threat Category | Threat Description | Attack Vector | PayPulse Mitigation & Invariant | Verification Test |
| :--- | :--- | :--- | :--- | :--- |
| **Spoofing (S)** | Credential guessing / brute-force attacks | High-speed dictionary or credential stuffing attack against login endpoint. | **Argon2id** password hashing ($m=65536\,\text{KiB}, t=3, p=4$) + **Redis sliding-window rate limiter** (5 failures $\to$ 15m lockout with HTTP 429 & `Retry-After: 900`). | `test_phase2_core_auth.py::test_04_rate_limiting_and_lockout` |
| **Spoofing (S)** | WebAuthn cloned authenticator attack | Adversary clones hardware security key state and replays assertion signature. | **Monotonic Signature Counter Enforcement**: Stored credential tracks `sign_count`. If assertion reports $C_{\text{new}} \le C_{\text{stored}}$, request is rejected as `CLONED_AUTHENTICATOR_DETECTED`. | `test_phase3_mfa_passkeys.py::test_14_cloned_authenticator_counter_rollback` |
| **Spoofing (S)** | Phishing & credential interception | Adversary proxies user through malicious domain to harvest credentials. | **FIDO2 / WebAuthn Origin Binding**: Authenticator signs cryptographic challenge bound to relying party domain (`rp_id`). The browser cryptographic subsystem refuses to sign for rogue origins. | `test_phase3_mfa_passkeys.py::test_11_webauthn_reg_options` |
| **Tampering (T)** | Capability Token Scope Escalation | Token holder attempts to loosen caveat (e.g. increase spending cap from ₹5,000 to ₹100,000). | **HMAC-SHA256 Signature Chaining & Non-Widening Invariant**: Each caveat $C_i$ is chained $S_i = \text{HMAC}(S_{i-1}, C_i)$. Verification computes $\min(\text{caps})$ and $\bigcap(\text{merchants})$; loosening attempts are mathematically void and invalidate the signature. | `test_phase5_agent_mandates.py::test_08_attenuation_cannot_widen_scope` |
| **Tampering (T)** | Refresh Token Cookie Tampering / Hijacking | Adversary intercepts or replays an expired/consumed refresh token. | **Family-Based Token Rotation with Replay Attack Detection**: Consuming a refresh token invalidates it and issues a fresh pair under the same `family_id`. If a consumed token is reused, the entire token family is instantly revoked. Stored in `httpOnly, Secure, SameSite=Strict` cookies. | `test_phase2_core_auth.py::test_07_replay_attack_family_revocation` |
| **Repudiation (R)** | High-value settlement execution repudiation | Institutional maker initiates payment and later denies having authorized it. | **Event-Sourced Cryptographic Audit Ledger**: Every state mutation is written to `EventJournal` with Merkle hash chain links, timestamp, actor ID, and post-quantum hybrid envelope signatures. | `test_phase1_agentic_commerce.py::test_03_autonomous_trigger_journal_link` |
| **Repudiation (R)** | Unauthorized demo shortcut usage | Operator uses demo bypass endpoint in non-demo mode to mint unearned tokens. | **HARD RULE 1 Enclave Isolation**: All demo endpoints (`simulate-hardware-key`, `simulate-location`, `demo-login`) strictly return **HTTP 404** when `DEMO_MODE=false`. In demo mode, every invocation logs an audit trail event labeled `"demo bypass"`. | `test_phase3_mfa_passkeys.py::test_09_production_isolation_404` |
| **Information Disclosure (I)** | User enumeration via timing side-channels | Adversary analyzes response latencies to infer whether a target username exists. | **Constant-Time Anti-Enumeration Defense**: When a non-existent account is submitted, the backend runs a dummy Argon2id verification (`DUMMY_ARGON2_HASH`) matching the ~46ms execution profile, returning an identical generic 401 error. | `test_phase2_core_auth.py::test_03_anti_enumeration_constant_time` |
| **Information Disclosure (I)** | Secret & credential leakage in logs | Log monitors or APM tools capture sensitive passwords, TOTP seeds, or access JWTs. | **HARD RULE 3 Sanitization Gate**: Raw passwords, TOTP Base32 secrets, private keys, and session JWTs are sanitized prior to telemetry ingestion. Audit trails capture only synthetic or masked identifiers. | `test_phase1_iam_layout.py::test_03_frontend_credential_sanitization` |
| **Denial of Service (D)** | Account lockout DoS vector | Adversary intentionally triggers 5 failed attempts on an executive account to cause denial of service. | **Compound Account+IP Lockout Keys**: Rate limiting is tracked per `user_id:client_ip` pair. An external attacker locking their own IP does not lock out legitimate traffic from the bank's institutional IP subnet. | `test_phase2_core_auth.py::test_05_lockout_enforcement` |
| **Denial of Service (D)** | Argon2id CPU starvation attack | Ingress flood of login attempts forces intensive memory/CPU hashing. | **Edge Token Bucket Rate Limiting**: The pre-auth middleware allows max 5 requests per second per IP prior to triggering Argon2id execution. In addition, eBPF/XDP driver drops abusive IPs at the NIC layer. | `test_fastapi_stack.py::test_02_redis_rate_limiter` |
| **Elevation of Privilege (E)** | RBAC Role Privilege Escalation | Merchant or Auditor modifies client-side token or calls administrative endpoints. | **Cryptographic Server-Side RBAC Enforcement**: Role and granular permission claims are signed inside the JWT payload (`kid_2026_q4_primary`). Every endpoint verifies claims server-side; UI button hiding is never the security control. | `test_phase2_core_auth.py::test_10_privilege_escalation_auditor_blocked` |
| **Elevation of Privilege (E)** | Self-Approval in High-Value Settlement | Maker approves their own high-value payment transaction exceeding ₹50,000. | **Four-Eyes Dual Control Principle**: Backend asserts `event.actor_id != approver.user_id`. An attempt by a maker to approve their own initiated transfer is rejected with HTTP 403 `SELF_APPROVAL_DISALLOWED`. | `test_phase2_core_auth.py::test_12_anti_self_approval_four_eyes` |
| **Elevation of Privilege (E)** | AI Agent establishing interactive UI sessions | Autonomous AI agent credentials used to log in to human operator portal. | **Machine Token Isolation**: Accounts flagged with `is_machine_only=True` are rejected from `/api/v1/auth/authenticate` with HTTP 403 `INTERACTIVE_SESSION_DISALLOWED`. Agents must authenticate via Biscuit capability tokens. | `test_phase2_core_auth.py::test_13_machine_account_isolated` |

---

## 3. Dependency & Cryptographic Audit

### Python Backend Cryptographic Stack
- **`argon2-cffi`**: Memory-hard password hashing RFC 9106. No side-channel vulnerability to GPU or cache-timing attacks.
- **`cryptography`**: OpenSSL 3.x FIPS-compliant cryptographic primitives (`AESGCM`, `HMAC`, `SHA256`).
- **`pyotp`**: RFC 6238 compliant TOTP engine with sliding window anti-replay.
- **`webauthn`**: W3C WebAuthn Level 3 standard library for PublicKeyCredential creation and assertion verification.

### Zero Plaintext Invariants Certified
1. **Passwords**: Zero plaintext passwords stored in database or memory structures; only Argon2id hashes.
2. **TOTP Seeds**: Zero plaintext seeds stored at rest; encrypted with AES-256-GCM using master key `MASTER_MFA_KEY`.
3. **Recovery Codes**: Stored as Argon2id hashes; consumed codes deleted immediately upon verification.
4. **Mandate Capabilities**: Authenticated via HMAC-SHA256 chains; revocation tracked via Redis set.
