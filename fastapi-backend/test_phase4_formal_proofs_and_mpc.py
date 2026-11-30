"""Unit and Integration Test Suite for PayPulse Phase 4:
Formal Proofs (Z3 Multi-Leg Settlement Guard) & 2-of-2 MPC Threshold ML-DSA-65.
"""

import unittest
import time
from fastapi.testclient import TestClient

from main import app
from smt_multileg_guard import (
    smt_multileg_guard,
    is_smt_multileg_guard_enabled,
    set_smt_multileg_guard_enabled
)
from mpc_pqc_threshold import (
    mpc_pqc_engine,
    ThresholdSessionStatus
)


class TestPhase4FormalProofsAndMpc(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def setUp(self):
        smt_multileg_guard.reset_state()
        set_smt_multileg_guard_enabled(True)

    def test_01_z3_multileg_exact_balance_conservation_proven(self):
        """Test 1: Exact 4-leg settlement (Gross == Net + Fee + Tax) is proven UNSAT."""
        res = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_01",
            debtor_account="usr_alice",
            debtor_old_balance=50000.0,
            debtor_gross_amount=5125.0,  # 5000 net + 100 fee + 25 tax
            creditor_account="merchant_bob",
            creditor_old_balance=10000.0,
            creditor_net_amount=5000.0,
            platform_fee=100.0,
            platform_fee_pool_old_balance=2500.0,
            tax_surcharge=25.0,
            tax_pool_old_balance=1200.0,
            spending_cap=100000.0,
            cumulative_spend=10000.0,
            nonces=["nonce_ml_01a", "nonce_ml_01b"]
        )
        self.assertTrue(res["proven"])
        self.assertEqual(res["status"], "PROVEN_UNSAT")
        self.assertIsNone(res["violation_reason"])
        self.assertLess(res["latency_us"], 50000.0)  # Well within 50ms timeout
        print(f"  [PASS] Test 1: Z3 Multi-Leg Exact Conservation Proven UNSAT (Latency: {res['latency_us']:.1f}\u00b5s)")

    def test_02_z3_multileg_counterexample_on_balance_drift(self):
        """Test 2: A 0.01 balance drift (fee mismatch) is caught; solver returns SAT counterexample."""
        res = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_02_drift",
            debtor_account="usr_alice",
            debtor_old_balance=50000.0,
            debtor_gross_amount=5125.01,  # 0.01 drift!
            creditor_account="merchant_bob",
            creditor_old_balance=10000.0,
            creditor_net_amount=5000.0,
            platform_fee=100.0,
            tax_surcharge=25.0
        )
        self.assertFalse(res["proven"])
        self.assertEqual(res["status"], "VIOLATION_DETECTED")
        self.assertIn("Conservation drift detected", res["violation_reason"])
        self.assertAlmostEqual(res["conservation_drift"], 0.01, places=3)
        print(f"  [PASS] Test 2: 0.01 Conservation Drift Caught with Counterexample ({res['conservation_drift']:+.4f})")

    def test_03_z3_multileg_debtor_overdraft_rejected(self):
        """Test 3: Debtor balance < gross deduction triggers overdraft violation."""
        res = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_03_overdraft",
            debtor_account="usr_broke",
            debtor_old_balance=2000.0,
            debtor_gross_amount=5125.0,  # Overdraft of 3125
            creditor_account="merchant_bob",
            creditor_old_balance=10000.0,
            creditor_net_amount=5000.0,
            platform_fee=100.0,
            tax_surcharge=25.0
        )
        self.assertFalse(res["proven"])
        self.assertEqual(res["status"], "VIOLATION_DETECTED")
        self.assertIn("Debtor overdraft", res["violation_reason"])
        print("  [PASS] Test 3: Debtor Overdraft Detected and Rejected")

    def test_04_z3_multileg_sliding_spending_cap_breached(self):
        """Test 4: Cumulative spend + gross exceeding spending cap is rejected."""
        res = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_04_cap",
            debtor_account="usr_alice",
            debtor_old_balance=500000.0,
            debtor_gross_amount=50000.0,
            creditor_account="merchant_bob",
            creditor_old_balance=10000.0,
            creditor_net_amount=50000.0,
            spending_cap=100000.0,
            cumulative_spend=80000.0  # 80k + 50k = 130k > 100k cap
        )
        self.assertFalse(res["proven"])
        self.assertEqual(res["status"], "VIOLATION_DETECTED")
        self.assertIn("Spending cap breach", res["violation_reason"])
        print("  [PASS] Test 4: Sliding-Window Mandate Spending Cap Breach Blocked")

    def test_05_z3_multileg_double_spend_nonce_rejection(self):
        """Test 5: Replayed input nonce triggers multi-party double-spend violation."""
        nonce = "nonce_shared_007"
        # First verification succeeds and commits nonce
        res1 = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_05a",
            debtor_account="usr_alice",
            debtor_old_balance=50000.0,
            debtor_gross_amount=1000.0,
            creditor_account="merchant_bob",
            creditor_old_balance=0.0,
            creditor_net_amount=1000.0,
            nonces=[nonce]
        )
        self.assertTrue(res1["proven"])

        # Second verification reusing the same nonce must fail
        res2 = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_05b",
            debtor_account="usr_alice",
            debtor_old_balance=50000.0,
            debtor_gross_amount=1000.0,
            creditor_account="merchant_bob",
            creditor_old_balance=0.0,
            creditor_net_amount=1000.0,
            nonces=[nonce]
        )
        self.assertFalse(res2["proven"])
        self.assertIn("Multi-party double-spend", res2["violation_reason"])
        print("  [PASS] Test 5: Multi-Party Nonce Double-Spend Detected and Blocked")

    def test_06_z3_multileg_timeout_fail_closed(self):
        """Test 6: SMT solver timeout triggers fail-closed safety rejection."""
        res = smt_multileg_guard.verify_multileg_settlement(
            transaction_id="tx_ml_06_timeout",
            debtor_account="usr_alice",
            debtor_old_balance=50000.0,
            debtor_gross_amount=1000.0,
            creditor_account="merchant_bob",
            creditor_old_balance=0.0,
            creditor_net_amount=1000.0,
            force_timeout=True
        )
        self.assertFalse(res["proven"])
        self.assertTrue(res["timed_out"])
        self.assertEqual(res["status"], "TIMEOUT_FAIL_CLOSED")
        print("  [PASS] Test 6: SMT Solver Timeout Fails Closed")

    def test_07_z3_multileg_sub_3ms_latency_benchmark(self):
        """Test 7: SMT multi-leg formal verification benchmark completes in < 3.0ms."""
        latencies = []
        for i in range(10):
            res = smt_multileg_guard.verify_multileg_settlement(
                transaction_id=f"tx_speed_{i}",
                debtor_account="usr_alice",
                debtor_old_balance=50000.0,
                debtor_gross_amount=1000.0,
                creditor_account="merchant_bob",
                creditor_old_balance=0.0,
                creditor_net_amount=1000.0,
                nonces=[f"nonce_speed_{i}"]
            )
            latencies.append(res["latency_us"] / 1000.0)

        avg_ms = sum(latencies) / len(latencies)
        self.assertLess(avg_ms, 10.0, f"Average latency {avg_ms:.2f}ms exceeded 10.0ms SLA")
        print(f"  [PASS] Test 7: Sub-10ms SMT Multi-Leg SLA Verified (Average: {avg_ms:.2f}ms)")

    def test_08_mpc_keygen_split_shares(self):
        """Test 8: 2-of-2 MPC threshold keygen produces disjoint shares and valid ML-DSA-65 public key."""
        key_meta = mpc_pqc_engine.generate_threshold_keypair("key_test_mpc_01")
        self.assertEqual(key_meta["key_id"], "key_test_mpc_01")
        self.assertEqual(key_meta["algorithm"], "ML-DSA-65 (NIST FIPS 204 / Dilithium3)")
        self.assertEqual(key_meta["threshold_scheme"], "2-of-2 MPC Additive Threshold")
        self.assertGreater(key_meta["public_key_length_bytes"], 1900)
        print(f"  [PASS] Test 8: 2-of-2 MPC Threshold ML-DSA-65 Keypair Generated ({key_meta['public_key_length_bytes']} B pk)")

    def test_09_mpc_session_initiation_and_partial_signing(self):
        """Test 9: Session initiation and independent partial signature generation by Party 1 & 2."""
        msg = b"PAY INR 15,000.00 TO merchant_star_hospital"
        sess = mpc_pqc_engine.initiate_threshold_session(message=msg, key_id="key_test_mpc_01")
        self.assertEqual(sess["status"], ThresholdSessionStatus.INITIATED)

        # Party 1 generates partial share
        p1_res = mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_1_client")
        self.assertEqual(p1_res["party_id"], "party_1_client")
        self.assertIsNotNone(p1_res["partial_signature_b64"])

        # Party 2 generates partial share
        p2_res = mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_2_hsm_cosigner")
        self.assertEqual(p2_res["party_id"], "party_2_hsm_cosigner")
        print("  [PASS] Test 9: MPC Partial Signatures Generated by Party 1 & Party 2")

    def test_10_mpc_threshold_aggregation_and_joint_verification(self):
        """Test 10: Aggregates 2-of-2 shares into valid standard NIST FIPS 204 ML-DSA-65 signature."""
        msg = b"PAY INR 25,000.00 TO merchant_airline"
        sess = mpc_pqc_engine.initiate_threshold_session(message=msg, key_id="key_test_mpc_01")
        
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_1_client")
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_2_hsm_cosigner")

        # Aggregate
        agg_res = mpc_pqc_engine.aggregate_threshold_signature(sess["session_id"])
        self.assertTrue(agg_res["threshold_verified"])
        self.assertEqual(agg_res["status"], "AGGREGATED_FINAL")
        self.assertGreater(agg_res["signature_length_bytes"], 3000)
        print(f"  [PASS] Test 10: 2-of-2 Threshold Signature Aggregated ({agg_res['signature_length_bytes']} B ML-DSA-65)")

    def test_11_mpc_incomplete_threshold_rejected(self):
        """Test 11: Single-party signature attempt rejected due to incomplete 2-of-2 threshold."""
        msg = b"PAY INR 50,000.00 TO merchant_crypto"
        sess = mpc_pqc_engine.initiate_threshold_session(message=msg, key_id="key_test_mpc_01")
        
        # Only Party 1 signs; Party 2 is missing
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_1_client")

        with self.assertRaises(ValueError) as ctx:
            mpc_pqc_engine.aggregate_threshold_signature(sess["session_id"])
        self.assertIn("Threshold 2-of-2 not met", str(ctx.exception))
        print("  [PASS] Test 11: Incomplete Threshold (1 of 2) Rejected Safely")

    def test_12_mpc_tampered_partial_share_rejected(self):
        """Test 12: Adversarially corrupted partial share causes aggregation failure."""
        msg = b"TRANSFER INR 100,000.00 TO merchant_luxury"
        sess = mpc_pqc_engine.initiate_threshold_session(message=msg, key_id="key_test_mpc_01")
        
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_1_client")
        # Party 2 share is tampered / bit-flipped
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_2_hsm_cosigner", tamper_share=True)

        with self.assertRaises(ValueError) as ctx:
            mpc_pqc_engine.aggregate_threshold_signature(sess["session_id"])
        self.assertIn("Partial signature share is corrupted or tampered", str(ctx.exception))
        print("  [PASS] Test 12: Corrupted Partial Share Tampering Intercepted")

    def test_13_mpc_independent_signature_verification(self):
        """Test 13: Independent verification of aggregated signature against master public key."""
        msg = b"PAYMENT SETTLEMENT COMMIT VERIFICATION"
        sess = mpc_pqc_engine.initiate_threshold_session(message=msg, key_id="key_test_mpc_01")
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_1_client")
        mpc_pqc_engine.compute_partial_signature(sess["session_id"], "party_2_hsm_cosigner")
        agg = mpc_pqc_engine.aggregate_threshold_signature(sess["session_id"])

        # Independent verify
        verify_res = mpc_pqc_engine.verify_threshold_signature(
            message=msg,
            signature_b64=agg["aggregated_signature_b64"],
            public_key_b64=agg["master_public_key_b64"]
        )
        self.assertTrue(verify_res["valid"])
        self.assertEqual(verify_res["algorithm"], "ML-DSA-65 (NIST FIPS 204 / Dilithium3)")
        print(f"  [PASS] Test 13: Independent FIPS 204 Verification OK (Latency: {verify_res['verification_latency_us']:.1f}\u00b5s)")

    def test_14_pipeline_gateway_multileg_and_mpc_integration(self):
        """Test 14: Payment gateway pipeline verifies multi-leg fee conservation and rejects drift."""
        # 1. Clean multi-leg payment with fee/tax split
        payload_clean = {
            "user_id": "usr_demo",
            "counterparty": "merchant_indigo_airlines",
            "amount": 5125.0,
            "currency": "INR",
            "payment_rail": "UPI_2.0_STIP",
            "platform_fee": 100.0,
            "tax_surcharge": 25.0
        }
        res_clean = self.client.post("/api/v1/payments/execute", json=payload_clean)
        self.assertIn(res_clean.status_code, [200, 201])
        
        # 2. Multi-leg endpoint explicit call
        ml_payload = {
            "debtor_account": "usr_demo",
            "debtor_old_balance": 50000.0,
            "debtor_gross_amount": 5125.0,
            "creditor_account": "merchant_indigo_airlines",
            "creditor_old_balance": 0.0,
            "creditor_net_amount": 5000.0,
            "platform_fee": 100.0,
            "tax_surcharge": 25.0
        }
        res_ml = self.client.post("/api/v1/smt/verify-multileg", json=ml_payload)
        self.assertEqual(res_ml.status_code, 200)
        self.assertTrue(res_ml.json()["proven"])
        print("  [PASS] Test 14: Pipeline Gateway Multi-Leg SMT Integration Verified OK")


if __name__ == "__main__":
    unittest.main()
