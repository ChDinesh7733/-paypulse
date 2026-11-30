# ADR 0007: Automated Reconciliation Architecture: Stream-First (Kappa) vs Lambda Pipeline

## Status
**ACCEPTED** (Architecture Decision Record)

## Date
2026-11-30

## Context & Problem Statement
In high-throughput instant payment networks (UPI, IMPS, RTGS, FedNow), settlement files from partner sponsor banks, payment service providers (PSPs), and clearing switches (simulated NPCI) arrive irregularly:
- Files arrive hours late, out of chronological order, occasionally duplicated, or with injected discrepancies (e.g., fee mismatches, currency rounding errors, or missing transactions).
- Traditional batch reconciliation (running once at 02:00 AM) leaves settlement discrepancies unnoticed during festive sale events, exposing the enterprise to multi-million dollar liquidity float holes.
- The pipeline must provide instant settlement visibility while handling late arrivals without false-positive break noise.

## Decision: Stream-First (Kappa) Architecture with Temporal Durable Workflows

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│               PAYPULSE STREAM-FIRST (KAPPA) RECONCILIATION TOPOLOGY                    │
└────────────────────────────────────────────────────────────────────────────────────────┘

 [ Internal Ledger Events ]                 [ Simulated NPCI / Bank Raw Files ]
             │                                              │
             ▼                                              ▼
   [ Kafka: ledger.settled ]                      [ Kafka: external.clearing ]
             │                                              │
             └──────────────────────┬───────────────────────┘
                                    ▼
                 ┌──────────────────────────────────────┐
                 │     Stream Matching Engine (Kappa)   │
                 │   - Key: Stable UTR / TxReference    │
                 │   - 120-minute Tolerance Window      │
                 │   - Dynamic State Machine            │
                 └──────────────────┬───────────────────┘
                                    │
        ┌───────────────────────────┼───────────────────────────┐
        ▼                           ▼                           ▼
 ┌──────────────┐           ┌──────────────┐            ┌──────────────┐
 │   MATCHED    │           │ PENDING_HOLD │            │  BREAK ALERT │
 │ (Instant Ack)│           │ (Within Win) │            │ (True Discr) │
 └──────┬───────┘           └──────────────┘            └───────┬──────┘
        │                                                       │
        ▼                                                       ▼
 ┌──────────────┐                                       ┌──────────────┐
 │  ClickHouse  │                                       │   Temporal   │
 │  Analytics   │                                       │  Dispute WF  │
 └──────────────┘                                       └──────────────┘
```

### 1. Architectural Foundations

1. **Kappa Stream-First Processing**:
   - Single processing model for both real-time events and replayed historical batches.
   - Kafka topics (`ledger.events.settled` and `bank.settlement.raw`) are consumed with a stateful 2-hour window.
2. **Stable Matching Keys**:
   - Every transaction is assigned an immutable 12-character alphanumeric **Unique Transaction Reference (UTR)** or UUID.
   - Both internal ledger entries and external bank records index on this key.
3. **Reconciliation State Machine**:
   - `MATCHED`: Internal debit/credit perfectly matches the bank clearing record (amount, currency, status).
   - `PENDING_IN_WINDOW`: Internal transaction exists but bank confirmation has not arrived yet, or vice versa (within 120-minute grace window).
   - `BREAK_AMOUNT_MISMATCH`: Transaction IDs match but settled gross amount differs.
   - `BREAK_MISSING_INTERNAL`: Bank deducted funds but internal ledger has zero trace (ghost charge).
   - `BREAK_MISSING_EXTERNAL`: Internal ledger marked complete but bank has no record.
4. **Noise Suppression via Tolerance Windows**:
   - Transactions inside the 120-minute tolerance window are classified as `PENDING` and **DO NOT** trigger operations alerts.
   - Only when a transaction ages past the window or contains an irreconcilable discrepancy is a `BREAK` logged.
5. **Temporal Workflow Integration**:
   - Genuine breaks trigger durable Temporal workflows that manage automated partner bank status polling, dispute generation, and human-in-the-loop compliance review.
6. **Analytics & Proof in ClickHouse**:
   - Real-time aggregation tables track:
     - Match rate percentage (target: $> 99.98\%$).
     - Break aging buckets ($< 1\text{h}$, $1\text{--}4\text{h}$, $> 24\text{h}$).
     - Mathematical proof that settlement totals reconcile with the internal double-entry ledger.

## Simulation Boundary & Truth in Advertising
> [!NOTE]
> All partner bank clearing files, NPCI UPI settlement logs, and SWIFT/ISO 20022 message exchanges are simulated synthetically within PayPulse test harnesses to model network delays, packet drops, and fee discrepancies under controlled, repeatable conditions.
