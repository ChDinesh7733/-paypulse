# ==============================================================================
# PayPulse Frontier Lab :: Interactive Technical Viva & Mock Interview Simulator
# ==============================================================================
# Quizzes candidates on all 11 Frontier research engines:
#   Stage 1: SMT/Z3 Settlement Guard                  (Port 8094)
#   Stage 2: Residual Trust Ledger (PBFT)             (Port 8095)
#   Stage 3: KYA Mandate Provenance                   (Port 8096)
#   Stage 4: Streaming Graph Fraud Ring               (Port 8097)
#   Stage 5: TLA+ Hold Lifecycle                      (Port 8098)
#   Stage 6: Post-Quantum Crypto Agility              (Port 8099)
#   Stage 7: FlowScore Credit Underwriting            (Port 8100)
#   Stage 8: System Connector Engine (SCE) & CLIP     (Port 8101)
#   Stage 9: Recursive STARK & PQC Aggregator         (Port 8102)
#   Stage 10: Agentic Payment Gate & 5-Layer Plane    (Port 8103)
#   Stage 11: Institutional Mesh (DID/MPC/Regulatory) (Port 8104)
# ==============================================================================

$Host.UI.RawUI.WindowTitle = "PayPulse Frontier Lab :: Mock Interview Examiner"

function Write-Header($text) {
    Write-Host ""
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host "  $text" -ForegroundColor Cyan
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host ""
}

$questions = @(
    # Stage 1
    @{
        stage = 1
        stageName = "SMT/Z3 Settlement Guard (:8094)"
        company = "Stripe / Razorpay Core Ledger"
        q = "Why use an SMT solver (Satisfiability Modulo Theories) instead of standard SQL CHECK constraints or Java if-conditions for pre-commit verification?"
        answer = @"
Traditional database constraints and procedural Java evaluate only concrete runtime states after the fact. In multilateral netting across interconnected accounts, procedural code requires O(N^2) condition checks, often missing edge cases.
An SMT solver uses first-order logic over Quantifier-Free Linear Real Arithmetic (QF_LRA). We formulate an assertion that an UNSAFE state is reachable:
  Phi_breach = (S_new = S_init - (amt + fee)) AND (S_new < -limit)
If the solver proves UNSAT, it gives a mathematical guarantee that NO assignment of variables can EVER violate the invariant. If SAT, it yields an immediate concrete counterexample.
Measured Latency: p50 = 1.25ms, p95 = 2.25ms.
"@
    },
    @{
        stage = 1
        stageName = "SMT/Z3 Settlement Guard (:8094)"
        company = "JPMorgan Treasury / FedNow"
        q = "How do you encode QF_LRA formulas and avoid worst-case solver exponential timeouts in production?"
        answer = @"
We restrict the logic strictly to Quantifier-Free Linear Real Arithmetic (no variable multiplication x*y, no quantifiers forall/exists). This keeps the problem decidable via Simplex + DPLL(T).
Production optimizations:
1. Pre-compile formula AST templates with parameter substitution rather than runtime parsing.
2. Enforce a hard 25ms timeout guard: if solver doesn't terminate, fail-closed (UNKNOWN_TIMEOUT_REJECTED).
3. Context memoization: reuse pre-parsed solver AST contexts across transactions in the same settlement batch.
"@
    },
    # Stage 2
    @{
        stage = 2
        stageName = "Residual Trust Ledger (:8095)"
        company = "Goldman Sachs / Visa B2B"
        q = "Why implement Practical Byzantine Fault Tolerance (PBFT) with 3f + 1 nodes instead of Raft or Paxos in interbank settlements?"
        answer = @"
Raft and Paxos assume a Crash Fault Tolerant (CFT) model: nodes only fail by stopping silently. In interbank consortium networks, banks are mutually untrusted competitors where rogue or compromised nodes can exhibit Byzantine behavior:
1. Equivocation / Double-signing: sending conflicting blocks or balances to different peers.
2. Malicious transaction mutation.
Under PBFT, a cluster of N = 3f + 1 nodes tolerates up to f actively malicious nodes. With N=4, f=1: the protocol requires 2f + 1 = 3 matching signatures across Pre-Prepare, Prepare, and Commit phases to reach finality.
Measured Latency: p50 = 28.0ms, p95 = 38.0ms across 4 nodes.
"@
    },
    @{
        stage = 2
        stageName = "Residual Trust Ledger (:8095)"
        company = "Morgan Stanley / Web3"
        q = "How do Vector Clocks and dynamic trust scores detect and isolate equivocation?"
        answer = @"
Every message carries an Ed25519 signature and a causal Vector Clock V = [vA, vB, vC, vD]. If a node issues two distinct proposals with the same view and sequence height, or presents unmerged concurrent clocks, the ByzantineFaultDetector flags it as equivocation.
The offender's trust score is penalized: Trust_new = max(0.0, Trust_old - Penalty). When trust drops below 0.40, its votes are discarded during quorum collection, and an immutable slashing record is committed.
"@
    },
    # Stage 3
    @{
        stage = 3
        stageName = "KYA Mandate Provenance (:8096)"
        company = "Anthropic / Stripe Agentic AI"
        q = "What is Know-Your-Agent (KYA) and why are traditional OAuth2 JWTs insufficient for autonomous financial AI agents?"
        answer = @"
Standard OAuth2 bearer tokens and JWTs fail for autonomous AI multi-agent hierarchies because:
1. No Monotonic Attenuation: Child agents inherit full parent scopes unless custom middleware intercepts every claim.
2. No Provenance Hash Chain: If an unauthorized debit occurs, standard JWTs cannot prove WHICH intermediate agent mutated the parameters or exceeded its authority.
3. No Cascading Revocation: Revoking a parent token doesn't invalidate downstream child tokens without high-latency token introspection.
KYA introduces cryptographic SHA-256 delegation hash-chains where child scopes are mathematically proven to be subsets of parent scopes, with O(1) in-memory CRL revocation.
Measured Latency: p50 = 2.30ms, p95 = 4.20ms.
"@
    },
    @{
        stage = 3
        stageName = "KYA Mandate Provenance (:8096)"
        company = "AWS FinTech Security"
        q = "How is Monotonic Attenuation mathematically and structurally enforced across an N-tier delegation chain?"
        answer = @"
For parent scope Sp and child scope Sc:
1. Currencies: Sc.currencies subset-of Sp.currencies (child cannot add unapproved currencies).
2. Per-Transaction Limit: Sc.maxPerTx <= Sp.maxPerTx.
3. Daily Cumulative Limit: Sc.dailyCap <= Sp.dailyCap.
4. Allowed Corridors: Sc.corridors subset-of Sp.corridors.
5. Expiry: Sc.expiry <= Sp.expiry.
If any parameter violates these monotonic bounds, verifyMonotonicAttenuation() throws an AttenuationBreachException before execution.
"@
    },
    # Stage 4
    @{
        stage = 4
        stageName = "Streaming Graph Fraud Ring (:8097)"
        company = "PayPal / Razorpay Risk"
        q = "How does your in-stream multigraph detect circular credit card washing and mule rings in real-time?"
        answer = @"
Transactions are ingested as directed weighted edges e = (u, v, amount, timestamp) into an in-memory multigraph.
We execute an incremental Tarjan DFS cycle exploration starting from destination v looking for paths back to u bounded to k <= 5 hops.
If a directed cycle is found, we evaluate Flow Symmetry:
  Symmetry(C) = 1.0 - (max(Flow) - min(Flow)) / max(Flow)
If Symmetry >= 0.90 (indicating >= 90% of funds recirculate with minimal loss) within a 10-minute sliding window, the ring risk score triggers >= 75/100, rejecting the transaction and quarantining all participant accounts.
Measured Latency: p50 = 1.30ms, p95 = 12.1ms.
"@
    },
    # Stage 5
    @{
        stage = 5
        stageName = "Machine-Checked Hold Lifecycle (TLA+) (:8098)"
        company = "Stripe Treasury / Airbnb Payments"
        q = "How does the formal TLA+ specification prevent merchant over-capture and double-settlement bugs in pre-authorization holds?"
        answer = @"
In booking flows (hotels, rideshares), monolithic systems face race conditions where multiple partial captures concurrently commit against remaining hold balances, causing over-capture chargebacks.
We authored a formal TLA+ specification (HoldLifecycle.tla) with machine-checked invariant guards:
  CanCapture(h, amt) == h.state in {'AUTHORIZED', 'PARTIALLY_CAPTURED'} /\ (h.capturedAmount + amt) <= h.heldAmount
Our Java domain layer checks these exact guards before database writes. An exhaustive 48-state BFS model checker traverses all reachable states, proving mathematical deadlock freedom and solvency invariance (balance >= 0) in 6.4ms.
Measured Latency: p50 = 0.24ms, p95 = 0.45ms.
"@
    },
    # Stage 6
    @{
        stage = 6
        stageName = "Post-Quantum Crypto Agility (:8099)"
        company = "JPMorgan Chase / CloudHSM"
        q = "Why use Hybrid Composite Signatures (Ed25519 + NIST FIPS 204 ML-DSA-65) and how do you handle the 55.6x wire expansion?"
        answer = @"
A hard cutover to post-quantum cryptography carries algorithmic maturity risk (ML-DSA finalized August 2024).
Hybrid composite signatures verify BOTH classical Ed25519 and lattice-based ML-DSA-65:
  Valid(msg) <=> Verify_Ed25519(K1, sig1, msg) AND Verify_ML_DSA(K2, sig2, msg)
Protects against both quantum Shor's algorithm attacks and classical lattice zero-days.
Wire expansion: Ed25519 = 96B, ML-DSA-65 = 5,245B, Hybrid = 5,341B (55.6x inflation).
Mitigations:
1. Public keys registered once on participant onboarding and cached locally (saving 1,984B per tx).
2. Merkle batch amortization: bundle 100 payments into a Merkle root and sign once, achieving 99.0% signature amortization savings.
Anti-downgrade corridor policy prevents MitM downgrade attacks.
Measured Latency: p50 = 2.75ms, p95 = 4.10ms.
"@
    },
    # Stage 7
    @{
        stage = 7
        stageName = "FlowScore Credit Underwriting (:8100)"
        company = "Upstart / Nubank / Affirm"
        q = "How does FlowScore perform cash-flow underwriting for gig workers, and how does it guarantee CFPB Adverse Action compliance?"
        answer = @"
Traditional FICO/CIBIL scores rely on past credit card/loan debt history, structurally excluding thin-file gig workers.
FlowScore evaluates real-time banking cash-flow dynamics:
1. Inflow Cadence Regularity: scale-invariant Coefficient of Variation CV = sigma / mu across platform payouts. Normalizes weekly vs monthly earners.
2. Buffer Runway Days: Median Daily Balance / Avg Daily Outflow (solvency runway).
3. Savings Rate Ratio: Net Savings / Total Inflow.
Scores applicants 300 to 850 in 0.12ms.
CFPB/ECOA Compliance: Underwriting denials decompose into deterministic reason codes (e.g., INSUFFICIENT_BUFFER_RUNWAY, IRREGULAR_INFLOW_CADENCE) stamped onto formal AdverseActionNotice objects, ensuring complete regulatory explainability.
Measured Latency: p50 = 0.12ms, p95 = 0.28ms.
"@
    },
    # Stage 8
    @{
        stage = 8
        stageName = "System Connector Engine (SCE) & CLIP (:8101)"
        company = "Stripe Cross-Rail / JPMorgan Onyx"
        q = "Why is the System Connector Engine (SCE) architected as a stateful active middleware and not a stateless router?"
        answer = @"
Stateless routers fail catastrophically in multi-rail settlements because:
1. Asset-Profile Rail Selection: Rails have incompatible limits (RBI RTGS >= 2 Lakh, FedNow <= 100K). The SCE dynamically inspects asset constraints against real-time oracle liquidity.
2. Canonical State Vector Continuity: When Leg 1 settles on Rail A but Leg 2 fails on Rail B, a stateless router leaves capital stranded. The SCE maintains an immutable CrossRailStateVector with HMAC-SHA256 chained hashes across legs.
3. Atomic Multi-Rail Rollbacks: If a leg fails or times out, the SCE executes reverse compensating transactions in strict reverse order, releasing native reserve locks with zero trapped capital. Formally verified via SceStateMachine.tla.
4. Protocol Fee Stream: SCE atomically captures an embedded 2.5 bps protocol fee during state vector transitions.
Measured Latency: p50 = 1.85ms, p95 = 4.20ms.
"@
    },
    @{
        stage = 8
        stageName = "System Connector Engine (SCE) & CLIP (:8101)"
        company = "Goldman Sachs Institutional / BIS"
        q = "How does Bridgeless Cross-Ledger Interoperability (CLIP) eliminate the multi-billion-dollar exploit vector of synthetic wrapped bridge tokens?"
        answer = @"
Traditional blockchain bridges lock collateral on Chain A and mint synthetic 'wrapped' tokens on Chain B. If the bridge contract or oracle key is compromised, synthetic tokens depeg to zero, destroying billions.
PayPulse CLIP (Bridgeless Interoperability):
1. Participating institutions maintain exclusive, sovereign custody of their native balances directly on their home ledgers (e.g. RTGS, Canton, Corda).
2. Settlement operates via cryptographic SettlementIntent with native ledger reserve locks (no synthetic bridge tokens exist).
3. The SCE orchestrates bilateral cryptographic attestation and pre-image revelation. If successful, balances transfer natively; if timeout occurs, sovereign reserve locks release automatically.
Total Synthetic Bridge Tokens = 0. Zero bridge hack attack surface.
"@
    },
    # Stage 9
    @{
        stage = 9
        stageName = "Recursive STARK & PQC Aggregator (:8102)"
        company = "StarkWare / AWS Cryptography"
        q = "How does the Recursive STARK aggregation network collapse 128 transactions into 1 proof, and how does NIST FIPS 204 ML-DSA-65 protect block roots?"
        answer = @"
1. Tier-1 Batch Collapse: Aggregates 128 transactions into a single polynomial commitment evaluated over the 64-bit Goldilocks field (p = 2^64 - 2^32 + 1). Merkle root and idempotency chain are generated in ~1000 microseconds (p50).
2. Recursive Block Folding: Folds multiple Tier-1 proofs into a single recursive block proof.
3. Quantum-Resistant Block Signing: The aggregated block root is signed with NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3, 1952B pubkey, ~3.3KB sig). Even an adversary with a large-scale quantum computer running Shor's algorithm cannot forge the root signature or alter the transaction history.
Measured Latency: p50 = 1.60ms, p95 = 3.50ms.
"@
    },
    # Stage 10
    @{
        stage = 10
        stageName = "Agentic Payment Gate & 5-Layer Plane (:8103)"
        company = "Anthropic / Stripe AI Commerce"
        q = "How do HTTP 402 Payment Required challenges, Proof of Task Execution (PoTE), and the 5-Layer Data Plane coordinate in autonomous agent commerce?"
        answer = @"
1. HTTP 402 Challenge: When an autonomous AI agent accesses a protected service unauthenticated, the gate returns HTTP 402 with WWW-Authenticate: Payment realm=..., challenge=..., nonce=....
2. Proof of Task Execution (PoTE): Upon paying, the agent submits an A-JWT / PoTE token containing input prompt hash, tool output digest, max spend cap, and delegation depth (<= 5).
3. 5-Layer Streaming Data Plane: Events stream through Agent -> Identity -> Processor -> Risk -> Audit.
4. Dynamic Risk Hold: Evaluates delegation depth (+0.18*d), high value (+0.25), and velocity bursts (+0.30). If risk score > 0.75, it inserts HOLD_PENDING_APPROVAL before capture. Upon clearance, the gate delivers the payload with a Payment-Receipt: RECEIPT-AUTH-... header.
Measured Latency: p50 = 0.95ms, p95 = 2.10ms.
"@
    },
    # Stage 11
    @{
        stage = 11
        stageName = "Institutional Mesh (DID/MPC/Regulatory) (:8104)"
        company = "JPMorgan Onyx / Fireblocks / MAS"
        q = "How does Shamir-FROST 2-of-3 MPC threshold signing eliminate single-point key compromise, and how do Global Regulatory Adapters enforce jurisdiction compliance?"
        answer = @"
1. Shamir-FROST 2-of-3 MPC Custody: Master settlement key S is split into polynomial shares f(x) = S + a1*x across 3 isolated vault nodes. Any 2 nodes generate partial hardware signatures over message digest m. Coordinator aggregates partial signatures using Lagrange basis coefficients (lambda1 = 2, lambda2 = -1) over Secp256k1 order q:
   AggregateSig = lambda1*w1 + lambda2*w2 (mod q).
   The master private key S is NEVER assembled in memory on any host, eliminating single-point intrusion risks. (p50 = 1.15ms).
2. Global Regulatory Adapters: Dynamically generates statutory compliance envelopes:
   - RBI: Mandates 20-digit Legal Entity Identifier (LEI) for exposures >= 50 Crore INR under PMLA.
   - MAS: Major Payment Institution (PS Act) safeguarding envelopes.
   - EU: MiCA / CSRD and Transfer of Funds Regulation (TFR) crypto Travel Rule.
   - US: FinCEN BSA CTR reporting for transactions exceeding $10,000.
"@
    },
    # Stage 12: Time-Travel Ledger (CQRS)
    @{
        stage = 12
        stageName = "The Time-Travel Ledger (CQRS Event Sourcing)"
        company = "Stripe / Coinbase / LMAX Disruptor"
        q = "How does the 'Time-Travel' ledger work, and why does an Event-Sourced architecture prove ledger immutability over SQL UPDATEs?"
        answer = @"
Traditional relational ledgers execute destructive SQL UPDATE statements, permanently losing the point-in-time progression of account balances.
PayPulse uses pure CQRS Event Sourcing:
1. Every payment mutation is appended as an immutable journal event. Balance is NEVER stored as a mutable column; it is a pure projection over the event stream:
   Balance(T_as_of) = B_0 + Sum_{t <= T_as_of}(Credits_t) - Sum_{t <= T_as_of}(Debits_t)
2. Supplying ?as_of={timestamp} queries the projection engine, replaying the event log up to that historical cutoff second.
3. Dragging the UI slider recalculates available balance, in-flight settlement capital, and active transactions in real time with 0 database row contention.
"@
    },
    # Stage 13: WebCrypto Browser Proof Verifier
    @{
        stage = 13
        stageName = "Client-Side Cryptographic Verifier (W3C WebCrypto)"
        company = "Chainlink / Ripple / Apple Pay"
        q = "How does the in-browser WebCrypto verifier eliminate server trust, and why is client-side hardware attestation superior to server API calls?"
        answer = @"
Conventional FinTech apps verify transactions by querying GET /api/verify, which simply asks the server if it trusts itself (circular trust).
PayPulse enforces Zero-Trust Client Attestation:
1. The auditor downloads a self-contained RFC 6962 / NIST FIPS 180-4 Merkle proof JSON containing canonical payload, leaf hash, sibling path, and root signature.
2. The browser executes window.crypto.subtle.digest('SHA-256', payload) natively in client CPU hardware in <30 microseconds with ZERO network roundtrips.
3. It climbs the Merkle tree to the root and verifies the ECDSA signature locally. An adversarial 1-bit mutation (e.g. ₹0.01 alteration) immediately diverges the hash, proving tamper-evidence.
"@
    },
    # Stage 14: Chaos Engine & Multi-Rail Fallover
    @{
        stage = 14
        stageName = "The Chaos Engine & STIP Failover"
        company = "Netflix Chaos Engineering / Visa Core Switch"
        q = "How does the Chaos Engine prove zero double-debit balance loss under 3,000ms rail timeouts?"
        answer = @"
When upstream banking switches degrade, naive architectures either hang or leave balances deducted while counterparties never receive funds.
PayPulse Chaos Engine:
1. The 'Inject Rail Failure' dashboard button artificially injects a 3,000ms delay into the primary card rail.
2. The Resilience4j adaptive circuit breaker trips to OPEN when p99 exceeds 1,200ms.
3. The Saga Orchestrator catches the TimeoutError via the Transactional Outbox, triggering compensating rollback:
   - Restores debited balance to sender.
   - Emits REVERSAL_INITIATED journal entry.
   - Releases the Redlock fair mutex (wallet:lock:<id>).
4. Alternatively, dynamic routing reroutes the transaction to UPI 2.0 STIP (120ms p99). Net balance delta remains strictly INR 0.00 with ZERO double-debits.
"@
    },
    # Stage 15: Policy-as-Code WASM Hot-Reload
    @{
        stage = 15
        stageName = "Policy-as-Code (WASM) Hot-Reload"
        company = "Cloudflare Workers / Fastly Compute / Revolut Compliance"
        q = "How does Policy-as-Code WASM hot-reload deploy new compliance rules in 12ms with zero service restarts?"
        answer = @"
Hardcoding business rules in Java source code requires git commits, CI/CD builds, container rebuilds, and rolling pod restarts (minutes of lag and downtime).
PayPulse Policy-as-Code:
1. Compliance rules are written in Rego DSL and compiled into lightweight WebAssembly (WASM) bytecode (4,280 bytes).
2. The WASM module is hot-loaded into edge gateway memory in 12ms via atomic memory pointer swaps with ZERO service restarts.
3. Inbound payments exceeding configured limits (e.g. > INR 50,000) are immediately intercepted, transitioned to HELD state, and stamped with machine-readable deny reasons.
"@
    },
    # Stage 16: AI Agent Mandates (Biscuit Tokens)
    @{
        stage = 16
        stageName = "AI Agent Mandates & Biscuit Attenuation"
        company = "OpenAI Payments / Anthropic / Stripe Agents"
        q = "How does PayPulse enforce capability attenuation in agentic AI payments using Biscuit tokens?"
        answer = @"
AI bots cannot be given raw payment credentials or API keys because prompt injection or model hallucination can drain accounts.
PayPulse Verifiable Agent Mandates (VAM):
1. Agents receive cryptographically signed Biscuit tokens containing Ed25519 signatures and Datalog logic caveats:
   check_daily_cumulative_spend <= 10000 INR
   check_whitelisted_destinations(['AWS', 'GCP', 'Equinix'])
2. In our 6-transaction sequence simulator, the bot executes 5 micro-payments of INR 2,000 each (HTTP 200 OK, reaching the INR 10,000 limit).
3. The 6th transaction is blocked at the gateway with HTTP 422 MANDATE_BUDGET_EXCEEDED. Zero capital is leaked, and an admin 1-click kill switch can revoke the token instantly.
"@
    },
    # Stage 17: Modern Stack & Redis Sliding-Window Limiter
    @{
        stage = 17
        stageName = "Unified Modern Stack & Redis Sliding-Window Rate Limiter"
        company = "Stripe Core Ingress / Cloudflare / Brex"
        q = "Why choose a modern unified stack (FastAPI, PostgreSQL append-only event ledger, Redis sliding-window limiter, and Docker Compose) over a heavy 25-microservice JVM cluster?"
        answer = @"
Running 25 separate JVM instances requires 16+ GB of RAM, complex service discovery, and brittle Docker networking.
A Unified Modern FinTech Stack:
1. Async High-Throughput (FastAPI/Python 3.13): Non-blocking I/O handling tens of thousands of concurrent requests in <500 MB total RAM.
2. Immutable Event Sourcing (PostgreSQL + SQLAlchemy 2.0): Uses an append-only event_journal table with zero mutable SQL UPDATEs, making point-in-time state reconstruction deterministic (?as_of={t}).
3. Sliding-Window Rate Limiting (Redis Sorted Sets): Protects the ingress rail using exact millisecond sliding-window math (Max 5 tx/s per user via ZADD/ZREMRANGEBYSCORE) eliminating window-edge burst spam.
4. Simulated Kafka via Transactional Outbox: Uses Redis Pub/Sub and async workers to guarantee zero message loss without ZooKeeper overhead.
5. DevOps Simplicity: 1-click container orchestration via docker-compose.modern.yml with automated database migrations and health checks.
"@
    }
)

Write-Header "PAYPULSE FRONTIER LAB :: INTERACTIVE TECHNICAL VIVA SIMULATOR"
Write-Host "This simulator trains you for Tier-1 engineering panels (Stripe, Razorpay, JPMC, AWS)." -ForegroundColor White
Write-Host "Total Question Bank: $($questions.Count) deep architectural questions across all 17 modules." -ForegroundColor Gray
Write-Host ""

$score = @{ Mastered = 0; Good = 0; NeedsPractice = 0 }
$qIndex = 1

foreach ($item in $questions) {
    Clear-Host
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host "  QUESTION $qIndex of $($questions.Count) :: [$($item.stageName)]" -ForegroundColor Cyan
    Write-Host "  Target Panel: $($item.company)" -ForegroundColor Magenta
    Write-Host "==============================================================================" -ForegroundColor DarkCyan
    Write-Host ""
    Write-Host "$($item.q)" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "------------------------------------------------------------------------------" -ForegroundColor DarkGray
    Write-Host "Take 30 seconds to formulate your answer out loud or in your mind..." -ForegroundColor Gray
    Write-Host ""
    
    $null = Read-Host "When ready, press [ENTER] to reveal the Staff-Level Model Answer"
    
    Write-Host ""
    Write-Host "========================== STAFF-LEVEL MODEL ANSWER ==========================" -ForegroundColor Green
    Write-Host "$($item.answer)" -ForegroundColor White
    Write-Host "==============================================================================" -ForegroundColor Green
    Write-Host ""
    
    do {
        $rating = Read-Host "Self-Assessment -> [1] Needs Practice, [2] Good, [3] Mastered"
    } while ($rating -notmatch "^[1-3]$")
    
    switch ($rating) {
        "1" { $score.NeedsPractice++ }
        "2" { $score.Good++ }
        "3" { $score.Mastered++ }
    }
    
    $qIndex++
}

Clear-Host
Write-Header "VIVA DRILL COMPLETED :: FINAL SCORECARD"
Write-Host "  [+] Mastered:       $($score.Mastered) / $($questions.Count)" -ForegroundColor Green
Write-Host "  [~] Good:           $($score.Good) / $($questions.Count)" -ForegroundColor Yellow
Write-Host "  [-] Needs Practice: $($score.NeedsPractice) / $($questions.Count)" -ForegroundColor Red
Write-Host ""

$percent = [math]::Round((($score.Mastered * 1.0 + $score.Good * 0.7) / $questions.Count) * 100, 1)
Write-Host "Overall Technical Readiness: $percent%" -ForegroundColor Cyan
if ($percent -ge 80) {
    Write-Host "VERDICT: READY FOR TIER-1 FINTECH PANEL (Stripe, Razorpay, JPMC, AWS)!" -ForegroundColor Green
} else {
    Write-Host "VERDICT: Review FRONTIER_LAB_TECHNICAL_DEFENSE.md to polish theoretical edge cases." -ForegroundColor Yellow
}
Write-Host ""
