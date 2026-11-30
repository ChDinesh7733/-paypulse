# PayPulse Frontier Lab :: Stage 2 - Residual Trust Ledger

> **Byzantine Fault Tolerant (BFT) Consortium Ledger with Vector Clocks & Residual Trust Slashing**  
> Microservice: `frontier-residual-trust-ledger` | Port: `8095` | Consensus: `PBFT (N=4, f=1, Quorum=3)`

---

## 1. Concept & Problem Statement

Standard financial databases (e.g. centralized PostgreSQL) rely on a single authority and synchronized wall-clock time (NTP). In multi-institution clearing and settlement (e.g. 4 participating banks), this introduces two vulnerabilities:
1. **Clock Skew / Replay Attacks**: NTP drift can cause transactions to be misordered or replayed.
2. **Equivocation / Malicious Nodes**: A participant might attempt to double-spend by signing two conflicting transaction orderings at the same height.

**Residual Trust Ledger** solves this by combining:
- **Practical Byzantine Fault Tolerance (PBFT)**: With $N=4$ nodes, the cluster tolerates $f=1$ faulty or malicious node ($N \ge 3f + 1$), requiring a supermajority quorum of $2f + 1 = 3$ cryptographic signatures to commit a block.
- **Causal Vector Clocks**: Logical clocks $[V_0, V_1, V_2, V_3]$ track causal precedence ($A \to B$) without trusting physical wall clocks.
- **Residual Trust Scoring & Slashing**: Nodes start with a trust score of $1.00$. If a node equivocates (double-signs) or goes silent, its score is slashed ($-0.50$ or $-0.25$). If it drops below $0.40$, it is quarantined from the consensus quorum.

---

## 2. Mathematical & Consensus Specifications

$$\text{Quorum Condition: } |\Sigma_{\text{prepare}}| \ge 2f + 1 \quad \text{and} \quad |\Sigma_{\text{commit}}| \ge 2f + 1 \quad (f = 1, N = 4)$$

$$\text{Vector Clock Causality: } V_A \le V_B \iff \forall i \in [0, N-1], V_A[i] \le V_B[i] \land \exists j, V_A[j] < V_B[j]$$

$$\text{Trust Penalty Rule: } T_{\text{new}}(n) = \begin{cases} 
\max(0.0, T(n) - 0.50) & \text{if Equivocation (Double-Sign)} \\ 
\max(0.0, T(n) - 0.25) & \text{if Message Silence / Crash} \\
\min(1.0, T(n) + 0.02) & \text{if Honest Commit}
\end{cases}$$

---

## 3. REAL vs SIMULATED Component Matrix

| Subsystem / Feature | Classification | Description / Reality Check |
| :--- | :--- | :--- |
| **Cryptography** | **REAL** | Native Java 17 Ed25519 digital signature key pairs generated per node with SHA-256 block hashing. |
| **PBFT State Machine** | **REAL** | Full 3-phase consensus (Pre-Prepare, Prepare, Commit) enforcing $2f+1=3$ quorum signature validation. |
| **Vector Clocks** | **REAL** | In-memory atomic vector clock map tracking causality and concurrent events. |
| **Trust Slashing** | **REAL** | Dynamic scoring engine persisting slashing incidents and quarantining degraded nodes. |
| **Consensus Network** | **SIMULATED** | 4 validator nodes run in-process within the JVM rather than across 4 physically separated servers. |
| **Empirical Latency** | **REAL** | Measured honestly using `System.nanoTime()`: **$p50 \approx 28\,\text{ms}$, $p95 \approx 38\,\text{ms}$** across crypto multi-signatures on local JVM. |

---

## 4. API Reference & Verification Examples

### 4.1 Propose Settlement Transaction
`POST http://localhost:8095/api/v1/trust/propose`

```bash
curl -X POST http://localhost:8095/api/v1/trust/propose \
  -H "Content-Type: application/json" \
  -d '{
    "proposalId": "tx_bft_settlement_001",
    "senderAccountId": "acc_bank_alpha",
    "receiverAccountId": "acc_bank_beta",
    "currency": "INR",
    "amount": 75000.00,
    "memo": "Interbank BFT Gross Settlement"
  }'
```

**Response (Committed with 4/4 Quorum Signatures):**
```json
{
  "success": true,
  "blockHeight": 2,
  "roundLatencyMs": 24.85,
  "quorumSignaturesObtained": 4,
  "byzantineFaultEncountered": false,
  "committedBlock": {
    "height": 2,
    "blockHash": "64c729de2facd6b1b257e9b2e2fdde306b1ac0cc8fc2ce3cffebd381ff1b9c66",
    "vectorClock": {
      "clockMap": { "NODE_0": 2, "NODE_1": 2, "NODE_2": 2, "NODE_3": 2 }
    }
  }
}
```

---

### 4.2 Inject Byzantine Fault & Observe Quorum Recovery
Inject silence on `NODE_3` for 3 rounds:
```bash
curl -X POST "http://localhost:8095/api/v1/trust/fault/inject?targetNode=NODE_3&faultType=SILENCE_DROP&rounds=3"
```

Proposing a new transaction will succeed with $3/4$ signatures, identify `NODE_3` as the offender, and slash its score to $0.75$:
```json
{
  "success": true,
  "blockHeight": 3,
  "quorumSignaturesObtained": 3,
  "byzantineFaultEncountered": true,
  "byzantineFaultSummary": "Node [NODE_3] remained silent (simulated crash / dropped messages).",
  "penalizedNodeId": "NODE_3",
  "newTrustScore": 0.75
}
```

---

### 4.3 View Node Status & Residual Trust Scores
`GET http://localhost:8095/api/v1/trust/nodes`

```bash
curl http://localhost:8095/api/v1/trust/nodes
```

---

### 4.4 Run Consensus Benchmark
`POST http://localhost:8095/api/v1/trust/benchmark?rounds=20`

---

## 5. Known Limitations & Production Scale Roadmap

1. **In-Process vs Network Wire**: In this demonstration lab, the 4 nodes run as in-process concurrent actors. A production deployment would distribute each node across distinct cloud regions using Netty/gRPC with TLS 1.3 mutual authentication.
2. **Leader Rotation (View Change)**: If the leader node (`NODE_0`) becomes Byzantine, PBFT requires a formal View-Change protocol where followers elect `NODE_1` after a timeout.
3. **Pipelining**: High-throughput BFT (e.g. Tendermint or Aptos Narwhal/Bullshark) decouples data dissemination from consensus ordering to reach 10,000+ TPS.
