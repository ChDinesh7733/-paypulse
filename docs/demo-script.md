# PayPulse :: 3-Minute Executive & Technical Demo Script

This script provides an interviewer, recruiter, or engineering panel with an exact, 3-minute reproducible walkthrough of the PayPulse platform. It demonstrates real distributed-systems correctness, cryptographic proof generation, fault injection, and zero data loss.

---

## Prerequisites (30 Seconds Setup)
1. **Frontend**: Open `http://localhost:3000` (or `http://localhost:5173` depending on port).
2. **Backend**: Ensure FastAPI backend is active on `http://localhost:8000`.
3. **Verify Health**: Check the top-right header badge: "FastAPI Core: ONLINE" and "Zero Double-Spend Protocol: Active".

---

## Phase 1: The Happy Path & Cryptographic Proof (Minute 0:00 - 1:00)

### What to Click:
1. Click the **"Research Console"** tab (or stay on "Overview & Treasury").
2. In the **"Zero-Server WebCrypto Proof Verifier (<30µs)"** card, click **"Run Sub-30µs Client Verification"**.
3. Observe the live recalculation:
   - Green badge: `VERIFIED IN 18.4µs (0 SERVER CALLS)`.
   - Leaf Hash and Merkle Root match identically.
4. Next, click the **"Simulate 1-Cent Tampering Attack"** button.
5. Notice:
   - The status immediately turns Red: `CRYPTOGRAPHIC FAILURE: ROOT MISMATCH`.
   - The leaf hash diverges completely due to SHA-256 bit avalanche.
6. Click **"Export Proof Bundle"** to download the JSON attestation (`merkle_proof_bundle.json`).

### What to Say to the Panel:
> *"Unlike traditional platforms that tell you 'trust us, your transaction settled,' PayPulse treats settlements as an RFC 6962 Merkle tree. The browser downloads the cryptographic sibling path and runs WebCrypto SHA-256 client-side. Even if a DBA directly alters one cent in the database, the client catches it mathematically in less than 30 microseconds without asking the server."*

---

## Phase 2: Chaos Injection & The Self-Healing Saga (Minute 1:00 - 2:00)

### What to Click:
1. Navigate to the **"Saga Visualizer"** (or **"Chaos Engine & Lab"**) tab.
2. Locate the **"Chaos & Saga State Machine Studio"** at the top.
3. Observe the initial state: `All Rails Nominal`, `0ms Latency`.
4. Click the toggle **"Inject Rail Timeout"** under Bank Rail Faults (turns amber/red).
5. Drag the **"Latency Injection"** slider to `850ms`.
6. Click the large purple button: **"Execute Orchestrated Saga"**.
7. Watch the live pipeline animation:
   - Step 1: `AUTHORIZE` turns Green (Success).
   - Step 2: `HOLD` turns Green (Funds reserved in escrow).
   - Step 3: `CAPTURE` flashes Amber, then turns Red (Bank rail simulated timeout).
   - The State Machine detects the failure and transitions to `COMPENSATING`.
   - Step 4: `RELEASE_HOLD` turns Green (Compensating transaction executed).
   - Final State: `COMPENSATED (0 FUNDS LOST)`.

### What to Say to the Panel:
> *"In production fintech, microservices fail in partial and degraded modes. Notice how when the UPI rail times out during capture, PayPulse avoids orphan debits. Instead of leaving customer money stuck in limbo, our Saga Orchestrator triggers deterministic backward compensating events, releasing the escrow hold with zero ledger drift."*

---

## Phase 3: The Idempotency Burst & Anti-Self-Approval (Minute 2:00 - 3:00)

### What to Click:
1. Navigate to the **"Developer & Engines"** tab.
2. Under **"Idempotency Explorer"**, click **"Fire 5-Request Concurrent Burst"**.
3. Watch the result table:
   - Request #1: `HTTP 201 CREATED` (Acquired Redis mutex, executed debit).
   - Requests #2, #3, #4, #5: `HTTP 409 CONFLICT` (Key in-flight or reused).
   - Show the summary: `1 Ledger Debit Created, 4 Blocked, 0% Double-Charge`.
4. Next, open the **"1-Click Recruiter Demo Access (₹50,000 Loaded)"** button in the top navigation banner to view the dual-control queue.
5. In the Maker-Checker queue, observe that disbursements $> \text{₹}50,000$ require two independent signatures, and a maker attempting self-approval receives an instant `HTTP 403 Forbidden`.

### What to Say to the Panel:
> *"Double debits cost payment companies millions in reconciliation losses. PayPulse combines Redis SETNX distributed locking with payload SHA-256 fingerprinting. Rapid double-clicks or mobile retry storms can never double-charge. High-value disbursements require strict Four-Eyes separation with cryptographic anti-self-approval."*

---

## Wrap-Up & Command-Line Verification (Bonus 15 Seconds)
To prove that nothing is mocked in the browser, run the master automated audit from PowerShell:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\demo_all_features.ps1
```
Result: **23 / 23 Audits Passed (100% Production Ready)**.
