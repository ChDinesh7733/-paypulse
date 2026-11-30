"""
Automated High-Throughput Load Testing & Performance Benchmark for PayPulse Phase 5
Simulates Festive Spike (5,000 - 10,000 Continuous Transactions across 20 Concurrent Threads).
Measures:
  1. Peak Throughput (TPS / RPS)
  2. Latency Percentiles (p50, p95, p99, Max)
  3. Error Rate (Target: 0.00%)
  4. Mathematical Closed-System Balance Invariant (Zero Capital Leakage)
"""

import time
import random
import unittest
from concurrent.futures import ThreadPoolExecutor

from phase5_integrated_pipeline import PayPulseE2EPlatform
from phase3_multiregion_wallet import Region


class TestPhase5LoadBenchmark(unittest.TestCase):

    def setUp(self):
        self.platform = PayPulseE2EPlatform()

    def test_01_concurrent_festive_spike_load_benchmark(self):
        """Simulates festive traffic burst across 5,000 transactions with 20 concurrent threads."""
        print("\n================================================================================")
        print("  PAYPULSE PHASE 5 :: HIGH-THROUGHPUT CONCURRENT FESTIVE LOAD BENCHMARK        ")
        print("================================================================================")

        num_users = 5000
        num_merchants = 5
        total_transactions = 5000
        concurrency = 20
        initial_user_balance = 500.0

        # Provision Users across 3 Regions
        regions = [Region.MUMBAI, Region.HYDERABAD, Region.BENGALURU]
        user_ids = [f"usr_festive_{i}" for i in range(num_users)]
        for i, uid in enumerate(user_ids):
            self.platform.provision_user_account(uid, region=regions[i % len(regions)], initial_balance=initial_user_balance)

        # Provision High-Velocity Hot Merchants with 16-slot Sub-Ledgers
        merchant_ids = [f"merch_festive_{j}" for j in range(num_merchants)]
        for j, mid in enumerate(merchant_ids):
            self.platform.provision_hot_merchant(mid, region=regions[j % len(regions)], num_slots=16)

        total_system_initial_capital = num_users * initial_user_balance # INR 2,500,000.00

        print(f"  [PROVISION] Users Provisioned:     {num_users:,} (Total Capital: INR {total_system_initial_capital:,.2f})")
        print(f"  [PROVISION] Hot Merchants Active:   {num_merchants} (Virtual Sub-Ledgers: 16 slots each)")
        print(f"  [WORKLOAD] Target Transaction Run: {total_transactions} payments across {concurrency} concurrent workers")
        print("  [EXECUTION] Ramping load generator...")

        t_start = time.perf_counter()
        errors = []

        def worker_task(tx_idx: int):
            sender = user_ids[tx_idx]
            receiver = random.choice(merchant_ids)
            amount = round(random.uniform(10.0, 150.0), 2)
            reg = regions[tx_idx % len(regions)]
            idemp_key = f"idemp_load_{tx_idx}_{sender}"
            dev_hash = f"dev_fingerprint_{sender}"

            try:
                res = self.platform.execute_end_to_end_payment(
                    idempotency_key=idemp_key,
                    sender_id=sender,
                    receiver_id=receiver,
                    amount=amount,
                    client_region=reg,
                    device_hash=dev_hash
                )
                if res.get("status") != "SETTLED_COMPLETED":
                    errors.append(res)
            except Exception as e:
                errors.append({"error": str(e)})

        with ThreadPoolExecutor(max_workers=concurrency) as executor:
            list(executor.map(worker_task, range(total_transactions)))

        elapsed_sec = time.perf_counter() - t_start
        throughput_rps = total_transactions / elapsed_sec if elapsed_sec > 0 else 0.0

        # Latency calculations
        latencies_ms = [u / 1000.0 for u in self.platform.metrics["latencies_us"]]
        latencies_ms.sort()
        n = len(latencies_ms)
        p50 = latencies_ms[int(n * 0.50)] if n > 0 else 0.0
        p95 = latencies_ms[int(n * 0.95)] if n > 0 else 0.0
        p99 = latencies_ms[int(n * 0.99)] if n > 0 else 0.0
        max_lat = latencies_ms[-1] if n > 0 else 0.0

        error_rate = (len(errors) / total_transactions) * 100.0

        print("\n--------------------------------------------------------------------------------")
        print("  EMPIRICAL LOAD TEST RESULTS (MEASURED ON LOCAL HARDWARE)                     ")
        print("--------------------------------------------------------------------------------")
        print(f"  Total Payments Evaluated:      {total_transactions:,}")
        print(f"  Execution Wall-Clock Time:     {elapsed_sec:.3f} seconds")
        print(f"  Measured Sustained Throughput: {throughput_rps:,.1f} payments / second (TPS)")
        print(f"  Error Rate:                    {error_rate:.2f}% (Target: 0.00%)")
        print(f"  Median Latency (p50):          {p50:.3f} ms")
        print(f"  95th Percentile (p95):         {p95:.3f} ms")
        print(f"  99th Percentile (p99):         {p99:.3f} ms")
        print(f"  Maximum Latency:               {max_lat:.3f} ms")
        print("--------------------------------------------------------------------------------")

        # Invariant Verification across both User and Merchant balances
        # Drain and roll up merchant virtual sub-slots into master balance
        total_merchant_capital = 0.0
        for mid in merchant_ids:
            sub = self.platform.merchant_subledgers[mid]
            total_merchant_capital += sub.atomic_drain_rollup()

        total_user_capital = sum(self.platform.cluster._wallets[uid].balance for uid in user_ids)
        total_system_final_capital = round(total_user_capital + total_merchant_capital, 2)

        print(f"  [INVARIANT AUDIT] Initial System Balance: INR {total_system_initial_capital:,.2f}")
        print(f"  [INVARIANT AUDIT] Final System Balance:   INR {total_system_final_capital:,.2f}")
        print(f"  [INVARIANT AUDIT] Users Capital:          INR {total_user_capital:,.2f}")
        print(f"  [INVARIANT AUDIT] Merchants Capital:      INR {total_merchant_capital:,.2f}")

        # Assertions
        self.assertEqual(len(errors), 0, f"Observed unexpected errors during load test: {errors[:5]}")
        self.assertEqual(total_system_final_capital, total_system_initial_capital, "Capital leakage detected in multi-threaded burst!")
        print("  [PASS] Mathematical conservation strictly maintained throughout festive burst!")


if __name__ == "__main__":
    unittest.main()
