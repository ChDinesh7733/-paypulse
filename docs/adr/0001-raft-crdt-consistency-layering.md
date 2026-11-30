# ADR 0001: Raft Consensus vs Multi-Region CRDT Consistency Layering

## Status
**ACCEPTED** (Architecture Decision Record)

## Date
2026-11-27

## Context & Problem Statement
PayPulse is an event-sourced institutional ledger platform operating across geographically distributed regions (e.g. `region_a_mumbai` and `region_b_singapore`). The platform requires both:
1. **Strict Linearizable Commits**: High-throughput transaction settlement where double-debits are strictly forbidden, FSM commands apply deterministically, and read-your-writes / linearizable reads are guaranteed locally.
2. **Multi-Region Fault Tolerance & Disaster Recovery**: High availability across continental WAN boundaries without incurring the prohibitive 60–120ms round-trip cross-ocean latency on every single write tick.

This creates a fundamental consistency conflict between **Raft Consensus** (strong consistency, CP) and **Conflict-Free Replicated Data Types (CRDTs)** (eventual convergence, AP).

## Decision & Layered Architecture

We resolve this architectural conflict through a **two-tier hierarchical consistency model**:

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                                 PAYPULSE DUAL-TIER TOPOLOGY                            │
└────────────────────────────────────────────────────────────────────────────────────────┘
          REGION A (Mumbai)                                  REGION B (Singapore)
┌──────────────────────────────────────┐           ┌──────────────────────────────────────┐
│  Tier 1: Intra-Region Raft Cluster   │           │  Tier 1: Intra-Region Raft Cluster   │
│  [Node 1 (L)] ◄─► [Node 2] ◄─► [Node 3]          │  [Node 4 (L)] ◄─► [Node 5] ◄─► [Node 6]
│  - Authoritative CP Local Ledger     │           │  - Authoritative CP Local Ledger     │
│  - Linearizable Commits (Majority)   │           │  - Linearizable Commits (Majority)   │
│  - Deterministic FSM & SMT Guard     │           │  - Deterministic FSM & SMT Guard     │
│  - Idempotency Deduplication         │           │  - Idempotency Deduplication         │
└──────────────────┬───────────────────┘           └───────────────────┬──────────────────┘
                   │                                                   │
                   │          Tier 2: Inter-Region CRDT Layer          │
                   └───────────────────► [ WAN ] ◄─────────────────────┘
                         State-Based PN-Counter with Bounded Quotas
                         (Q_mumbai + Q_singapore <= Total Balance)
                         Asynchronous Anti-Entropy Replication
```

### Layer 1: Intra-Region Authoritative Ledger (Raft Consensus, CP)
- **Role**: Inside each geographic region, a multi-node Raft consensus cluster (3 to 5 nodes) acts as the sole authoritative ledger.
- **Invariants Enforced**:
  - All write commands (`POST /payments/execute`) go through the local Raft leader. Followers forward or redirect requests.
  - Commits require a strict majority quorum ($N/2 + 1$).
  - Deterministic Finite State Machine (FSM): Commands apply sequentially to the local SQLite/PostgreSQL append-only event log.
  - SMT Formal Solvency Guard (Z3): Evaluated inside the commit pipeline before log entry replication.
  - In-FSM Idempotency Deduplication: Prevents double-application during leader failover and retries.
  - Read Modes:
    - `Linearizable`: Evaluated via leader lease / `ReadIndex` confirmation from majority quorum.
    - `Follower-Stale`: Explicitly flagged in API responses (`x-paypulse-consistency: STALE_FOLLOWER`).

### Layer 2: Inter-Region Synchronization (Bounded CRDT PN-Counter, AP)
- **Role**: Across regions, state is synchronized asynchronously over WAN using state-based PN-Counters with bounded regional escrow quotas.
- **Invariants Enforced**:
  - The total account balance $B$ is partitioned into regional spending allowances:
    $$Q_{\text{mumbai}} + Q_{\text{singapore}} \le B$$
  - A region may debit locally without cross-region locks **if and only if**:
    $$\text{LocalDebits}_r + \text{Amount} \le Q_r$$
  - Anti-Entropy protocol runs in the background exchanging state vectors $(P, N, Q, \text{version})$.
  - During total transatlantic/cross-ocean WAN partition, both regions remain online and process debits within their allocated quotas with zero cross-region overdraft.

## CAP Theorem Trade-Off Matrix

| Dimension | Intra-Region (Raft Consensus) | Inter-Region (CRDT Bounded Quotas) |
| :--- | :--- | :--- |
| **CAP Classification** | **CP** (Consistency + Partition Tolerance) | **AP** (Availability + Partition Tolerance) |
| **Write Availability** | Requires majority ($2/3$ or $3/5$ nodes). Minority side rejects writes. | $100\%$ available up to allocated quota $Q_r$. Fails closed once quota exhausted. |
| **Commit Latency** | $< 5.0\,\text{ms}$ LAN round-trip. | Local execution $< 1.0\,\text{ms}$; WAN sync asynchronous (50–200ms lag). |
| **Linearizability** | Strict serializability / linearizable FSM order. | Eventual convergence (monotonic Join-Semilattice join $A \sqcup B$). |
| **Split-Brain Defense** | Term counter & majority voting prevent split-brain leaders. | Vector clocks & bounded escrow mathematically prevent negative balance. |
| **Failure Mode** | Leader crash triggers $\approx 150\text{–}300\,\text{ms}$ election; writes queue. | Network partition permits isolated spend up to quota; zero double-spends. |

## Consequences & Mitigations
1. **Quota Exhaustion**: If a region consumes its quota $Q_r$ while partitioned from other regions, it cannot execute further debits until connectivity is restored or a quota rebalancing transaction commits. This is the desired institutional safety property (favoring solvency over unbounded overdraft).
2. **Simulation Demarcation**: All inter-region WAN latency injection and network partition drills in tests are explicitly tagged as `SIMULATED_WAN_PARTITION` and `SIMULATED_CROSS_REGION_SYNC`.
