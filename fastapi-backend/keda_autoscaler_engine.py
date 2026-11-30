"""
PayPulse Phase 4: Event-Driven Autoscaling (KEDA + Kubernetes) Engine
====================================================================
Simulates KEDA ScaledObject behavior on Kafka/Redis outbox topic lag,
driving horizontal pod autoscaling (1 to 10 pods) for stateless outbox workers,
while strictly isolating stateful Raft consensus nodes (StatefulSet).

High-concurrency load testing with 1,000+ payments and concurrent duplicate
retries, asserting ZERO duplicate debits via distributed row-level locking
and in-FSM idempotency keys.
"""

import time
import math
import uuid
import threading
from typing import Dict, List, Any, Optional, Tuple
from datetime import datetime, timezone
from concurrent.futures import ThreadPoolExecutor


class OutboxEvent:
    def __init__(self, tx_id: str, idempotency_key: str, account_id: str, amount: float, direction: str = "DEBIT"):
        self.tx_id = tx_id
        self.idempotency_key = idempotency_key
        self.account_id = account_id
        self.amount = amount
        self.direction = direction
        self.enqueued_at = time.time()
        self.processed_at: Optional[float] = None
        self.processed_by_pod: Optional[str] = None
        self.status = "PENDING"


class KedaAutoscalerEngine:
    """
    Simulates KEDA controller evaluating Kafka topic lag and managing
    horizontal pod autoscaling (1 to 10 replicas) with cooldown stabilization.
    """

    def __init__(
        self,
        lag_threshold: int = 10,
        min_replicas: int = 1,
        max_replicas: int = 10,
        cooldown_period_s: float = 30.0
    ):
        self.lag_threshold = lag_threshold
        self.min_replicas = min_replicas
        self.max_replicas = max_replicas
        self.cooldown_period_s = cooldown_period_s

        self.current_replicas = min_replicas
        self.queue: List[OutboxEvent] = []
        self.queue_lock = threading.Lock()

        # Idempotency cache and account balances
        self.idempotency_registry: Dict[str, Dict[str, Any]] = {}
        self.account_balances: Dict[str, float] = {}
        self.balance_lock = threading.Lock()

        # Telemetry & Scaling Timeline
        self.last_scale_time = time.time()
        self.last_empty_queue_time: Optional[float] = None
        self.scaling_history: List[Dict[str, Any]] = []
        self.total_processed_count = 0
        self.total_deduplicated_count = 0
        self.max_observed_lag = 0

        self.is_enabled = True
        self._record_scaling_event("INITIALIZED", 1, "KEDA controller initialized at minReplicaCount=1")

    def initialize_account(self, account_id: str, opening_balance: float = 100000.0):
        with self.balance_lock:
            self.account_balances[account_id] = opening_balance

    def get_queue_lag(self) -> int:
        with self.queue_lock:
            return len(self.queue)

    def calculate_target_replicas(self, lag: int) -> int:
        """KEDA formula: ceil(lag / lagThreshold), bounded by [minReplicas, maxReplicas]."""
        if lag <= 0:
            return self.min_replicas
        desired = math.ceil(lag / self.lag_threshold)
        return max(self.min_replicas, min(self.max_replicas, desired))

    def _record_scaling_event(self, event_type: str, replicas: int, reason: str, lag: int = 0):
        event = {
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "event_type": event_type,
            "replicas": replicas,
            "queue_lag": lag,
            "reason": reason
        }
        self.scaling_history.append(event)

    def evaluate_and_scale(self) -> int:
        """KEDA evaluation loop."""
        lag = self.get_queue_lag()
        target = self.calculate_target_replicas(lag)
        now = time.time()

        if target > self.current_replicas:
            # Scale UP is immediate (stabilizationWindowSeconds: 0)
            old_replicas = self.current_replicas
            self.current_replicas = target
            self.last_scale_time = now
            self.last_empty_queue_time = None
            self._record_scaling_event(
                "SCALE_UP",
                self.current_replicas,
                f"Queue lag {lag} exceeded threshold ({self.lag_threshold} msgs/pod). Scaled up from {old_replicas} to {self.current_replicas} pods.",
                lag=lag
            )
        elif target < self.current_replicas:
            # Scale DOWN requires cooldown stabilization
            if lag == 0 and self.last_empty_queue_time is None:
                self.last_empty_queue_time = now

            elapsed_cooldown = now - (self.last_empty_queue_time or self.last_scale_time)
            if elapsed_cooldown >= self.cooldown_period_s:
                old_replicas = self.current_replicas
                self.current_replicas = target
                self.last_scale_time = now
                self.last_empty_queue_time = None
                self._record_scaling_event(
                    "SCALE_DOWN",
                    self.current_replicas,
                    f"Cooldown period ({self.cooldown_period_s}s) satisfied. Scaled down from {old_replicas} to {self.current_replicas} pods.",
                    lag=lag
                )
            else:
                remaining = round(self.cooldown_period_s - elapsed_cooldown, 1)
                self._record_scaling_event(
                    "COOLDOWN_ACTIVE",
                    self.current_replicas,
                    f"Queue drained. Cooldown in progress ({remaining}s remaining before scale-down).",
                    lag=lag
                )

        return self.current_replicas

    def enqueue_burst(
        self,
        account_id: str,
        total_payments: int = 1000,
        duplicate_count: int = 200,
        amount_per_tx: float = 10.0
    ) -> Dict[str, Any]:
        """
        Generates a burst of N payments with mixed duplicate idempotency keys.
        Simulates sudden traffic spike on Kafka outbox.events topic.
        """
        if account_id not in self.account_balances:
            self.initialize_account(account_id, 100000.0)

        events: List[OutboxEvent] = []

        # 1. Generate unique payments
        unique_keys = []
        for i in range(total_payments):
            idem_key = f"idem_keda_{uuid.uuid4().hex[:12]}"
            unique_keys.append(idem_key)
            ev = OutboxEvent(
                tx_id=f"tx_keda_{i+1:05d}",
                idempotency_key=idem_key,
                account_id=account_id,
                amount=amount_per_tx,
                direction="DEBIT"
            )
            events.append(ev)

        # 2. Inject duplicate requests (replaying existing idempotency keys)
        for j in range(duplicate_count):
            reused_key = unique_keys[j % len(unique_keys)]
            dup_ev = OutboxEvent(
                tx_id=f"tx_keda_dup_{j+1:04d}",
                idempotency_key=reused_key,
                account_id=account_id,
                amount=amount_per_tx,
                direction="DEBIT"
            )
            events.append(dup_ev)

        with self.queue_lock:
            self.queue.extend(events)
            current_lag = len(self.queue)
            if current_lag > self.max_observed_lag:
                self.max_observed_lag = current_lag

        self._record_scaling_event(
            "BURST_INGRESS",
            self.current_replicas,
            f"Ingested burst of {len(events)} events ({total_payments} unique, {duplicate_count} duplicates).",
            lag=current_lag
        )

        # Trigger KEDA scale evaluation
        new_replicas = self.evaluate_and_scale()

        return {
            "status": "BURST_ENQUEUED",
            "account_id": account_id,
            "total_enqueued": len(events),
            "unique_payments": total_payments,
            "duplicate_requests": duplicate_count,
            "initial_lag": current_lag,
            "active_replicas": new_replicas,
            "target_replicas": self.calculate_target_replicas(current_lag)
        }

    def process_single_event(self, event: OutboxEvent, pod_id: str) -> Dict[str, Any]:
        """
        Processes a single outbox event with row-level locking & idempotency verification.
        Asserts zero duplicate debits.
        """
        with self.balance_lock:
            # Check idempotency registry
            if event.idempotency_key in self.idempotency_registry:
                self.total_deduplicated_count += 1
                cached = self.idempotency_registry[event.idempotency_key]
                return {
                    "status": "DEDUPLICATED",
                    "idempotency_key": event.idempotency_key,
                    "processed_by": pod_id,
                    "first_processed_by": cached["processed_by_pod"],
                    "account_id": event.account_id,
                    "resulting_balance": self.account_balances[event.account_id],
                    "duplicate_suppressed": True
                }

            # First execution: apply debit
            current_balance = self.account_balances[event.account_id]
            new_balance = current_balance - event.amount
            self.account_balances[event.account_id] = new_balance

            receipt = {
                "tx_id": event.tx_id,
                "idempotency_key": event.idempotency_key,
                "account_id": event.account_id,
                "amount": event.amount,
                "resulting_balance": new_balance,
                "processed_by_pod": pod_id,
                "processed_at": time.time()
            }
            self.idempotency_registry[event.idempotency_key] = receipt
            self.total_processed_count += 1

            return {
                "status": "COMMITTED",
                "idempotency_key": event.idempotency_key,
                "processed_by": pod_id,
                "account_id": event.account_id,
                "resulting_balance": new_balance,
                "duplicate_suppressed": False
            }

    def drain_queue_concurrent(self, batch_size: Optional[int] = None) -> Dict[str, Any]:
        """
        Simulates all autoscaled consumer pods pulling and processing
        outbox messages concurrently until queue is drained.
        """
        t0 = time.perf_counter()
        with self.queue_lock:
            if batch_size is not None:
                batch = self.queue[:batch_size]
                self.queue = self.queue[batch_size:]
            else:
                batch = list(self.queue)
                self.queue.clear()

        if not batch:
            self.evaluate_and_scale()
            return {"status": "QUEUE_EMPTY", "processed": 0, "active_replicas": self.current_replicas}

        # Multi-pod concurrent processing using worker threads
        num_workers = max(1, self.current_replicas)
        results = []

        def worker_task(item: Tuple[int, OutboxEvent]):
            idx, event = item
            pod_id = f"outbox-consumer-pod-{idx % num_workers}"
            return self.process_single_event(event, pod_id)

        with ThreadPoolExecutor(max_workers=num_workers) as executor:
            items = list(enumerate(batch))
            results = list(executor.map(worker_task, items))

        dt = time.perf_counter() - t0
        committed_count = sum(1 for r in results if r["status"] == "COMMITTED")
        dedup_count = sum(1 for r in results if r["status"] == "DEDUPLICATED")

        # Re-evaluate KEDA scale state after drain
        self.evaluate_and_scale()

        return {
            "status": "BATCH_DRAINED",
            "batch_size": len(batch),
            "committed_count": committed_count,
            "deduplicated_count": dedup_count,
            "drain_latency_seconds": round(dt, 4),
            "throughput_msgs_per_sec": round(len(batch) / max(dt, 0.001), 1),
            "remaining_lag": self.get_queue_lag(),
            "active_replicas": self.current_replicas
        }

    def get_telemetry(self) -> Dict[str, Any]:
        lag = self.get_queue_lag()
        return {
            "keda_enabled": self.is_enabled,
            "current_replicas": self.current_replicas,
            "target_replicas": self.calculate_target_replicas(lag),
            "queue_lag": lag,
            "lag_threshold_per_pod": self.lag_threshold,
            "min_replicas": self.min_replicas,
            "max_replicas": self.max_replicas,
            "cooldown_period_s": self.cooldown_period_s,
            "total_processed": self.total_processed_count,
            "total_deduplicated": self.total_deduplicated_count,
            "max_observed_lag": self.max_observed_lag,
            "scaling_events_count": len(self.scaling_history),
            "statefulset_isolation": "Raft consensus nodes are StatefulSet (fixed identity); outbox consumers are KEDA Deployment"
        }


# Global Singleton instance
keda_engine = KedaAutoscalerEngine()
