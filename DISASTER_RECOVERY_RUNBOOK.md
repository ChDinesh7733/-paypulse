# PayPulse :: Disaster Recovery & High-Availability Runbook

**Mission**: Enterprise Business Continuity, Active-Active Resilience, and Zero Data Loss Protocol  
**RPO (Recovery Point Objective)**: **0 Seconds** (Zero lost financial transactions)  
**RTO (Recovery Time Objective)**: **< 30 Seconds** (Automated failover and pod self-healing)  
**Classification**: FinTech Tier-1 Mission-Critical Infrastructure  

---

## 1. Resilience & RPO/RTO Invariants

```text
┌──────────────────────────────────────┬────────────────────────┬──────────────────────────────────────────┐
│ Failure Domain                       │ Target RPO             │ Target RTO / Recovery Mechanism          │
├──────────────────────────────────────┼────────────────────────┼──────────────────────────────────────────┤
│ Kubernetes Worker Node Failure       │ 0 Seconds              │ < 10s (Automated K8s pod rescheduling)   │
│ Redis Cache Master Node Partition    │ 0 Seconds              │ < 5s (Redis Sentinel / Cluster failover) │
│ Apache Kafka Broker Crash            │ 0 Seconds              │ 0s (ISR replication factor = 3)          │
│ PostgreSQL Primary Database Outage   │ 0 Seconds (Sync WAL)   │ < 25s (Aurora Multi-AZ VIP failover)     │
│ Clearing Partner Bank Timeout (504)  │ 0 Seconds              │ Immediate (Resilience4j Circuit Breaker) │
└──────────────────────────────────────┴────────────────────────┴──────────────────────────────────────────┘
```

---

## 2. Failure Scenarios & Standard Operating Procedures (SOP)

### Scenario A: Redis Cluster Partition & Redlock Split-Brain Protection
* **Trigger**: Network partition between AWS Availability Zone `us-east-1a` and `us-east-1b`.
* **Risk**: Two nodes claiming to hold the distributed fair lock on `wallet:lock:acc_99`.
* **Automated Defense**:
  1. Redlock algorithm requires acquisition across $\lfloor N/2 \rfloor + 1$ nodes (quorum of 2 out of 3 master nodes).
  2. If quorum is not established within 3,000ms, all partial lock acquisitions are immediately rolled back with `DEL` commands.
  3. Client receives HTTP `503 Service Unavailable: Mutex Quorum Unreachable` rather than executing conflicting writes.
* **Manual Verification Command**:
  ```bash
  redis-cli -c -h redis-master.redis.svc.cluster.local cluster nodes | grep fail
  ```

---

### Scenario B: Kafka Poison Pill & Dead Letter Topic (DLT) Recovery
* **Trigger**: A malformed payment event arrives on Kafka topic `payment-events` causing deserialization exceptions.
* **Automated Defense**:
  1. `SeekToCurrentErrorHandler` retries consumption up to 3 times with exponential backoff (1s, 2s, 4s).
  2. On 4th failure, `DeadLetterPublishingRecoverer` intercepts the record and routes it to `payment-events.DLT`.
  3. The main consumer group continues unblocked; consumer lag remains at 0.
* **Operator Replay Procedure**:
  ```bash
  # Step 1: Inspect poison pill in Dead Letter Topic
  kafka-console-consumer --bootstrap-server localhost:9092 --topic payment-events.DLT --from-beginning --max-messages 5

  # Step 2: Fix root cause payload schema or consumer logic
  # Step 3: Trigger Transactional Outbox replay worker to republish events
  curl -X POST http://localhost:8082/api/v1/payments/admin/outbox/replay
  ```

---

### Scenario C: Transactional Outbox Dual-Write Recovery
* **Trigger**: Payment microservice pod crashes after committing PostgreSQL order but before publishing message to Kafka broker.
* **Automated Defense**:
  1. The payment record and the `OutboxEvent` were committed in the **same atomic ACID database transaction**.
  2. The outbox record remains in status `PENDING`.
  3. The surviving replica's `@Scheduled` `OutboxPublisherWorker` polls un-published events older than 10 seconds:
     ```sql
     SELECT * FROM outbox_events WHERE status = 'PENDING' ORDER BY created_at ASC LIMIT 100;
     ```
  4. Dispatches event to Kafka and marks status `PUBLISHED` with zero double-write loss.

---

### Scenario D: Partner Bank Clearing Gateway Outage
* **Trigger**: Clearing bank RTGS / IMPS API latency spikes to 8,000ms with 50% packet drop.
* **Automated Defense**:
  1. Resilience4j Circuit Breaker tracks rolling 10-call window.
  2. When error rate exceeds 50% or latency exceeds 500ms, circuit trips to **`OPEN`**.
  3. Downstream calls are short-circuited immediately (0ms wait); requests return `DEGRADED_PENDING`.
  4. Once health returns, circuit transitions to **`HALF-OPEN`** for canary trial before restoring to **`CLOSED`**.

---

## 3. PayPulse Frontier Lab :: Advanced Incident Response SOPs

### Scenario E: SMT Solver Timeout & Fail-Closed Pre-Commit Rejection
* **Trigger**: High-complexity multilateral netting formula causes solver computation to exceed the statutory 25ms threshold.
* **Automated Defense**:
  1. `Z3SettlementSolver` enforces a hard `java.util.concurrent.Future` timeout of **25 milliseconds**.
  2. If the solver does not yield `UNSAT` within the budget, the transaction is **aborted fail-closed** with verdict `UNKNOWN_TIMEOUT_REJECTED`.
  3. A `SettlementGuardAuditLogEntity` record is written to disk marked with `PROOF_TIMEOUT` to prevent unproven funds movement.
* **Operator Recovery Procedure**:
  ```bash
  # Check proof audit log for timed-out transactions:
  curl http://localhost:8094/api/v1/guard/audits?page=0&size=10
  ```

---

### Scenario F: Byzantine Node Equivocation & Slashing Recovery
* **Trigger**: A consortium node publishes two conflicting block proposals for the same sequence height.
* **Automated Defense**:
  1. `ByzantineFaultDetector` compares incoming vector clocks and Ed25519 signatures.
  2. Node status immediately transitions to `SLASHED` and its trust score is zeroed (`trustScore = 0.00`).
  3. Quorum collection ignores votes from slashed nodes; surviving $2f + 1 = 3$ nodes continue consensus unblocked.
* **Operator Node Healing Procedure**:
  ```bash
  # After node is patched and audited, re-admit to consortium:
  curl -X POST "http://localhost:8095/api/v1/trust/fault/heal?targetNode=NODE_C"
  ```

---

### Scenario G: Compromised Autonomous AI Agent & Cascading KYA Revocation
* **Trigger**: Treasury detects unauthorized trading activity or credential compromise on a root or child financial agent.
* **Automated Defense**:
  1. Compliance officer issues a revocation command via the KYA kill-switch.
  2. The mandate is inserted into the in-memory **Revocation Certificate List (CRL)** with timestamp and audit reason.
  3. Any subsequent payment requests by this agent or any of its downstream delegated child agents are immediately rejected in **sub-1ms ($O(1)$ set lookup)** with `MANDATE_REVOKED`.
* **Operator Emergency Kill-Switch Command**:
  ```bash
  curl -X POST "http://localhost:8096/api/v1/kya/mandates/revoke?mandateId=MANDATE-UUID-01&revokedBy=TREASURY_OFFICER_01&reason=Compromised_Agent_Credentials"
  ```

---

### Scenario H: False-Positive Fraud Ring Quarantine & Compliance Release
* **Trigger**: High-velocity legitimate merchant payments trigger a false-positive in the streaming multigraph cycle detector.
* **Automated Defense**:
  1. Accounts are placed into `QuarantinedAccountEntity` with frozen debit capabilities.
  2. The compliance analyst investigates the detected cycle via the dossier endpoint `/api/v1/graph/rings/{ringId}`.
* **Operator Account Unfreeze Procedure**:
  ```bash
  # Inspect quarantined accounts:
  curl http://localhost:8097/api/v1/graph/quarantined

  # Unfreeze cleared account:
  curl -X POST "http://localhost:8097/api/v1/graph/accounts/ACC-MERCHANT-99/unfreeze"
  ```

---

### Scenario I: Anti-Downgrade Corridor Policy Violation (Post-Quantum Security)
* **Trigger**: A Man-in-the-Middle (MitM) attempts to strip the NIST FIPS 204 ML-DSA-65 post-quantum signature from a payment payload on an active hybrid corridor.
* **Automated Defense**:
  1. `PqcAgilityService` queries the authoritative `PqcMigrationPolicyEntity` for the corridor (e.g., `US_EU_CROSSBORDER`).
  2. If the policy mandates `HYBRID_ED25519_ML_DSA_65` and `allowDowngrade = false`, any message presenting only classical Ed25519 signatures is rejected with `SECURITY_POLICY_VIOLATION`.
  3. The attempted downgrade incident is logged with the client IP and certificate thumbprint.
* **Operator Policy Audit Command**:
  ```bash
  curl http://localhost:8099/api/v1/pqc/policies
  ```

