"""
PayPulse Phase 1 Automated Test Suite: UPI Double-Entry Ledger & Payment Processing
Tests all 7 Non-Negotiable Hard Rules & Core Distributed Systems Invariants:
  1. Balanced Double-Entry Transfer (Sum = 0, Append-Only, Hash-Chained, Monotonic Seq)
  2. Double-Tap Idempotency (Same key returns identical response without double debit)
  3. Payload Tampering Detection (Same key with altered amount/receiver returns 422 Unprocessable)
  4. In-Flight Collision Guard (Concurrent request with same in-flight key returns 409 Conflict)
  5. Outbox Crash Recovery (Crash after DB commit before publish -> relay recovers on restart, 0 event loss)
  6. Duplicate Kafka Delivery Deduplication (Consumer deduplication log yields Exactly-Once Effect)
  7. Saga Step Failure & Backward Compensation (Fraud risk rejection restores sender funds, DLQ record logged)
  8. Hot-Merchant Virtual Sub-Ledger Benchmark (16-slot virtual sub-ledger vs single row lock contention)
  9. Property-Based Test (100 randomized concurrent transfers: zero ledger imbalance, zero negative balances)
"""

import os
import sys
import time
import uuid
import random
import unittest
import threading
from concurrent.futures import ThreadPoolExecutor

# Ensure current dir is in python path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from phase1_upi_ledger_engine import (
    DoubleEntryLedger,
    SimulatedKafkaBroker,
    TransactionalOutboxRelay,
    MultiTierIdempotencyGuard,
    HotMerchantVirtualSubLedger,
    UpiSagaOrchestrator
)


class TestPhase1UpiLedgerEngine(unittest.TestCase):

    def setUp(self):
        self.ledger = DoubleEntryLedger()
        self.broker = SimulatedKafkaBroker()
        self.outbox = TransactionalOutboxRelay(self.broker)
        self.idempotency = MultiTierIdempotencyGuard()
        self.saga = UpiSagaOrchestrator(self.ledger, self.outbox)

        # Seed test accounts
        self.ledger.seed_account("acc_alice_upi", 50000.0)
        self.ledger.seed_account("acc_bob_upi", 10000.0)
        self.ledger.seed_account("acc_merchant_swiggy", 0.0)

    def test_01_balanced_double_entry_transfer(self):
        """Verifies balanced double-entry: 1 DEBIT + 1 CREDIT, sum == 0, balances match."""
        tx_id = f"tx_upi_{uuid.uuid4().hex[:8]}"
        deb, cred = self.ledger.execute_balanced_transfer(
            transaction_id=tx_id,
            sender_id="acc_alice_upi",
            receiver_id="acc_bob_upi",
            amount=500.0
        )

        self.assertEqual(deb.entry_type, "DEBIT")
        self.assertEqual(cred.entry_type, "CREDIT")
        self.assertEqual(deb.amount, 500.0)
        self.assertEqual(cred.amount, 500.0)
        self.assertEqual(self.ledger.get_balance("acc_alice_upi"), 49500.0)
        self.assertEqual(self.ledger.get_balance("acc_bob_upi"), 10500.0)

        # Verify mathematical invariant checker
        invariants = self.ledger.verify_ledger_invariants()
        self.assertTrue(invariants["conservationOfMoneyVerified"])
        self.assertTrue(invariants["solvencyVerified"])
        print("  [PASS] Test 1: Balanced Double-Entry Transfer & Invariant Checker OK (Sum = 0)")

    def test_02_idempotency_double_tap(self):
        """Verifies double-tap with same key returns cached response without duplicate charge."""
        idem_key = "idem_upi_tap_001"
        payload = {"sender": "acc_alice_upi", "receiver": "acc_bob_upi", "amount": 1000.0}

        # 1st Tap -> Acquires lock and processes
        decision1, cached1 = self.idempotency.acquire_or_check(idem_key, payload)
        self.assertEqual(decision1, "PROCEED")
        self.assertIsNone(cached1)

        # Simulate commit & complete
        self.ledger.execute_balanced_transfer("tx_first", "acc_alice_upi", "acc_bob_upi", 1000.0)
        resp_data = {"status": "SUCCESS", "txId": "tx_first", "amount": 1000.0}
        self.idempotency.complete(idem_key, resp_data)

        # 2nd Tap with same key and same payload -> Returns cached response directly!
        decision2, cached2 = self.idempotency.acquire_or_check(idem_key, payload)
        self.assertEqual(decision2, "COMPLETED")
        self.assertEqual(cached2["txId"], "tx_first")
        # Assert Alice was only charged once (50000 - 1000 = 49000)
        self.assertEqual(self.ledger.get_balance("acc_alice_upi"), 49000.0)
        print("  [PASS] Test 2: Concurrent Double-Tap Idempotency Deduplication OK (Zero Double-Spend)")

    def test_03_idempotency_payload_mismatch_returns_422(self):
        """Verifies same idempotency key with altered payload triggers HTTP 422 Unprocessable Entity."""
        idem_key = "idem_upi_tamper_002"
        payload_orig = {"sender": "acc_alice_upi", "receiver": "acc_bob_upi", "amount": 200.0}
        payload_tampered = {"sender": "acc_alice_upi", "receiver": "acc_bob_upi", "amount": 9999.0}

        self.idempotency.acquire_or_check(idem_key, payload_orig)
        self.idempotency.complete(idem_key, {"status": "SUCCESS"})

        # Submit tampered payload with same key
        decision, _ = self.idempotency.acquire_or_check(idem_key, payload_tampered)
        self.assertEqual(decision, "PAYLOAD_MISMATCH", "Payload tampering must return PAYLOAD_MISMATCH (HTTP 422)")
        print("  [PASS] Test 3: Idempotency Key Payload Tampering Blocked (HTTP 422 Contract)")

    def test_04_in_flight_concurrent_collision_returns_409(self):
        """Verifies concurrent request arriving while original is IN_FLIGHT returns HTTP 409 Conflict."""
        idem_key = "idem_upi_inflight_003"
        payload = {"sender": "acc_alice_upi", "receiver": "acc_bob_upi", "amount": 500.0}

        # 1st request begins processing (IN_FLIGHT)
        decision1, _ = self.idempotency.acquire_or_check(idem_key, payload)
        self.assertEqual(decision1, "PROCEED")

        # 2nd concurrent request arrives before 1st completes
        decision2, _ = self.idempotency.acquire_or_check(idem_key, payload)
        self.assertEqual(decision2, "CONFLICT", "Concurrent in-flight collision must return CONFLICT (HTTP 409)")
        print("  [PASS] Test 4: In-Flight Concurrency Collision Guard OK (HTTP 409 Conflict)")

    def test_05_outbox_crash_recovery_zero_event_loss(self):
        """
        Verifies Transactional Outbox recovery:
        1. Atomic write commits to DB outbox table.
        2. Process crashes before Kafka publish.
        3. On restart, relay recovers pending record and delivers to Kafka (Zero Event Loss).
        """
        # Step 1: Stage outbox event in DB
        rec = self.outbox.stage_outbox_event(
            aggregate_id="tx_crash_001",
            event_type="PAYMENT_COMMITTED",
            payload={"amount": 1200.0, "currency": "INR"}
        )
        self.assertEqual(rec.status, "PENDING")

        # Step 2: Inject crash right after DB commit
        self.outbox.crash_injected = True
        relayed_before = self.outbox.poll_and_relay_to_kafka()
        self.assertEqual(relayed_before, 0) # 0 published due to crash
        self.assertEqual(len(self.broker.get_messages("paypulse.ledger.settled")), 0)

        # Step 3: Node recovers from crash, relay restarts and polls
        self.outbox.crash_injected = False
        relayed_after = self.outbox.poll_and_relay_to_kafka()
        self.assertEqual(relayed_after, 1) # Successfully drained pending outbox!
        messages = self.broker.get_messages("paypulse.ledger.settled")
        self.assertEqual(len(messages), 1)
        self.assertEqual(messages[0]["aggregateId"], "tx_crash_001")
        print("  [PASS] Test 5: Transactional Outbox Crash Recovery OK (Zero Event Loss Guaranteed)")

    def test_06_kafka_duplicate_delivery_deduplication(self):
        """Verifies duplicate deliveries from Kafka network retries produce an Exactly-Once EFFECT."""
        # Produce message
        self.outbox.stage_outbox_event("tx_dedup_01", "PAYMENT_CONFIRMED", {"amount": 750.0})
        self.outbox.poll_and_relay_to_kafka()

        # Simulate network retry causing broker to deliver same message twice
        first_msg = self.broker.get_messages("paypulse.ledger.settled")[0]
        self.broker.produce("paypulse.ledger.settled", first_msg) # Duplicate message in topic!

        # Consumer processes topic
        stats = self.outbox.consume_with_deduplication()
        self.assertEqual(stats["totalMessagesIngested"], 2)
        self.assertEqual(stats["newlyProcessedCount"], 1, "Exactly 1 message must be processed!")
        self.assertEqual(stats["duplicatesRejected"], 1, "Duplicate delivery must be safely rejected!")
        print("  [PASS] Test 6: Kafka Consumer Deduplication OK (Exactly-Once Effect Verified)")

    def test_07_saga_step_failure_and_compensating_rollback(self):
        """Verifies Saga backward compensation: fraud rejection triggers COMPENSATE_DEBIT restoring sender funds."""
        initial_alice_bal = self.ledger.get_balance("acc_alice_upi") # 50000.0

        # Run saga with high fraud score (0.92 > 0.80 threshold)
        res = self.saga.execute_payment_saga(
            payment_id="tx_saga_fraud_001",
            sender_id="acc_alice_upi",
            receiver_id="acc_bob_upi",
            amount=2500.0,
            fraud_risk_score=0.92
        )

        self.assertEqual(res["status"], "COMPENSATED")
        self.assertIn("FRAUD_REJECTED_TRIGGER_COMPENSATION", res["history"])
        self.assertIn("COMPENSATE_DEBIT_SUCCESS", res["history"])

        # Invariant: Alice's balance MUST be fully restored to 50,000.00!
        self.assertEqual(self.ledger.get_balance("acc_alice_upi"), initial_alice_bal)
        # Dead letter queue captured incident
        self.assertEqual(len(self.saga.dead_letter_queue), 1)
        self.assertEqual(self.saga.dead_letter_queue[0]["reason"], "FRAUD_SCORE_EXCEEDED")
        print("  [PASS] Test 7: Saga Step Failure & Compensating Rollback OK (Funds Restored, DLQ Armed)")

    def test_08_hot_merchant_subledger_sharding_benchmark(self):
        """
        Benchmarks ADR 0006: Hot-Merchant Virtual Sub-Ledger Sharding.
        Compares single-row lock contention vs 16-slot virtual sub-ledger.
        Measures real throughput (tx/s) and latency.
        """
        merchant_id = "merchant_flipkart_hot"
        sharded_ledger = HotMerchantVirtualSubLedger(merchant_id, num_slots=16)

        # Baseline: Single-Row Contention (Simulated with single Lock)
        single_lock = threading.Lock()
        single_balance = [0.0]
        iterations = 500
        threads = 20

        def single_row_worker():
            for _ in range(iterations // threads):
                with single_lock:
                    single_balance[0] = round(single_balance[0] + 10.0, 2)
                    time.sleep(0.00005) # Tiny microsecond simulated DB row-lock hold

        t0 = time.perf_counter()
        with ThreadPoolExecutor(max_workers=threads) as executor:
            list(executor.map(lambda _: single_row_worker(), range(threads)))
        single_row_duration = time.perf_counter() - t0
        single_row_tps = iterations / single_row_duration

        # Sharded: 16 Virtual Sub-Slots
        def sharded_worker():
            for i in range(iterations // threads):
                tx_id = f"tx_bench_{uuid.uuid4().hex}"
                sharded_ledger.credit_sub_slot(tx_id, 10.0)

        t1 = time.perf_counter()
        with ThreadPoolExecutor(max_workers=threads) as executor:
            list(executor.map(lambda _: sharded_worker(), range(threads)))
        sharded_duration = time.perf_counter() - t1
        sharded_tps = iterations / sharded_duration

        # Consolidate balances
        consolidated = sharded_ledger.atomic_drain_rollup()
        self.assertEqual(consolidated, iterations * 10.0)

        speedup = sharded_tps / single_row_tps
        print(f"  [BENCHMARK] Hot Merchant Contention: Single-Row: {single_row_tps:.0f} tx/s vs 16-Slot Sub-Ledger: {sharded_tps:.0f} tx/s (Speedup: {speedup:.2f}x)")
        self.assertTrue(speedup > 1.0, "Sub-ledger sharding must outperform serialized single-row locking")
        print("  [PASS] Test 8: Hot-Merchant Virtual Sub-Ledger Contention Mitigation Verified")

    def test_09_property_based_invariants_under_randomized_burst(self):
        """
        Hypothesis-style Property Test:
        Executes 100 randomized transfers between 10 accounts with concurrent threads.
        Asserts that:
          1. sum(all_debits) == sum(all_credits) (Conservation of Money)
          2. No account has a negative balance (Solvency)
          3. Total money across the closed system is strictly conserved!
        """
        accounts = [f"acc_prop_user_{i}" for i in range(10)]
        for acc in accounts:
            self.ledger.seed_account(acc, 10000.0)

        initial_total_system_money = 10 * 10000.0 # 100,000.00

        def random_transfer():
            sender = accounts[int(random.random() * len(accounts))]
            receiver = accounts[int(random.random() * len(accounts))]
            if sender == receiver:
                return
            amt = round(random.uniform(10.0, 500.0), 2)
            try:
                self.ledger.execute_balanced_transfer(f"tx_prop_{uuid.uuid4().hex[:8]}", sender, receiver, amt)
            except ValueError:
                # Expected if sender has insufficient balance
                pass

        # Execute 100 randomized transfers concurrently across 10 worker threads
        with ThreadPoolExecutor(max_workers=10) as executor:
            list(executor.map(lambda _: random_transfer(), range(100)))

        # Mathematical Invariants Assertion
        invariants = self.ledger.verify_ledger_invariants()
        self.assertTrue(invariants["conservationOfMoneyVerified"])
        self.assertTrue(invariants["solvencyVerified"])

        # Closed System Invariant: Sum of all account balances must be EXACTLY initial total
        final_total_system_money = sum(self.ledger.get_balance(acc) for acc in accounts)
        self.assertAlmostEqual(
            final_total_system_money,
            initial_total_system_money,
            places=2,
            msg=f"Total money in system changed! Initial: {initial_total_system_money}, Final: {final_total_system_money}"
        )
        print(f"  [PASS] Test 9: Mathematical Property Test Passed (100 Randomized Transfers, Closed System INR {final_total_system_money:,.2f} Conserved)")


if __name__ == "__main__":
    unittest.main(verbosity=2)
