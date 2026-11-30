# ADR 0002: Homomorphic Encryption for Balance Queries vs Formal SMT Solvency Enforcement

## Status
**ACCEPTED** (Architecture Decision Record)

## Date
2026-11-27

## Context & Problem Statement
PayPulse users and institutional entities require balance confidentiality such that cloud operators, database administrators, or forensic attackers obtaining database backups cannot read account balances.

Homomorphic Encryption (specifically Microsoft SEAL or `tfhe-rs` implementing the Brakerski-Fan-Vercauteren [BFV] scheme) enables additive operations directly on ciphertexts:
$$E(m_1) \oplus E(m_2) = E(m_1 + m_2) \pmod t$$
Where $m$ represents transaction amounts in minor units (paise / cents).

However, introducing Homomorphic Encryption into a production institutional payment pipeline creates a severe architectural tension:
1. **The Server Cannot Compare Ciphertexts to Zero**: In BFV, evaluating $E(\text{balance}) \ge 0$ requires evaluating polynomial comparison circuits or interactive bootstrapping. Evaluating non-negativity over ciphertexts in pure FHE takes seconds per comparison, which is completely incompatible with PayPulse's sub-2ms payment settlement SLA.
2. **SMT Formal Guard & Fraud Detector Require Plaintext Semantics**: The Microsoft Z3 QF_LRA Formal Invariant Guard and the ML/Graph fraud engines must inspect numerical amounts and verify conservation ($B_{\text{new}} \equiv B_{\text{old}} - \text{Amount}$) and solvency ($B_{\text{new}} \ge 0$) in microseconds.

## Decision & Dual-Path Architecture

We resolve this conflict by establishing a **Dual-Path Settlement & Query Architecture**:

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                      PAYPULSE DUAL-PATH HOMOMORPHIC ENCRYPTION MODEL                    │
└────────────────────────────────────────────────────────────────────────────────────────┘

 [ CLIENT (Browser / Edge Service) ]
   - Holds Secret Key (sk) locally
   - Encrypts transaction delta in paise: c_i = BFV_Encrypt(delta_i, pk)
   - Decrypts returned balance: balance = BFV_Decrypt(c_balance, sk)
             │                                   ▲
             │ (POST Payment)                    │ (GET /balances/encrypted)
             ▼                                   │
 ┌───────────────────────────┐         ┌───────────────────────────┐
 │   WRITE / SETTLEMENT PATH │         │   CONFIDENTIAL QUERY PATH │
 │   (Authoritative Server)  │         │   (Homomorphic Evaluator) │
 ├───────────────────────────┤         ├───────────────────────────┤
 │ 1. Z3 SMT Formal Guard    │         │ 1. Fetches delta          │
 │    - Solvency: B >= 0     │         │    ciphertexts {c_1..c_n} │
 │    - Conservation: Exact  │         │ 2. Homomorphically adds:  │
 │ 2. Real-Time Fraud Engine │         │    c_sum = c_1 ⊕ .. ⊕ c_n │
 │ 3. Raft Log Commitment    │         │ 3. Returns c_sum to client│
 │ 4. Plaintext Ledger Sync  │         │    (Server CANNOT decrypt)│
 └───────────────────────────┘         └───────────────────────────┘
```

### 1. Authoritative Settlement Path (Trusted Server Plaintext)
- The server maintains the authoritative plaintext ledger for transaction execution.
- Before committing any payment, the Z3 SMT formal guard proves the four institutional safety invariants in $< 2\,\text{ms}$.
- **Honest Architectural Classification**: This is a **privacy-preserving query path**, not full confidential execution. Overdraft enforcement is executed by the trusted server on the write path.

### 2. Confidential Query Path (Homomorphic Evaluation)
- For balance audit and client queries, the server does not return the plaintext balance.
- When transactions occur, the client provides an encrypted transaction ciphertext $c_i = \text{Enc}_{pk}(\Delta_i)$, or the server ingests $c_i$.
- On balance query, the server homomorphically aggregates all transaction ciphertexts:
  $$c_{\text{balance}} = c_{\text{checkpoint}} \oplus \sum_{i=1}^k c_i$$
- The server transmits $c_{\text{balance}}$ to the client.
- The client decrypts $c_{\text{balance}}$ locally using its private key $sk$.
- **Testable Assertion**: The server process never holds or has access to the client secret key $sk$.

## Noise Budget Management & Checkpointing

1. **Noise Growth**: Each homomorphic addition introduces a small amount of invariant noise $v$. In BFV:
   $$\text{Noise}(c_1 \oplus c_2) \approx \text{Noise}(c_1) + \text{Noise}(c_2)$$
   If too many additions occur without decryption, the noise budget is exhausted, causing decryption failure.
2. **Periodic Encrypted Checkpoints**:
   - To prevent noise budget exhaustion and avoid summing thousands of historical transactions on every query, PayPulse introduces **Encrypted Daily Running Checkpoints**.
   - At end-of-day (EOD), the client participates in a checkpoint cycle: the client decrypts the daily balance, re-encrypts a fresh zero-noise checkpoint $c_{\text{EOD}}$, and uploads it.
   - Subsequent queries only need to sum $c_{\text{EOD}}$ plus the intra-day delta ciphertexts ($k \le 100$), guaranteeing the noise budget remains well within the safety margin ($> 30\text{ dB}$).

## Threat Model & Security Guarantees

| Adversary / Threat | Protected? | Rationale & Limitations |
| :--- | :---: | :--- |
| **Database Thief (Stolen SQL Dump)** | **YES** | Balances in the encrypted query store are BFV ciphertexts. Without $sk$, attacker cannot compute balance. |
| **Curious Cloud Operator (Passive Read)** | **YES** | Memory dumps of the query service only reveal evaluated ciphertexts and public evaluation keys. |
| **Malicious Server (Active Write)** | **PARTIAL** | The server could omit a transaction from the sum; mitigated by Merkle event-log inclusion proofs. |
| **Traffic / Metadata Analysis** | **NO** | BFV protects balance amounts; it does NOT hide transaction timing, request size, or IP network metadata. |
| **Client Key Loss** | **N/A** | If client loses $sk$, client cannot decrypt encrypted query responses. Server can regenerate ciphertext from ledger only if authorized via recovery protocol. |

## Consequences & Mitigations
- All mock schemes or local Python BFV polynomial arithmetic implementations in tests will be explicitly marked `SIMULATED_BFV_EVALUATOR`.
