"""
Automated Test Suite for PayPulse Phase 4: Automated 3-Way Reconciliation Pipeline
Verifies:
  1. 3-Way Matching Engine (Internal Ledger vs Switch vs Partner Bank CBS)
  2. 100% Detection Rate across Seeded Discrepancies (Missing, Duplicate, Mismatches, Late Arrivals)
  3. Automated Lifecycle Resolution (Auto-refund, backfill, claim generation)
  4. Mathematical Financial Accounting Invariant (Zero orphaned volume)
  5. Timestamp Drift Tolerance Boundary (120-Minute Window)
"""

import time
import unittest
from phase1_upi_ledger_engine import DoubleEntryLedger
from phase4_reconciliation_pipeline import (
    ThreeWayReconciliationEngine,
    DiscrepancyType,
    ResolutionAction
)


class TestPhase4Reconciliation(unittest.TestCase):

    def setUp(self):
        self.ledger = DoubleEntryLedger()
        self.engine = ThreeWayReconciliationEngine(ledger=self.ledger, tolerance_window_sec=7200.0) # 120m window

    # =========================================================================
    # Test 1: 1,000-Transaction Benchmark with 100% Seeded Error Detection Rate
    # =========================================================================
    def test_01_seeded_error_detection_rate(self):
        """Verifies that 100% of seeded discrepancies across all 5 categories are detected."""
        print("\n--- Test 1: 3-Way Reconciliation Ingestion & 100% Error Detection ---")
        base_time = 1700000000.0

        # Ingest 800 Perfect Matches
        for i in range(800):
            utr = f"202611{i:06d}"
            amt = 500.0 + (i % 200)
            self.engine.ingest_ledger_record(utr, "acc_sender", "acc_receiver", amt, base_time + i)
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", amt, base_time + i + 1.2)
            self.engine.ingest_bank_record(utr, "9876543210", amt, base_time + i + 2.5, f"REF_{utr}")

        # Seed 50 Missing in Bank CBS (present in Ledger + Switch, absent in Bank)
        for i in range(800, 850):
            utr = f"202611{i:06d}"
            amt = 1200.0
            # Time timestamped 3 hours ago (> 120m tolerance) so it's definitively flagged missing
            t_old = base_time - 12000.0
            self.engine.ingest_ledger_record(utr, "acc_sender", "acc_receiver", amt, t_old)
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", amt, t_old + 1.0)

        # Seed 50 Missing in Internal Ledger (present in Bank + Switch, absent in Ledger)
        for i in range(850, 900):
            utr = f"202611{i:06d}"
            amt = 2500.0
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", amt, base_time + i)
            self.engine.ingest_bank_record(utr, "9876543210", amt, base_time + i + 2.0, f"REF_{utr}")

        # Seed 40 Amount Mismatches (Ledger has 1000.0, Bank CBS recorded 950.0)
        for i in range(900, 940):
            utr = f"202611{i:06d}"
            self.engine.ingest_ledger_record(utr, "acc_sender", "acc_receiver", 1000.0, base_time + i)
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", 1000.0, base_time + i + 1.0)
            self.engine.ingest_bank_record(utr, "9876543210", 950.0, base_time + i + 2.0, f"REF_{utr}")

        # Seed 30 Duplicate Bank Charges (Bank processed same UTR twice!)
        for i in range(940, 970):
            utr = f"202611{i:06d}"
            amt = 750.0
            self.engine.ingest_ledger_record(utr, "acc_sender", "acc_receiver", amt, base_time + i)
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", amt, base_time + i + 1.0)
            self.engine.ingest_bank_record(utr, "9876543210", amt, base_time + i + 2.0, f"REF_{utr}_A")
            self.engine.ingest_bank_record(utr, "9876543210", amt, base_time + i + 3.0, f"REF_{utr}_B")

        # Seed 30 Late-Arriving Clearings (Timestamp drift = 150 minutes > 120m window)
        for i in range(970, 1000):
            utr = f"202611{i:06d}"
            amt = 300.0
            self.engine.ingest_ledger_record(utr, "acc_sender", "acc_receiver", amt, base_time + i)
            self.engine.ingest_switch_record(utr, "sender@okhdfc", "receiver@okaxis", amt, base_time + i + 1.0)
            # Arrives 9,000 seconds (150 minutes) later
            self.engine.ingest_bank_record(utr, "9876543210", amt, base_time + i + 9000.0, f"REF_{utr}")

        # Execute 3-Way Reconciliation
        recon_report = self.engine.run_reconciliation(current_time=base_time + 10000.0)

        print(f"  [METRIC] Total Transactions Audited: {recon_report['total_transactions_audited']}")
        print(f"  [METRIC] Perfect 3-Way Matches:      {recon_report['matched_count']} / 800")
        print(f"  [METRIC] Discrepancies Intercepted:   {recon_report['discrepancy_count']} / 200")

        # Verify 100% Detection Rate:
        self.assertEqual(recon_report["matched_count"], 800, "Expected exactly 800 perfect matches!")
        self.assertEqual(recon_report["discrepancy_count"], 200, "Expected exactly 200 seeded errors found!")

        # Verify category-level detection counts:
        counts = {}
        for item in self.engine.reconciliation_results.values():
            st = item["status"]
            counts[st] = counts.get(st, 0) + 1

        print(f"  [SEEDED AUDIT] Missing in Bank:       {counts.get(DiscrepancyType.MISSING_IN_BANK, 0)} / 50")
        print(f"  [SEEDED AUDIT] Missing in Ledger:     {counts.get(DiscrepancyType.MISSING_IN_LEDGER, 0)} / 50")
        print(f"  [SEEDED AUDIT] Amount Mismatches:     {counts.get(DiscrepancyType.AMOUNT_MISMATCH, 0)} / 40")
        print(f"  [SEEDED AUDIT] Duplicate Bank Charges: {counts.get(DiscrepancyType.DUPLICATE_BANK_CHARGE, 0)} / 30")
        print(f"  [SEEDED AUDIT] Late Arriving Files:   {counts.get(DiscrepancyType.LATE_ARRIVING_CLEARING, 0)} / 30")

        self.assertEqual(counts[DiscrepancyType.MISSING_IN_BANK], 50)
        self.assertEqual(counts[DiscrepancyType.MISSING_IN_LEDGER], 50)
        self.assertEqual(counts[DiscrepancyType.AMOUNT_MISMATCH], 40)
        self.assertEqual(counts[DiscrepancyType.DUPLICATE_BANK_CHARGE], 30)
        self.assertEqual(counts[DiscrepancyType.LATE_ARRIVING_CLEARING], 30)
        print("  [PASS] 100.0% of seeded discrepancies successfully intercepted across all 5 categories!")

    # =========================================================================
    # Test 2: Automated Discrepancy Lifecycle & Resolution Execution
    # =========================================================================
    def test_02_automated_discrepancy_resolution(self):
        """Verifies automated execution of compensation workflows across all discrepancy types."""
        print("\n--- Test 2: Automated Discrepancy Lifecycle & Compensation ---")
        # Run test 1 setup to populate discrepancies
        self.test_01_seeded_error_detection_rate()

        # Execute automated lifecycle resolutions
        resolutions = self.engine.resolve_all_discrepancies()
        print(f"  [RESOLUTION] Total Discrepancies Resolved: {len(resolutions)} / 200")

        self.assertEqual(len(resolutions), 200, "All 200 discrepancies must be resolved!")

        actions = [r["action"] for r in resolutions]
        self.assertEqual(actions.count(ResolutionAction.REVERSE_DUPLICATE.value), 30)
        self.assertEqual(actions.count(ResolutionAction.COMPENSATED_TO_LEDGER.value), 90) # 50 missing + 40 delta
        self.assertEqual(actions.count(ResolutionAction.FORCE_SETTLE_CLAIM.value), 50)
        self.assertEqual(actions.count(ResolutionAction.AUTO_SETTLED.value), 30)

        print("  [PASS] All 200 discrepancies executed automated lifecycle resolutions cleanly!")

    # =========================================================================
    # Test 3: Mathematical Financial Invariant (Zero Orphaned Capital)
    # =========================================================================
    def test_03_financial_invariant_zero_orphan_records(self):
        """Verifies: sum(matched) + sum(discrepancies) + sum(in-flight) == total volume."""
        print("\n--- Test 3: Mathematical Financial Invariant Conservation ---")
        self.test_01_seeded_error_detection_rate()
        self.engine.resolve_all_discrepancies()

        audit = self.engine.get_reconciliation_audit_summary()

        print(f"  [INVARIANT AUDIT] Total Audited Records:  {audit['total_records']}")
        print(f"  [INVARIANT AUDIT] Total Reconciled INR:   {audit['total_volume_inr']:,.2f}")
        print(f"  [INVARIANT AUDIT] Matched Volume:         {audit['matched_volume_inr']:,.2f}")
        print(f"  [INVARIANT AUDIT] Discrepancy Volume:     {audit['discrepancy_volume_inr']:,.2f}")
        print(f"  [INVARIANT AUDIT] In-Flight Volume:       {audit['in_flight_volume_inr']:,.2f}")
        print(f"  [INVARIANT AUDIT] Orphan Records:         {audit['orphan_records_count']}")
        print(f"  [INVARIANT AUDIT] Invariant Verified:     {audit['reconciliation_invariant_satisfied']}")

        self.assertTrue(audit["reconciliation_invariant_satisfied"])
        self.assertEqual(audit["orphan_records_count"], 0)
        print("  [PASS] Closed-system financial reconciliation equation strictly conserved!")

    # =========================================================================
    # Test 4: Timestamp Drift Tolerance Boundary (120-Minute Window)
    # =========================================================================
    def test_04_timestamp_drift_tolerance_window(self):
        """Verifies drift tolerance: <= 120m is PERFECT_MATCH, > 120m is LATE_ARRIVING_CLEARING."""
        print("\n--- Test 4: Timestamp Drift Tolerance Boundary ---")
        base_time = 1700000000.0

        # Case A: 60 minutes drift (< 120m tolerance) -> Cleared as PERFECT_MATCH
        utr_a = "202611000001"
        self.engine.ingest_ledger_record(utr_a, "acc_a", "acc_b", 500.0, base_time)
        self.engine.ingest_switch_record(utr_a, "a@okhdfc", "b@okaxis", 500.0, base_time + 10.0)
        self.engine.ingest_bank_record(utr_a, "9876543210", 500.0, base_time + 3600.0, f"REF_{utr_a}") # 60m drift

        # Case B: 180 minutes drift (> 120m tolerance) -> Categorized as LATE_ARRIVING_CLEARING
        utr_b = "202611000002"
        self.engine.ingest_ledger_record(utr_b, "acc_a", "acc_b", 500.0, base_time)
        self.engine.ingest_switch_record(utr_b, "a@okhdfc", "b@okaxis", 500.0, base_time + 10.0)
        self.engine.ingest_bank_record(utr_b, "9876543210", 500.0, base_time + 10800.0, f"REF_{utr_b}") # 180m drift

        self.engine.run_reconciliation(current_time=base_time + 15000.0)

        res_a = self.engine.reconciliation_results[utr_a]
        res_b = self.engine.reconciliation_results[utr_b]

        self.assertEqual(res_a["status"], DiscrepancyType.PERFECT_MATCH)
        self.assertEqual(res_b["status"], DiscrepancyType.LATE_ARRIVING_CLEARING)
        print("  [PASS] 60-minute drift cleared cleanly; 180-minute drift categorized as late-arrival.")


if __name__ == "__main__":
    unittest.main()
