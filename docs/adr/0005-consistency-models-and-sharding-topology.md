# ADR 0005: Data Consistency Models and Database Sharding Topology

## Status
**ACCEPTED** (Architecture Decision Record)

## Date
2026-11-30

## Context & Problem Statement
A real-time UPI and micro-payment platform operates under conflicting database requirements:
1. **Financial Ledger Invariants (Zero-Tolerance for Imbalance)**: Balances can NEVER go negative, debits must strictly match credits, and double-spending during network retries must be physically impossible.
2. **Read Scalability for User History**: Millions of concurrent consumers check transaction passbooks, payment statuses, and profile information simultaneously.
3. **Multi-Tenant Scalability**: Account data must scale horizontally across multiple database nodes without single-table bottlenecking.

## Decision: Dual Consistency Hierarchy & Sharding Topology

```
┌──────────────────────────────────────────────────────────────────────────────────┐
│                      PAYPULSE DATA CONSISTENCY TOPOLOGY                          │
└──────────────────────────────────────────────────────────────────────────────────┘

       DATA CLASSIFICATION            CONSISTENCY MODEL              DATA STORE
  ┌───────────────────────────┐     ┌──────────────────┐     ┌───────────────────────┐
  │ Account Balances & Ledger │ ──► │  CP (Strong)     │ ──► │ Sharded PostgreSQL    │
  │ Outbox & Sagas            │     │  Linearizable    │     │ + Raft FSM Quorum     │
  └───────────────────────────┘     └──────────────────┘     └───────────────────────┘
  ┌───────────────────────────┐     ┌──────────────────┐     ┌───────────────────────┐
  │ Transaction History       │ ──► │  AP (Eventual)   │ ──► │ CQRS Read Projections │
  │ Profiles & Analytics      │     │  Tunable Stale   │     │ (ClickHouse / Redis)  │
  └───────────────────────────┘     └──────────────────┘     └───────────────────────┘
```

### 1. Consistency Model per Data Type

| Data Entity | Model | Isolation Level | Primary Guarantee | Rationale |
| :--- | :---: | :---: | :--- | :--- |
| **Account Balances** | **CP** | Serializable / Pessimistic Row Lock | Strict Linearizability | Prevents overdraft and double-spending under concurrent bursts. |
| **Double-Entry Ledger** | **CP** | Append-Only (Immutable) | Zero-Sum ($\sum \text{Delta} = 0$) | Auditable double-entry accounting where entries cannot be mutated or deleted. |
| **Transactional Outbox** | **CP** | Read Committed (Same Tx as Ledger) | Atomicity with Business Write | Ensures events are emitted if and only if the ledger commit succeeds. |
| **Transaction History** | **AP** | Read Committed (Replica) | Eventual Consistency ($< 500\,\text{ms}$) | Consumers tolerate seconds-old history reads; eliminates read lock contention on the write master. |
| **User & Merchant Profiles** | **AP** | Read Uncommitted / Cached | Monotonic Read | Cached in Redis with TTL and invalidated on metadata change. |

### 2. Sharding Key Strategy

* **Partition Key: `account_id` (UUIDv4)**:
  * All ledger entries, outbox records, and balance records for a given user or merchant reside on the same logical shard.
  * Formula: $\text{Shard ID} = \text{MurmurHash3}(\text{account_id}) \pmod N$
* **Handling Cross-Shard Transfers**:
  * In UPI, sender and receiver frequently reside on different database shards.
  * Rather than relying on distributed two-phase commit (2PC) which degrades latency during WAN jitters, PayPulse implements an **Orchestrated Saga**:
    1. **Step 1 (Shard A)**: Debit sender balance atomically and append `DEBIT` ledger entry; write `TRANSFER_INITIATED` outbox event.
    2. **Step 2 (Kafka Pipeline)**: Deliver event to consumer on Shard B.
    3. **Step 3 (Shard B)**: Credit receiver balance atomically and append `CREDIT` ledger entry; acknowledge receipt.
    4. **Compensating Rollback**: If receiver account is frozen or validation fails, a compensating `CREDIT_REVERSAL` transaction restores Shard A balance.

### 3. Integration with Multi-Region Raft & CRDT Architecture (ADR 0001)
* **Intra-Region Shards**: Managed via local Raft consensus clusters across 3 Availability Zones (AZs) to guarantee zero loss on node failure.
* **Inter-Region Escrow (CRDT PN-Counters)**: Multi-region roaming balances utilize bounded regional quotas (e.g. $Q_{\text{mumbai}} + Q_{\text{delhi}} \le \text{Total Balance}$), allowing local linearizable debits without inter-region WAN roundtrips.
