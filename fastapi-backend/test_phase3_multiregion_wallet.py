"""
Automated Test Suite for PayPulse Phase 3: Multi-Region Active-Active Wallet
Verifies:
  1. Home-Region vs Cross-Region Write Latency Optimization (REGIONAL BY ROW)
  2. Consistency Split: STRICT_CP (Balance Mutation) vs BOUNDED_AP (Follower Read)
  3. Conflicting Cross-Region Concurrent Double-Spending Prevention
  4. Regional Catastrophic Failure & Chaos Drill (RPO = 0, RTO Measurement)
  5. Mathematical Multi-Region Closed-System Conservation (sum(balances) == invariant)
"""

import time
import random
import unittest
import threading
from concurrent.futures import ThreadPoolExecutor
from phase3_multiregion_wallet import (
    MultiRegionActiveActiveCluster,
    MultiRegionApiGateway,
    Region,
    ConsistencyMode
)


class TestPhase3MultiRegionWallet(unittest.TestCase):

    def setUp(self):
        self.cluster = MultiRegionActiveActiveCluster()
        self.gateway = MultiRegionApiGateway(self.cluster)

    # =========================================================================
    # Test 1: Home-Region vs Out-of-Region Write Latency Comparison
    # =========================================================================
    def test_01_home_region_vs_foreign_region_latency(self):
        """Proves that Home-Region Pinning (REGIONAL BY ROW) eliminates WAN hops on hot path."""
        print("\n--- Test 1: Home-Region vs Out-of-Region Write Latency ---")
        account_id = "acc_mumbai_merchant"
        # Pin account to MUMBAI
        self.cluster.provision_account(account_id, home_region=Region.MUMBAI, initial_balance=50000.0)

        # Write A: Initiated from MUMBAI (Home Region)
        res_home = self.gateway.route_request(
            endpoint_type=ConsistencyMode.STRICT_CP,
            account_id=account_id,
            client_region=Region.MUMBAI,
            amount_delta=-100.0
        )
        self.assertTrue(res_home["success"])
        self.assertTrue(res_home["isHomeRegionWrite"])
        home_latency = res_home["latencyMs"]

        # Write B: Initiated from BENGALURU (Foreign Region)
        # Must forward to MUMBAI leaseholder over WAN
        res_foreign = self.gateway.route_request(
            endpoint_type=ConsistencyMode.STRICT_CP,
            account_id=account_id,
            client_region=Region.BENGALURU,
            amount_delta=-100.0
        )
        self.assertTrue(res_foreign["success"])
        self.assertFalse(res_foreign["isHomeRegionWrite"])
        foreign_latency = res_foreign["latencyMs"]

        print(f"  [BENCHMARK] Home Region Write (Mumbai -> Mumbai):    {home_latency:.2f} ms")
        print(f"  [BENCHMARK] Foreign Region Write (Bengaluru -> Mumbai): {foreign_latency:.2f} ms")
        speedup = foreign_latency / home_latency if home_latency > 0 else 1.0
        print(f"  [RESULT] Home-Region Pinning latency speedup: {speedup:.1f}x faster than cross-region WAN hop!")

        self.assertLess(home_latency, foreign_latency)
        print("  [PASS] Home-Region Pinning proven faster than foreign-region WAN forwarding.")

    # =========================================================================
    # Test 2: Consistency Split (STRICT_CP vs BOUNDED_AP Follower Reads)
    # =========================================================================
    def test_02_consistency_mode_split(self):
        """Verifies that balance writes require STRICT_CP quorum while history reads use local AP replicas."""
        print("\n--- Test 2: Consistency Split (STRICT_CP vs BOUNDED_AP) ---")
        account_id = "acc_hyderabad_user"
        self.cluster.provision_account(account_id, home_region=Region.HYDERABAD, initial_balance=2500.0)

        # Step 1: CP Balance Mutation
        cp_res = self.gateway.route_request(
            endpoint_type=ConsistencyMode.STRICT_CP,
            account_id=account_id,
            client_region=Region.HYDERABAD,
            amount_delta=500.0
        )
        self.assertEqual(cp_res["consistency"], "STRICT_CP")
        self.assertEqual(cp_res["newBalance"], 3000.0)
        self.assertEqual(cp_res["quorumReplicationNodes"], 3)
        print(f"  [PASS] CP Balance Mutation replicated across 3-node quorum. Balance: INR {cp_res['newBalance']}")

        # Step 2: AP Follower Read from foreign region (Bengaluru client reading Hyderabad user history)
        # Should read locally from Bengaluru replica with sub-millisecond intra-DC latency
        ap_res = self.gateway.route_request(
            endpoint_type=ConsistencyMode.BOUNDED_AP,
            account_id=account_id,
            client_region=Region.BENGALURU
        )
        self.assertEqual(ap_res["consistency"], "BOUNDED_AP")
        self.assertEqual(ap_res["readMode"], "LOCAL_FOLLOWER_READ")
        self.assertEqual(ap_res["readRegion"], Region.BENGALURU.value)
        self.assertLessEqual(ap_res["latencyMs"], 3.0)
        print(f"  [PASS] AP Follower Read served from local replica in {ap_res['latencyMs']:.2f} ms without WAN roundtrip!")

    # =========================================================================
    # Test 3: Conflicting Cross-Region Concurrent Double-Spending Prevention
    # =========================================================================
    def test_03_concurrent_cross_region_double_spending(self):
        """Simultaneous conflicting debits from Mumbai and Hyderabad must never over-spend."""
        print("\n--- Test 3: Concurrent Cross-Region Double-Spending Prevention ---")
        account_id = "acc_race_victim"
        # Seed wallet with exactly INR 100.00
        self.cluster.provision_account(account_id, home_region=Region.MUMBAI, initial_balance=100.0)

        results = []
        barrier = threading.Barrier(2)

        def attempt_debit(region: Region):
            barrier.wait() # Ensure both threads fire at the exact same microsecond!
            res = self.gateway.route_request(
                endpoint_type=ConsistencyMode.STRICT_CP,
                account_id=account_id,
                client_region=region,
                amount_delta=-100.0
            )
            results.append(res)

        t1 = threading.Thread(target=attempt_debit, args=(Region.MUMBAI,))
        t2 = threading.Thread(target=attempt_debit, args=(Region.HYDERABAD,))

        t1.start()
        t2.start()
        t1.join()
        t2.join()

        successes = [r for r in results if r["success"]]
        failures = [r for r in results if not r["success"]]

        print(f"  [RACE] Successful transfers: {len(successes)} / 2")
        print(f"  [RACE] Rejected transfers:   {len(failures)} / 2")

        # Invariant checks:
        self.assertEqual(len(successes), 1, "Exactly one debit must succeed!")
        self.assertEqual(len(failures), 1, "The conflicting concurrent debit must be rejected!")
        self.assertEqual(failures[0]["error"], "INSUFFICIENT_FUNDS")

        final_balance = self.cluster._wallets[account_id].balance
        self.assertEqual(final_balance, 0.0, "Balance must never drop below 0.00 (Zero Overdraft)!")
        print(f"  [PASS] Cross-region double-spending intercepted. Final account balance: INR {final_balance:.2f}")

    # =========================================================================
    # Test 4: Regional Catastrophic Failure & Chaos Drill (RPO = 0, RTO Measure)
    # =========================================================================
    def test_04_regional_failure_chaos_drill(self):
        """Simulates complete failure of Bengaluru region; proves RPO=0 and measures RTO."""
        print("\n--- Test 4: Regional Failure Chaos Drill (RPO = 0, RTO Measurement) ---")
        account_id = "acc_bengaluru_resident"
        # User whose leaseholder was initially in Bengaluru
        self.cluster.provision_account(account_id, home_region=Region.BENGALURU, initial_balance=10000.0)

        # Initial write in Bengaluru
        pre_res = self.gateway.route_request(ConsistencyMode.STRICT_CP, account_id, Region.BENGALURU, -1000.0)
        self.assertTrue(pre_res["success"])
        self.assertEqual(pre_res["newBalance"], 9000.0)

        # Chaos Injection: Cut all fiber links to BENGALURU!
        print("  [CHAOS] Injecting complete network partition: severing Region.BENGALURU...")
        chaos_report = self.cluster.simulate_region_failure(Region.BENGALURU)
        self.assertTrue(chaos_report["quorumMaintained"])
        self.assertEqual(chaos_report["rpoDataLoss"], 0)
        print(f"  [CHAOS] Surviving nodes: {chaos_report['survivingNodes']} (Quorum maintained: 2/3)")

        # Request arriving after region failure -> Triggers automatic failover to surviving leaseholder
        post_res = self.gateway.route_request(
            endpoint_type=ConsistencyMode.STRICT_CP,
            account_id=account_id,
            client_region=Region.MUMBAI,
            amount_delta=-2000.0
        )
        self.assertTrue(post_res["success"])
        self.assertEqual(post_res["newBalance"], 7000.0)
        self.assertNotEqual(post_res["leaseholderRegion"], Region.BENGALURU.value)

        # Inspect failover telemetry
        self.assertGreater(len(self.cluster.failover_events), 0)
        failover_event = self.cluster.failover_events[-1]
        rto_ms = failover_event["failoverRtoMs"]
        print(f"  [FAILOVER] Raft leaseholder failover completed in: {rto_ms:.2f} ms (RTO)")
        print(f"  [FAILOVER] Old Leaseholder: {failover_event['oldLeaseholder']} -> New Leaseholder: {failover_event['newLeaseholder']}")
        print(f"  [SURVIVOR] Zero data loss verified (RPO = 0). Post-failure balance: INR {post_res['newBalance']:.2f}")

        # Recover region
        rec_res = self.cluster.recover_region(Region.BENGALURU)
        self.assertEqual(rec_res["activeNodes"], 3)
        print("  [RECOVER] Region.BENGALURU restored and re-synchronized to 3-node cluster.")

    # =========================================================================
    # Test 5: Multi-Region Closed-System Conservation (100 Randomized Transfers)
    # =========================================================================
    def test_05_multi_region_conservation_property_test(self):
        """100 concurrent cross-region transfers across 10 accounts; sum(balances) must remain exactly invariant."""
        print("\n--- Test 5: Multi-Region Closed-System Conservation Property Test ---")
        regions = [Region.MUMBAI, Region.HYDERABAD, Region.BENGALURU]
        accounts = [f"acc_multi_{i}" for i in range(10)]
        initial_per_account = 10000.0
        expected_total = len(accounts) * initial_per_account # INR 100,000.00

        # Provision 10 accounts distributed across all 3 regions
        for i, acc in enumerate(accounts):
            home_reg = regions[i % len(regions)]
            self.cluster.provision_account(acc, home_region=home_reg, initial_balance=initial_per_account)

        def execute_random_transfer(tx_idx: int):
            src, dst = random.sample(accounts, 2)
            amount = round(random.uniform(50.0, 300.0), 2)
            origin_reg = random.choice(regions)

            # Atomic double-entry transfer across regions
            debit_res = self.cluster.execute_balance_mutation_cp(src, -amount, origin_reg, tx_type="DEBIT")
            if debit_res["success"]:
                self.cluster.execute_balance_mutation_cp(dst, amount, origin_reg, tx_type="CREDIT")

        with ThreadPoolExecutor(max_workers=8) as executor:
            list(executor.map(execute_random_transfer, range(100)))

        # Final audit: Verify sum of all account balances across all regions
        actual_total = sum(self.cluster._wallets[acc].balance for acc in accounts)
        actual_total = round(actual_total, 2)

        print(f"  [AUDIT] Expected System Capital: INR {expected_total:,.2f}")
        print(f"  [AUDIT] Actual System Capital:   INR {actual_total:,.2f}")

        self.assertEqual(actual_total, expected_total, "Multi-region closed system capital was not conserved!")
        for acc in accounts:
            bal = self.cluster._wallets[acc].balance
            self.assertGreaterEqual(bal, 0.0, f"Account {acc} overdrafted! Balance: {bal}")

        print("  [PASS] Mathematical conservation proven: Zero capital leaked or created across all 3 regions.")


if __name__ == "__main__":
    unittest.main()
