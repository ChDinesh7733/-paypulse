# ADR 0004: Language and Technology Stack Selection for High-Throughput UPI Core

## Status
**ACCEPTED** (Architecture Decision Record)

## Date
2026-11-30

## Context & Problem Statement
PayPulse is designed as a mission-critical, high-throughput UPI (Unified Payments Interface) and micro-payment settlement engine capable of sustaining extreme transactional bursts (festive sales, national bill-pay deadlines, e.g. 50,000+ payment requests per second) with:
1. **Zero Data Loss**: Strict double-entry accounting guarantees where debits and credits sum to zero.
2. **Sub-50ms p99 Latency**: Near-instant user experience across authorization, scoring, and ledger writes.
3. **Resilience**: Fault tolerance under network partitions, hardware degradation, and dependent service failures.

The engineering challenge requires selecting the programming language and runtime framework for the core subsystems:
- Subsystem 1: Payment Processing and Double-Entry Ledger
- Subsystem 2: High-Velocity Fraud and Anomaly Detection Engine
- Subsystem 3: Multi-Region Active-Active Wallet
- Subsystem 4: Automated Reconciliation and Settlement Pipeline

The primary candidates considered:
- **Option A: Pure Go (Golang)**: Lightweight goroutines, fast startup, compiled static binaries.
- **Option B: Pure Java 17 / Spring Boot 3.2.5**: Rich enterprise financial ecosystem, Project Loom virtual threads, mature database drivers, industrial ORMs, and extensive Kafka/RocksDB bindings.
- **Option C: Unified Polyglot Architecture (Java 17 Spring Boot + Python 3.13 FastAPI Engine)**: Capitalizes on existing certified cryptographic and SMT formal verification research layers (Z3, PQC ML-DSA-65, Halo2 zkML, Raft FSM) while using Java for distributed enterprise microservices and Kafka streams.

## Decision & Justification

We accept **Option C: Polyglot Distributed Stack (Java 17 Spring Boot 3.2.5 with Project Loom Virtual Threads + Python 3.13 Formal Engine)** with clearly defined bounded contexts:

### 1. Payment Processing & Double-Entry Ledger: Java 17 + Spring Boot 3.2.5
* **Virtual Threads (Project Loom)**: Eliminates thread-per-request OS thread exhaustion during high concurrency bursts without reactive callback hell.
* **ACID Transaction Management**: Spring `@Transactional` with strict isolation (`ISOLATION_SERIALIZABLE` / `ISOLATION_READ_COMMITTED` with `SELECT ... FOR UPDATE`) guarantees balanced double-entry accounting entries.
* **Redisson Distributed Locks**: Implements Redlock with lexicographical key ordering to prevent deadlock on two-party transfers.
* **Kafka Integration**: Native transactional producer for the Transactional Outbox relay.

### 2. High-Velocity Fraud Detection: RocksDB + In-Memory Sliding Windows
* High-performance sliding-window state store utilizing memory-mapped structures and RocksDB to score incoming payment events within $< 50\,\text{ms}$ at p99.

### 3. Formal Invariant Verification & Cryptographic Agility: Python FastAPI Micro-Engine
* Reuses existing certified modules:
  - Z3 SMT solver for pre-commit mathematical balance invariants.
  - TenSEAL BFV Homomorphic balance aggregation.
  - Halo2 zkML fraud proof generation.
  - FIPS 204 ML-DSA-65 post-quantum hybrid signatures.

### 4. Automated Reconciliation: Stream-First (Kappa) + Temporal Workflows
* Stream processing on immutable event logs with deduplication by Unique Transaction Reference (UTR).

## System Classification & Simulation Boundary Notice
> [!IMPORTANT]
> **SIMULATION NOTICE**: All external interfaces (NPCI UPI Switch, Partner Bank CBS, and Remittance Clearing Files) are **STRICTLY SIMULATED** for architectural validation and performance benchmarking. PayPulse does not connect to live Indian banking rails or make commercial compliance claims.

## Consequences & Mitigations
- **JVM Garbage Collection Pauses**: Mitigated by configuring ZGC (`-XX:+UseZGC`) ensuring sub-millisecond GC pauses under memory pressure.
- **IPC Overhead**: Internal inter-service communications use binary protocols (gRPC / Protobuf) and high-speed local loopback streaming.
