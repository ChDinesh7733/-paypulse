# PayPulse Enterprise IAM Architecture Specification & Staff Engineering Guide
**Document Version:** 2.0.0 (Staff Architect Certification)  
**Classification:** Institutional Financial Infrastructure Architecture Document  
**Target:** Settlement Core, Identity & Access Management (IAM), and Capability Delegations  

---

## 1. System Architecture & Authentication Lifecycle

PayPulse utilizes a Defense-in-Depth Zero-Trust authentication architecture designed specifically for high-throughput institutional settlement clearing.

### 1.1 Complete Enterprise Authentication Flow (Sequence Diagram)

```mermaid
sequenceDiagram
    autonumber
    actor User as Institutional Operator
    participant UI as Enterprise IAM Console (Split-Screen)
    participant Edge as FastAPI Ingress Guard
    participant CoreAuth as Core Auth Engine (Argon2id)
    participant Risk as Session Risk Engine
    participant MFA as MFA & Passkeys Engine
    participant Redis as Redis Session & Lockout Store
    participant Ledger as EventJournal Ledger

    User->>UI: Submit credentials (identifier, password, CSRF)
    UI->>Edge: POST /api/v1/auth/authenticate (headers: X-Device-Fingerprint, User-Agent)
    Edge->>Redis: Check Lockout Status (auth_lockout:{user}:{ip})
    alt Locked Out (5 failures within 15m)
        Redis-->>Edge: Locked (Retry-After: 900s)
        Edge-->>UI: HTTP 429 Too Many Requests (Lockout countdown)
    else Active Window
        Edge->>CoreAuth: Verify Password (Argon2id)
        alt Invalid User or Wrong Password
            CoreAuth->>CoreAuth: Run DUMMY_ARGON2_HASH (~46ms)
            CoreAuth->>Redis: Increment failed attempts counter
            CoreAuth-->>UI: HTTP 401 Unauthorized (Constant-Time Generic Error)
        else Valid Password
            CoreAuth->>Redis: Clear failed attempts
            CoreAuth->>Risk: Evaluate Session Risk (Geo, Fingerprint, Velocity, Time)
            Risk->>Redis: Query prior login history & known devices
            alt High Risk: S >= 81 (Impossible Travel)
                Risk-->>Edge: Action: BLOCK (Score: 85-95)
                Edge-->>UI: HTTP 403 Forbidden (SESSION_RISK_BLOCKED)
            else Elevated Risk: 41 <= S <= 80 (Unrecognized Device)
                Risk-->>Edge: Action: STEP_UP (Score: 50)
                Edge-->>UI: HTTP 200 OK (totpRequired=True, riskBanner attached)
                User->>UI: Input 6-digit TOTP proof
                UI->>MFA: POST /api/v1/auth/mfa/verify
                MFA->>MFA: Decrypt AES-256-GCM secret, check drift & replay cache
                MFA-->>UI: HTTP 200 OK (MFA verified)
            else Low Risk: S <= 40 (Known Device & Baseline)
                Risk-->>Edge: Action: ALLOW (Score <= 40)
            end
            Edge->>CoreAuth: Mint 15m Access JWT & Rotating Refresh Token
            CoreAuth->>Redis: Store Refresh Token in Family (exp: 7d)
            Edge-->>UI: Return Access Token + Set httpOnly SameSite=Strict Cookie
            UI->>User: Mandate Verified Animation -> Role-Specific Dashboard
        end
    end
```

### 1.2 Agent Mandate Delegation & Offline Attenuation Flow (Flowchart)

```mermaid
flowchart TD
    A["Treasury Officer / Admin"] -->|"Mints Root Capability Token"| B["Agent Mandate Engine (K_root)"]
    B -->|"HMAC-SHA256 Chained Predicates"| C["Root Token: Max INR 5,000, 24h, Cloud Allowlist"]
    C -->|"Delegated to Autonomous Agent"| D["Autonomous Procurement AI Agent"]
    D -->|"Offline Attenuation (No K_root required)"| E["Attenuated Token: Max INR 2,500, AWS Only"]
    E -->|"Presents Token at Settlement Rail"| F["HTTP 402 Gate / API Clearing Rail"]
    F -->|"Cryptographic Gate Verification"| G{"Evaluate Constraints"}
    G -->|"Amount <= 2500 & VPA == AWS"| H["Release Settlement Hold (SETTLED)"]
    G -->|"Amount > 2500 (Over-Cap)"| I["Reject: MANDATE_CAP_EXCEEDED"]
    G -->|"Revocation ID found in Redis"| J["Reject: MANDATE_REVOKED"]
    G -->|"Attempted to loosen original cap"| K["Reject: Monotonic Non-Widening Violation"]
```

---

## 2. Granular RBAC Permission Matrix

Server-side authorization is verified on every request via `require_permission` and `require_role`. Hiding UI buttons is treated solely as ergonomic presentation, never as a security boundary.

| Role | Primary Responsibility | Allowed Actions & Permissions | Denied Operations | Four-Eyes Constraint |
| :--- | :--- | :--- | :--- | :--- |
| **`MERCHANT`** | Retail payouts & invoice generation | `send:money`, `view:own_account`, `create:invoice` | Cannot view ledger, verify Merkle roots, approve dual-control items, or access audit trails. | N/A |
| **`AUDITOR`** | Independent regulatory oversight | `read:ledger`, `verify:merkle_root`, `view:audit_logs`, `view:recon` | **Strictly WORM Read-Only**: Cannot initiate transfers, modify balances, or approve transactions. | N/A |
| **`MAKER`** | High-value settlement origination | `initiate:payment`, `view:own_account` | Cannot self-approve high-value transactions (> ₹50,000) or alter audit trails. | Payments > ₹50,000 held under dual control. |
| **`CHECKER`** | Dual-control high-value verification | `approve:dual_control`, `reject:dual_control`, `view:audit_logs` | Cannot initiate disbursements; cannot approve transfers originated by themselves. | Cannot approve if `event.actor_id == approver.user_id`. |
| **`MAKER_ADMIN`** | Dual-role administrator (Sandbox/Demo) | Combined maker & checker claims | Bound by Anti-Self-Approval invariant on transactions they originated. | Four-Eyes principle enforced in code. |
| **`AI_AGENT`** | Machine autonomous execution | `agent:mandate_spend`, `read:price_feed` | **Strict Machine Isolation**: Cannot establish interactive UI sessions. Requires Biscuit capability token. | Bound by Datalog caveat limits. |

---

## 3. What is Real vs What is Simulated

To preserve absolute technical integrity and adhere to non-negotiable **Hard Rule 2** (no unearned compliance claims), the following table delineates exact implementation boundaries:

| Subsystem Component | Operational Status | Underlying Engineering Implementation |
| :--- | :--- | :--- |
| **Argon2id Password Hashing** | **REAL** | RFC 9106 memory-hard hashing via `argon2-cffi` ($m=65536\,\text{KiB}, t=3, p=4$, salt 16B, hash 32B). No plaintext passwords ever stored. |
| **JWT Access Tokens (15m)** | **REAL** | Cryptographic HS256 JWTs with KID key rotation (`kid_2026_q4_primary` & `kid_2026_q3_rotation`), issuer/audience binding, and granular permissions array. |
| **Rotating Refresh Tokens** | **REAL** | Family-based refresh token rotation in `httpOnly, Secure, SameSite=Strict` cookies with family-wide revocation upon replay detection. |
| **Anti-Enumeration Defense** | **REAL** | Dummy Argon2id execution on non-existent users with constant-time generic 401 errors. |
| **Rate Limiting & Lockout** | **REAL** | Redis/in-memory 5-attempt sliding window rate limiter enforcing 15-minute lockout with HTTP 429 and `Retry-After: 900`. |
| **RFC 6238 TOTP Engine** | **REAL** | Authentic TOTP algorithm with AES-256-GCM encrypted secrets at rest, $\pm 1$ step (30s) drift window, and single-use replay suppression cache. |
| **Recovery Codes** | **REAL** | 8 one-time cryptographic alphanumeric recovery codes stored hashed via Argon2id. |
| **WebAuthn Passkeys** | **REAL** | W3C WebAuthn Level 3 PublicKeyCredential assertion with monotonic signature counter check preventing cloned authenticators. |
| **Haversine Velocity Risk Scoring** | **REAL** | Mathematical Great-Circle spherical distance calculation ($R = 6,371.0088\text{ km}$) flagging velocities $> 900\,\text{km/h}$ over $> 500\,\text{km}$ as impossible travel. |
| **Biscuit Capability Tokens** | **REAL** | Chained HMAC-SHA256 signatures with offline decentralized attenuation and monotonic non-widening caveat enforcement. |
| **Redis Mandate Revocation** | **REAL** | Centralized revocation registry instantly terminating token validity across distributed gates. |
| **Simulate Hardware Key** | **SIMULATED** | Exists strictly when `DEMO_MODE=true` to facilitate evaluation. Strictly returns **HTTP 404** when `DEMO_MODE=false`. Logs audit event as `"demo bypass"`. |
| **Simulate Foreign Location** | **SIMULATED** | Exists strictly when `DEMO_MODE=true` (`POST /api/v1/auth/risk/simulate-location`) to demonstrate impossible travel without physical flights. Strictly 404 in production. |
| **Demo Personas Fast Login** | **SIMULATED** | Sandbox persona shortcuts with pre-seeded test accounts. Strictly returns **HTTP 404** in production mode (`DEMO_MODE=false`). |
| **External UPI / Bank Rail** | **SIMULATED** | Settlement rails and simulated ISO 20022 clearing networks operate in an institutional local enclave sandbox without real funds. |

---

## 4. 10 Senior Staff Engineering Interview Q&As

### Q1: Why use Stateless JWTs for access combined with Stateful Refresh Tokens, rather than purely stateful server sessions?
**Staff Engineer Answer:**  
In high-throughput institutional settlement architectures processing tens of thousands of requests per second, querying a shared database or Redis cluster on every sub-millisecond API call introduces severe latency bottlenecks, cross-datacenter serialization overhead, and a single point of failure. 

By utilizing short-lived access JWTs (15 minutes) signed with asymmetric or high-entropy HSM keys, edge gateways can verify identity, role, and granular permissions locally in memory with sub-microsecond CPU latency ($<5\,\mu\text{s}$) without database I/O. However, pure statelessness makes instantaneous user revocation impossible. To balance latency and control, long-lived sessions utilize rotating refresh tokens tracked in Redis. This ensures high-frequency transactional paths remain stateless and blindingly fast, while privilege revocations, password changes, or suspicious risk triggers take effect within the tight 15-minute access token window, or immediately when the refresh token is rotated.

---

### Q2: How does Refresh Token Rotation with Token Family Tracking defend against token theft?
**Staff Engineer Answer:**  
Standard OAuth 2.0 refresh tokens present an extreme vulnerability if intercepted, as an attacker can maintain persistent access indefinitely. Under **Family-Based Refresh Token Rotation (RFC 6819)**:
1. Every time a refresh token is presented, it is immediately invalidated (consumed), and a new access token and a fresh refresh token are issued within the same `family_id`.
2. If an adversary steals a refresh token and attempts to use it after the legitimate client has already rotated it, the backend detects that an already-consumed token from that family was replayed.
3. This condition indicates an active adversary in the communication channel. The server immediately revokes the **entire token family**, killing both the legitimate user's session and the attacker's stolen session, forcing a full interactive re-authentication.

---

### Q3: Why choose Argon2id over bcrypt, PBKDF2, or scrypt for institutional password hashing?
**Staff Engineer Answer:**  
Argon2id (RFC 9106) was the unanimous winner of the Password Hashing Competition. Unlike PBKDF2 (which is strictly compute-bound and trivial to parallelize on GPUs and ASICs) and bcrypt (which has a legacy 72-byte truncation limit and low memory hardness), Argon2id combines both data-independent and data-dependent memory access:
- **Argon2d** provides maximum resistance against GPU/ASIC cracking by requiring memory-hard matrix passes.
- **Argon2i** provides maximum resistance against cache-timing and side-channel attacks by calculating memory access addresses independently of password inputs.
- **Argon2id** utilizes Argon2i passes for the initial round to eliminate side-channel timing leaks, followed by Argon2d passes to prevent ASIC acceleration. At PayPulse parameters ($m=65,536\,\text{KiB}, t=3, p=4$), an adversary attempting brute-force cracking requires $64\,\text{MiB}$ of dedicated RAM per hash thread, rendering large-scale parallel ASIC rigs economically unfeasible.

---

### Q4: How do you configure RFC 6238 TOTP drift windows without introducing replay vulnerabilities?
**Staff Engineer Answer:**  
RFC 6238 specifies TOTP as $T = \lfloor \frac{\text{time} - T_0}{X} \rfloor$ where $X = 30\text{ seconds}$. Due to network latency and client clock skew, servers typically implement a drift window of $\pm 1$ step (checking $T-1, T, T+1$). 

However, allowing a $\pm 1$ drift window opens a 90-second window during which an eavesdropping attacker could replay a consumed token. To prevent this, PayPulse couples the drift window with a sliding-window **Anti-Replay Cache** in Redis (`auth_used_totp_codes:{user_id}`). When a 6-digit code is verified for step $T_k$, the pair `(user_id, code)` is cached with a 90-second TTL. If that exact token is submitted again within the drift window, the verification engine rejects it immediately as `TOTP_CODE_REPLAYED`.

---

### Q5: What makes WebAuthn / FIDO2 cryptographically immune to credential phishing?
**Staff Engineer Answer:**  
Traditional credentials (passwords, SMS codes, and even TOTP tokens) are *phishable* because the user enters a secret into whatever webpage is in front of them; a reverse proxy (like Evilginx) can relay those secrets to the real service in real time.

WebAuthn eliminates phishing at the browser hardware boundary:
1. When `navigator.credentials.get()` is invoked, the browser engine automatically bundles the cryptographic Relying Party ID (`rp_id`, derived directly from the active browser window's origin, e.g. `paypulse.finance`) into the `clientDataJSON`.
2. The hardware authenticator (YubiKey, TouchID) signs the challenge concatenated with the hash of `clientDataJSON`.
3. If an adversary tricks a user into visiting `paypulse.phishing-enclave.com`, the browser injects the phishing origin into the client data. The authenticator signs for the phishing domain; when forwarded to the authentic `paypulse.finance` backend, the relying party verification rejects the signature because the origin does not match. No secret is ever revealed.

---

### Q6: How can aggressive account lockout policies become a Denial-of-Service (DoS) attack vector, and how is it mitigated?
**Staff Engineer Answer:**  
If a system naively locks an account after 5 failed password attempts based solely on the username, an adversary with a list of corporate usernames can script 5 failed attempts against every executive and treasury officer every 15 minutes, permanently locking all institutional personnel out of the platform without needing a single valid credential.

PayPulse mitigates this vulnerability using **Compound Account+IP Lockout Keys**:
- Lockout counters are tracked by `user_id:client_ip` pair.
- If an adversary from IP `198.51.100.1` attempts 5 failed logins for `usr_admin`, only requests for `usr_admin` originating from that attacker's IP are locked out with HTTP 429.
- Legitimate requests from the bank's internal corporate IP or authorized VPN continue to authenticate uninterrupted.
- High-volume ingress flooding is dropped at the edge via eBPF/XDP rate-limiting before reaching the application layer.

---

### Q7: Why choose Biscuit / Macaroons over standard JWTs for decentralized agent delegation?
**Staff Engineer Answer:**  
JWTs are static, centrally minted tokens. If a Treasury Officer mints an access token for an AI procurement agent with a ₹50,000 spend limit, that agent cannot delegate a smaller sub-task (e.g. ₹2,000 for cloud compute) to a sub-agent without calling the central authentication server to issue a new JWT. This creates centralized authorization bottlenecks.

**Macaroons and Biscuit capability tokens** solve this via decentralized offline attenuation:
1. The token structure uses chained HMAC signatures: $S_i = \text{HMAC}(S_{i-1}, C_i)$.
2. The primary agent can append a stricter Datalog caveat (e.g. `max_spend <= 2000`) and compute the new signature $S_{i+1}$ offline without possessing the platform's root key.
3. Because verification enforces the conjunction of all caveats, the sub-agent cannot loosen the caveat or remove earlier constraints. This enables unlimited multi-tier decentralized delegation while cryptographically guaranteeing that authority can only be narrowed, never widened.

---

### Q8: How does PayPulse prevent user enumeration through timing side-channel attacks?
**Staff Engineer Answer:**  
If an authentication endpoint checks whether an account exists and returns immediately with `404 User Not Found` (taking $\sim 1\,\text{ms}$), but executes a heavy Argon2id hash when the account exists before failing (taking $\sim 46\,\text{ms}$), an adversary can measure response times to accurately map all valid corporate email addresses.

PayPulse enforces strict constant-time anti-enumeration:
- If a submitted username does not exist in the database, the backend does not return early.
- Instead, it passes a pre-computed dummy hash (`DUMMY_ARGON2_HASH`) through the full Argon2id verification pipeline, consuming identical CPU cycles and memory ($64\,\text{MiB}, 46\,\text{ms}$).
- The server records the failed attempt against the client IP and returns a generic HTTP 401: `"Invalid credentials or unauthorized security token."`
- Timing distributions for valid vs invalid accounts are statistically indistinguishable.

---

### Q9: How does the Session Risk Engine calculate impossible travel velocity, and why is the Haversine formula necessary?
**Staff Engineer Answer:**  
Flat Euclidean coordinate approximations ($\Delta x^2 + \Delta y^2$) fail completely over global distances due to the Earth's curvature, particularly near polar latitudes where longitudinal meridians converge.

PayPulse computes the Great-Circle distance over the spherical globe using the **Haversine Formula**:
$$a = \sin^2\left(\frac{\Delta \phi}{2}\right) + \cos(\phi_1)\cos(\phi_2)\sin^2\left(\frac{\Delta \lambda}{2}\right)$$
$$d = 2 R \arcsin(\sqrt{a})$$
where $R = 6,371.0088\text{ km}$.

The velocity is derived as $v = \frac{d}{\Delta t}$ in km/h. If consecutive logins occur with $d > 500\text{ km}$ and $v > 900\text{ km/h}$ (exceeding standard commercial jet cruising speeds), the session risk score increases by $+60$ points. When combined with an unrecognized device fingerprint ($+35$ points), the score reaches $\ge 81$, immediately triggering a server-side **BLOCK** (HTTP 403) and terminating session establishment.

---

### Q10: Why must Autonomous AI Agents never be permitted to hold interactive browser UI sessions?
**Staff Engineer Answer:**  
Human UI browser sessions rely on interactive session cookies, DOM manipulation, and human-in-the-loop MFA challenges. Granting an autonomous AI agent an interactive browser cookie exposes the financial engine to several catastrophic failure modes:
1. **Prompt Injection / Session Hijacking**: If an LLM agent operating in a headless browser ingests untrusted text, a prompt injection attack can trick the agent into submitting unauthorized payment transfers via the authenticated DOM session.
2. **Lack of Attenuation**: Browser cookies grant blanket human privileges (`ADMIN` or `MERCHANT`). Agents should operate strictly on the **Principle of Least Privilege**, with authority scoped to specific tasks, budget caps, and merchant allowlists.
3. **Audit Trail Obfuscation**: Blending human and machine actions under identical session tokens compromises non-repudiation in banking audits.

PayPulse isolates machine accounts by flagging them with `is_machine_only=True`. Attempting to log into the interactive web portal as an AI agent is rejected with HTTP 403 `INTERACTIVE_SESSION_DISALLOWED`. Agents must communicate over machine-readable cryptographic APIs using scoped, attenuable Biscuit capability tokens.
