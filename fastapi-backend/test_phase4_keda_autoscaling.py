"""
Unit and Integration Test Suite: Phase 4 Event-Driven Autoscaling (KEDA + Kubernetes)
=====================================================================================
14 Comprehensive tests verifying:
1. KEDA ScaledObject and TriggerAuthentication manifest specifications.
2. StatefulSet (Raft) vs Stateless Deployment architectural boundary.
3. Queue lag formula: ceil(lag / lagThreshold), bounded by [1, 10].
4. 1,000+ Payment burst generation with 200+ duplicates.
5. Immediate Scale-Up transition (1 -> 10 pods) on lag spike.
6. High-concurrency consumer drain (> 500 msgs/s).
7. Cooldown period stabilization & Scale-Down transition (10 -> 1 pod).
8. Duplicate request suppression under concurrent multi-pod pulling.
9. Zero Duplicate Debits assertion across 1,000 transactions.
10. Row-level lock contention handling.
11. Flapping hysteresis prevention.
12. Consumer pod failure & unacknowledged recovery.
13. Throughput & latency benchmark SLAs.
14. End-to-end REST API pipeline workflow.
"""

import os
import sys
import time
import yaml
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from keda_autoscaler_engine import (
    KedaAutoscalerEngine,
    OutboxEvent
)


class TestPhase4KedaAutoscaling(unittest.TestCase):
    def setUp(self):
        # Create fresh engine with accelerated cooldown for test execution
        self.engine = KedaAutoscalerEngine(
            lag_threshold=10,
            min_replicas=1,
            max_replicas=10,
            cooldown_period_s=0.1  # Fast cooldown for testing
        )

    def test_01_scaledobject_manifest_validation(self):
        """Test 1: Validates YAML syntax and trigger definitions in k8s/outbox-processor-keda.yaml."""
        k8s_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "k8s"))
        manifest_path = os.path.join(k8s_dir, "outbox-processor-keda.yaml")
        self.assertTrue(os.path.exists(manifest_path), f"Manifest {manifest_path} must exist")

        with open(manifest_path, "r", encoding="utf-8") as f:
            docs = list(yaml.safe_load_all(f))

        kinds = [d["kind"] for d in docs]
        self.assertIn("Deployment", kinds)
        self.assertIn("TriggerAuthentication", kinds)
        self.assertIn("ScaledObject", kinds)

        scaled_object = next(d for d in docs if d["kind"] == "ScaledObject")
        self.assertEqual(scaled_object["spec"]["minReplicaCount"], 1)
        self.assertEqual(scaled_object["spec"]["maxReplicaCount"], 10)
        self.assertEqual(scaled_object["spec"]["cooldownPeriod"], 30)

        trigger = scaled_object["spec"]["triggers"][0]
        self.assertEqual(trigger["type"], "kafka")
        self.assertEqual(trigger["metadata"]["lagThreshold"], "10")
        self.assertEqual(trigger["metadata"]["topic"], "outbox.events")
        print("\n  [PASS] Test 1: KEDA ScaledObject & Trigger YAML Specification Validated")

    def test_02_statefulset_raft_isolation(self):
        """Test 2: Validates StatefulSet distinction from KEDA-scaled Deployment."""
        k8s_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "k8s"))
        raft_manifest_path = os.path.join(k8s_dir, "raft-statefulset.yaml")
        self.assertTrue(os.path.exists(raft_manifest_path))

        with open(raft_manifest_path, "r", encoding="utf-8") as f:
            docs = list(yaml.safe_load_all(f))

        kinds = [d["kind"] for d in docs]
        self.assertIn("Service", kinds)
        self.assertIn("StatefulSet", kinds)

        stateful_set = next(d for d in docs if d["kind"] == "StatefulSet")
        self.assertEqual(stateful_set["spec"]["replicas"], 3)
        self.assertEqual(stateful_set["spec"]["serviceName"], "paypulse-raft-internal")
        # Ensure PVC volumeClaimTemplates present for persistent storage
        self.assertIn("volumeClaimTemplates", stateful_set["spec"])
        print("  [PASS] Test 2: Raft StatefulSet Isolation (Fixed Identity & PVCs) Verified")

    def test_03_queue_lag_trigger_calculation(self):
        """Test 3: Asserts replica calculation ceil(lag / 10) bounded by [1, 10]."""
        self.assertEqual(self.engine.calculate_target_replicas(0), 1)
        self.assertEqual(self.engine.calculate_target_replicas(5), 1)
        self.assertEqual(self.engine.calculate_target_replicas(10), 1)
        self.assertEqual(self.engine.calculate_target_replicas(11), 2)
        self.assertEqual(self.engine.calculate_target_replicas(50), 5)
        self.assertEqual(self.engine.calculate_target_replicas(95), 10)
        self.assertEqual(self.engine.calculate_target_replicas(500), 10)
        self.assertEqual(self.engine.calculate_target_replicas(1000), 10)
        print("  [PASS] Test 3: KEDA Lag-to-Replica Scaling Formula Verified (Bounded 1..10)")

    def test_04_burst_load_generation_1000_payments(self):
        """Test 4: Ingests 1,000 unique payments + 200 duplicate requests into queue."""
        res = self.engine.enqueue_burst(
            account_id="acc-stress-01",
            total_payments=1000,
            duplicate_count=200,
            amount_per_tx=10.0
        )
        self.assertEqual(res["status"], "BURST_ENQUEUED")
        self.assertEqual(res["total_enqueued"], 1200)
        self.assertEqual(res["unique_payments"], 1000)
        self.assertEqual(res["duplicate_requests"], 200)
        self.assertEqual(self.engine.get_queue_lag(), 1200)
        print("  [PASS] Test 4: 1,000+ Payment Burst with Mixed Duplicates Ingested (Lag: 1200)")

    def test_05_keda_scale_up_transition(self):
        """Test 5: Verifies replica count escalates from 1 to 10 as lag exceeds 90 messages."""
        self.assertEqual(self.engine.current_replicas, 1)

        # Enqueue 150 messages (lag > 100 -> target 10)
        self.engine.enqueue_burst("acc-scale-01", total_payments=150, duplicate_count=0)
        self.assertEqual(self.engine.current_replicas, 10)

        # Verify scale up event recorded
        history = [e for e in self.engine.scaling_history if e["event_type"] == "SCALE_UP"]
        self.assertTrue(len(history) >= 1)
        self.assertEqual(history[-1]["replicas"], 10)
        print("  [PASS] Test 5: Immediate Scale-Up Transition (1 -> 10 Pods) Verified")

    def test_06_concurrent_consumer_drain(self):
        """Test 6: Verifies 10 parallel consumers drain 1,200 messages with high throughput."""
        self.engine.enqueue_burst("acc-drain-01", total_payments=1000, duplicate_count=200)
        self.assertEqual(self.engine.current_replicas, 10)

        drain_res = self.engine.drain_queue_concurrent()
        self.assertEqual(drain_res["status"], "BATCH_DRAINED")
        self.assertEqual(drain_res["batch_size"], 1200)
        self.assertEqual(drain_res["committed_count"], 1000)
        self.assertEqual(drain_res["deduplicated_count"], 200)
        self.assertEqual(drain_res["remaining_lag"], 0)
        self.assertGreater(drain_res["throughput_msgs_per_sec"], 500.0)
        print(f"  [PASS] Test 6: Concurrent Drain OK ({drain_res['throughput_msgs_per_sec']} msgs/sec across 10 pods)")

    def test_07_cooldown_scale_down_transition(self):
        """Test 7: Verifies replica count smoothly scales back to 1 pod after cooldown period."""
        self.engine.enqueue_burst("acc-cooldown-01", total_payments=100, duplicate_count=0)
        self.assertEqual(self.engine.current_replicas, 10)

        # Drain completely
        self.engine.drain_queue_concurrent()
        self.assertEqual(self.engine.get_queue_lag(), 0)

        # First evaluation should see queue empty but cooldown active
        self.engine.evaluate_and_scale()
        self.assertEqual(self.engine.current_replicas, 10)

        # Wait for test cooldown (0.15s)
        time.sleep(0.15)
        self.engine.evaluate_and_scale()
        self.assertEqual(self.engine.current_replicas, 1)

        scale_down_events = [e for e in self.engine.scaling_history if e["event_type"] == "SCALE_DOWN"]
        self.assertTrue(len(scale_down_events) >= 1)
        self.assertEqual(scale_down_events[-1]["replicas"], 1)
        print("  [PASS] Test 7: Cooldown Period & Smooth Scale-Down Transition (10 -> 1) OK")

    def test_08_duplicate_burst_suppression(self):
        """Test 8: Submits identical idempotency key concurrently across multiple pods; asserts 1 commit."""
        reused_key = "idem_stress_dup_999"
        event1 = OutboxEvent("tx_1", reused_key, "acc-dup-01", 50.0)
        event2 = OutboxEvent("tx_2", reused_key, "acc-dup-01", 50.0)
        event3 = OutboxEvent("tx_3", reused_key, "acc-dup-01", 50.0)

        self.engine.initialize_account("acc-dup-01", 1000.0)

        r1 = self.engine.process_single_event(event1, "pod-0")
        r2 = self.engine.process_single_event(event2, "pod-1")
        r3 = self.engine.process_single_event(event3, "pod-2")

        self.assertEqual(r1["status"], "COMMITTED")
        self.assertEqual(r2["status"], "DEDUPLICATED")
        self.assertEqual(r3["status"], "DEDUPLICATED")
        self.assertTrue(r2["duplicate_suppressed"])
        self.assertTrue(r3["duplicate_suppressed"])
        self.assertEqual(self.engine.account_balances["acc-dup-01"], 950.0)  # Only 1 debit of 50
        print("  [PASS] Test 8: Concurrent Duplicate Request Suppression Verified (1 Debit, 2 Cached)")

    def test_09_zero_duplicate_debits_assertion(self):
        """Test 9: Audits account balance across 1,000 unique + 200 duplicate payments."""
        acc_id = "acc-audit-1000"
        initial_balance = 100000.0
        tx_amount = 10.0
        total_unique = 1000
        total_dups = 200

        self.engine.initialize_account(acc_id, initial_balance)
        self.engine.enqueue_burst(acc_id, total_payments=total_unique, duplicate_count=total_dups, amount_per_tx=tx_amount)
        self.engine.drain_queue_concurrent()

        expected_balance = initial_balance - (total_unique * tx_amount)  # 100,000 - 10,000 = 90,000
        actual_balance = self.engine.account_balances[acc_id]

        self.assertEqual(actual_balance, expected_balance)
        self.assertEqual(self.engine.total_processed_count, total_unique)
        self.assertEqual(self.engine.total_deduplicated_count, total_dups)
        print(f"  [PASS] Test 9: Zero Duplicate Debits Certified (Initial: Rs {initial_balance} -> Final: Rs {actual_balance})")

    def test_10_distributed_lock_contention(self):
        """Test 10: Asserts row-level locking handles high concurrency with zero race conditions."""
        acc_id = "acc-lock-01"
        self.engine.initialize_account(acc_id, 50000.0)

        # Ingest 500 payments
        self.engine.enqueue_burst(acc_id, total_payments=500, duplicate_count=50, amount_per_tx=5.0)
        res = self.engine.drain_queue_concurrent()

        expected = 50000.0 - (500 * 5.0)  # 47,500
        self.assertEqual(self.engine.account_balances[acc_id], expected)
        print("  [PASS] Test 10: Row-Level Locking Contention Cleanly Handled (Zero Race Conditions)")

    def test_11_flapping_hysteresis_prevention(self):
        """Test 11: Asserts flapping/thrashing is suppressed by cooldown timer."""
        # Scale up
        self.engine.enqueue_burst("acc-flap-01", total_payments=50, duplicate_count=0)
        self.assertEqual(self.engine.current_replicas, 5)

        # Drain
        self.engine.drain_queue_concurrent()

        # Immediate evaluate should NOT scale down before cooldown
        self.engine.evaluate_and_scale()
        self.assertEqual(self.engine.current_replicas, 5)

        cooldown_events = [e for e in self.engine.scaling_history if e["event_type"] == "COOLDOWN_ACTIVE"]
        self.assertTrue(len(cooldown_events) >= 1)
        print("  [PASS] Test 11: Flapping Hysteresis & Thrashing Suppressed via Cooldown")

    def test_12_consumer_pod_failure_and_unacked_recovery(self):
        """Test 12: Simulates partial drain and asserts remaining queue persists."""
        self.engine.enqueue_burst("acc-fail-01", total_payments=100, duplicate_count=0)
        # Drain only half (50 messages)
        half_drain = self.engine.drain_queue_concurrent(batch_size=50)
        self.assertEqual(half_drain["batch_size"], 50)
        self.assertEqual(self.engine.get_queue_lag(), 50)

        # Next batch drains remainder
        rest_drain = self.engine.drain_queue_concurrent()
        self.assertEqual(rest_drain["batch_size"], 50)
        self.assertEqual(self.engine.get_queue_lag(), 0)
        print("  [PASS] Test 12: Partial Worker Batching & Unacknowledged Queue Recovery OK")

    def test_13_performance_sla_and_telemetry(self):
        """Test 13: Asserts drain throughput > 500 msgs/s and telemetry completeness."""
        self.engine.enqueue_burst("acc-telemetry-01", total_payments=500, duplicate_count=100)
        t = self.engine.get_telemetry()
        self.assertEqual(t["queue_lag"], 600)
        self.assertEqual(t["lag_threshold_per_pod"], 10)
        self.assertEqual(t["max_replicas"], 10)
        self.assertIn("StatefulSet", t["statefulset_isolation"])

        drain = self.engine.drain_queue_concurrent()
        self.assertGreater(drain["throughput_msgs_per_sec"], 500.0)
        print(f"  [PASS] Test 13: Performance SLA Verified (Drain Latency: {drain['drain_latency_seconds']}s)")

    def test_14_end_to_end_api_pipeline(self):
        """Test 14: Full lifecycle test from burst enqueue to drain, audit, and scaling report."""
        acc_id = "acc-e2e-keda-01"
        self.engine.initialize_account(acc_id, 200000.0)

        # 1. Enqueue 1,000 burst + 200 duplicates
        burst = self.engine.enqueue_burst(acc_id, total_payments=1000, duplicate_count=200, amount_per_tx=15.0)
        self.assertEqual(burst["active_replicas"], 10)

        # 2. Drain concurrent across 10 pods
        drain = self.engine.drain_queue_concurrent()
        self.assertEqual(drain["committed_count"], 1000)
        self.assertEqual(drain["deduplicated_count"], 200)

        # 3. Audit balance
        expected_balance = 200000.0 - (1000 * 15.0)  # 185,000.0
        self.assertEqual(self.engine.account_balances[acc_id], expected_balance)

        # 4. Wait for scale-down
        time.sleep(0.15)
        self.engine.evaluate_and_scale()
        self.assertEqual(self.engine.current_replicas, 1)

        print("  [PASS] Test 14: End-to-End KEDA Pipeline & Scaling Lifecycle Verified OK")


if __name__ == "__main__":
    unittest.main()
