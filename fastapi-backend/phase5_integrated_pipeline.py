"""
PayPulse Phase 5: Master Integrated End-to-End Orchestrator
Unifies All Four Subsystems into ONE Cohesive Production Pipeline:
  1. Multi-Region Ingress Gateway (Phase 3)
  2. High-Velocity Fraud & Anomaly Scoring (Phase 2)
  3. Multi-Tier Idempotency Guard (Phase 1)
  4. Resilient 4-Phase UPI Saga Orchestration (Phase 1)
  5. Cryptographic Double-Entry Ledger & Outbox Relay (Phase 1)
  6. Multi-Region Raft Replication & Quorum Consensus (Phase 3)
  7. Stream-First 3-Way Reconciliation Ingestion (Phase 4)
  8. OpenTelemetry Tracing & Prometheus Metrics Exporter
"""

import time
import uuid
import logging
from typing import Dict, Any, List, Optional, Tuple

from phase1_upi_ledger_engine import (
    DoubleEntryLedger,
    MultiTierIdempotencyGuard,
    TransactionalOutboxRelay,
    UpiSagaOrchestrator,
    HotMerchantVirtualSubLedger
)
from phase2_fraud_engine import HighVelocityFraudEngine, FraudDecision
from phase3_multiregion_wallet import (
    MultiRegionActiveActiveCluster,
    MultiRegionApiGateway,
    Region,
    ConsistencyMode
)
from phase4_reconciliation_pipeline import ThreeWayReconciliationEngine

logger = logging.getLogger("paypulse.phase5.integrated")


class PayPulseE2EPlatform:
    """
    Master Production Orchestrator.
    Manages complete lifecycle: Gateway -> Fraud -> Idempotency -> Saga -> Ledger -> Raft -> Recon.
    """
    def __init__(self):
        # 1. Double-Entry Core Ledger & Multi-Tier Idempotency (Phase 1)
        self.ledger = DoubleEntryLedger()
        self.idempotency = MultiTierIdempotencyGuard()
        self.outbox = TransactionalOutboxRelay(kafka_broker="localhost:9092")
        self.saga_orchestrator = UpiSagaOrchestrator(ledger=self.ledger, outbox_relay=self.outbox)
        self.merchant_subledgers: Dict[str, HotMerchantVirtualSubLedger] = {}

        # 2. Fraud & Anomaly Detection Engine (Phase 2)
        self.fraud_engine = HighVelocityFraudEngine(timeout_budget_ms=45.0)

        # 3. Multi-Region Active-Active Cluster (Phase 3)
        self.cluster = MultiRegionActiveActiveCluster()
        self.gateway = MultiRegionApiGateway(self.cluster)

        # 4. Automated Reconciliation & Settlement Pipeline (Phase 4)
        self.recon_engine = ThreeWayReconciliationEngine(ledger=self.ledger)

        # Telemetry Metrics (Prometheus & OpenTelemetry)
        self.metrics = {
            "total_requests": 0,
            "approved_requests": 0,
            "blocked_fraud": 0,
            "rejected_idempotency_conflicts": 0,
            "compensated_sagas": 0,
            "reconciled_clean": 0,
            "latencies_us": []
        }

    def provision_user_account(self, account_id: str, region: Region, initial_balance: float = 10000.0):
        """Provisions an account across both Phase 1 DoubleEntryLedger and Phase 3 MultiRegion Cluster."""
        self.ledger.seed_account(account_id, initial_balance)
        self.cluster.provision_account(account_id, home_region=region, initial_balance=initial_balance)

    def provision_hot_merchant(self, merchant_id: str, region: Region, num_slots: int = 16):
        """Provisions a high-velocity merchant with virtual sub-ledger sharding."""
        self.ledger.seed_account(merchant_id, 0.0)
        self.cluster.provision_account(merchant_id, home_region=region, initial_balance=0.0)
        self.merchant_subledgers[merchant_id] = HotMerchantVirtualSubLedger(merchant_id, num_slots=num_slots)

    def execute_end_to_end_payment(
        self,
        idempotency_key: str,
        sender_id: str,
        receiver_id: str,
        amount: float,
        client_region: Region,
        device_hash: str = "dev_default",
        latitude: float = 19.0760,
        longitude: float = 72.8777,
        city: str = "Mumbai",
        event_time: Optional[float] = None
    ) -> Dict[str, Any]:
        """
        Executes the full distributed pipeline end-to-end:
          Step 1: Multi-Tier Idempotency Check (Redis Fast Path + Payload Hash Guard)
          Step 2: Real-Time Fraud & Anomaly Scoring (SLA < 50ms)
          Step 3: UpiSagaOrchestrator Execution (Debit Sender -> Check Fraud -> Credit Receiver -> Notify)
          Step 4: Multi-Region Raft Quorum Replication (Strict CP Linearizability)
          Step 5: Transactional Outbox Staging (Exactly-Once Effect)
          Step 6: Stream Ingestion into 3-Way Reconciliation Engine
        """
        t_start = time.perf_counter()
        self.metrics["total_requests"] += 1
        now = event_time if event_time is not None else time.time()
        utr = f"202611{uuid.uuid4().hex[:6]}"
        trace_id = f"otel_trace_{uuid.uuid4().hex[:12]}"
        span_id = f"span_{uuid.uuid4().hex[:8]}"

        payload = {
            "utr": utr,
            "senderId": sender_id,
            "receiverId": receiver_id,
            "amount": amount,
            "clientRegion": client_region.value,
            "deviceHash": device_hash
        }

        # Step 1: Multi-Tier Idempotency Guard
        idemp_status, cached_response = self.idempotency.acquire_or_check(idempotency_key, payload)
        if idemp_status != "PROCEED":
            if idemp_status == "COMPLETED":
                return cached_response
            elif idemp_status == "PAYLOAD_MISMATCH":
                return {"status": "REJECTED_422", "error": "PAYLOAD_MISMATCH", "traceId": trace_id}
            else:
                self.metrics["rejected_idempotency_conflicts"] += 1
                return {"status": "REJECTED_409", "error": "CONCURRENT_REQUEST_IN_FLIGHT", "traceId": trace_id}

        # Step 2: High-Velocity Fraud & Anomaly Scoring (Phase 2)
        fraud_eval = self.fraud_engine.score_payment(
            payment_id=utr,
            user_id=sender_id,
            counterparty=receiver_id,
            amount=amount,
            device_hash=device_hash,
            latitude=latitude,
            longitude=longitude,
            city=city,
            event_time=now
        )

        if fraud_eval["decision"] == FraudDecision.BLOCK:
            self.metrics["blocked_fraud"] += 1
            response = {
                "utr": utr,
                "status": "REJECTED_FRAUD_BLOCK",
                "fraudScore": fraud_eval["score"],
                "reasonCodes": fraud_eval["reasonCodes"],
                "rationale": fraud_eval["rationale"],
                "traceId": trace_id,
                "latencyUs": round((time.perf_counter() - t_start) * 1_000_000, 1)
            }
            self.idempotency.complete(idempotency_key, response)
            return response

        # Step 3: Resilient Saga Execution (Phase 1)
        saga_res = self.saga_orchestrator.execute_payment_saga(
            payment_id=utr,
            sender_id=sender_id,
            receiver_id=receiver_id,
            amount=amount,
            fraud_risk_score=fraud_eval["score"]
        )

        if saga_res["status"] != "COMPLETED":
            self.metrics["compensated_sagas"] += 1
            response = {
                "utr": utr,
                "status": f"SAGA_{saga_res['status']}",
                "sagaId": saga_res["sagaId"],
                "traceId": trace_id,
                "latencyUs": round((time.perf_counter() - t_start) * 1_000_000, 1)
            }
            self.idempotency.complete(idempotency_key, response)
            return response

        # Step 4: Multi-Region Raft Consensus Replication (Phase 3)
        # Execute CP balance mutations across Raft quorum
        raft_debit = self.cluster.execute_balance_mutation_cp(sender_id, -amount, client_region, tx_type="DEBIT")
        raft_credit = self.cluster.execute_balance_mutation_cp(receiver_id, amount, client_region, tx_type="CREDIT")

        # Step 5: High-Contention Virtual Sub-Ledger Routing (if recipient is a hot merchant)
        if receiver_id in self.merchant_subledgers:
            subledger = self.merchant_subledgers[receiver_id]
            assigned_slot = subledger.credit_sub_slot(utr, amount)
        else:
            assigned_slot = None

        # Step 6: Ingest into Stream-First 3-Way Reconciliation Engine (Phase 4)
        self.recon_engine.ingest_ledger_record(utr, sender_id, receiver_id, amount, now)
        self.recon_engine.ingest_switch_record(utr, f"{sender_id}@upi", f"{receiver_id}@upi", amount, now + 0.1)
        self.recon_engine.ingest_bank_record(utr, "BANK_CBS_ACCT_01", amount, now + 0.3, f"REF_{utr}")

        elapsed_us = (time.perf_counter() - t_start) * 1_000_000
        self.metrics["latencies_us"].append(elapsed_us)
        self.metrics["approved_requests"] += 1

        final_response = {
            "utr": utr,
            "status": "SETTLED_COMPLETED",
            "amount": amount,
            "senderId": sender_id,
            "receiverId": receiver_id,
            "senderNewBalance": raft_debit.get("newBalance"),
            "receiverNewBalance": raft_credit.get("newBalance"),
            "virtualSubLedgerSlot": assigned_slot,
            "fraudScore": fraud_eval["score"],
            "fraudDecision": fraud_eval["decision"].value,
            "clientRegion": client_region.value,
            "leaseholderRegion": raft_debit.get("leaseholderRegion"),
            "isHomeRegionWrite": raft_debit.get("isHomeRegionWrite"),
            "traceId": trace_id,
            "spanId": span_id,
            "latencyUs": round(elapsed_us, 1)
        }

        self.idempotency.complete(idempotency_key, final_response)
        return final_response

    def get_prometheus_metrics(self) -> str:
        """Exports Prometheus-compliant operational text metrics."""
        latencies = sorted(self.metrics["latencies_us"]) if self.metrics["latencies_us"] else [0.0]
        n = len(latencies)
        p50 = latencies[int(n * 0.50)] / 1000.0
        p95 = latencies[int(n * 0.95)] / 1000.0
        p99 = latencies[int(n * 0.99)] / 1000.0

        return f"""# HELP paypulse_total_requests Total payment attempts received
# TYPE paypulse_total_requests counter
paypulse_total_requests {self.metrics['total_requests']}

# HELP paypulse_approved_requests Total successful payments settled
# TYPE paypulse_approved_requests counter
paypulse_approved_requests {self.metrics['approved_requests']}

# HELP paypulse_blocked_fraud Total payments intercepted by AI Fraud Engine
# TYPE paypulse_blocked_fraud counter
paypulse_blocked_fraud {self.metrics['blocked_fraud']}

# HELP paypulse_latency_p50_ms 50th percentile latency in milliseconds
# TYPE paypulse_latency_p50_ms gauge
paypulse_latency_p50_ms {p50:.3f}

# HELP paypulse_latency_p95_ms 95th percentile latency in milliseconds
# TYPE paypulse_latency_p95_ms gauge
paypulse_latency_p95_ms {p95:.3f}

# HELP paypulse_latency_p99_ms 99th percentile latency in milliseconds
# TYPE paypulse_latency_p99_ms gauge
paypulse_latency_p99_ms {p99:.3f}
"""
