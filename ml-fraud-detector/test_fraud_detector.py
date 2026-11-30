"""
Unit test suite for PayPulse ML Fraud Detector.
Validates Isolation Forest decision boundaries, normal retail approvals,
and statistical anomaly interceptions.
"""

import unittest
from model import fraud_model

class TestFraudDetectionModel(unittest.TestCase):

    def test_model_is_trained_on_init(self):
        self.assertTrue(fraud_model.is_trained, "Model must be trained on initialization")

    def test_normal_low_value_daytime_transaction(self):
        # ₹450 payment at 2:00 PM (14:00 UTC) with 0 prior velocity
        res = fraud_model.score_transaction(amount=450.0, velocity_count=0, hour_of_day=14, target_account_entropy=0.05)
        self.assertEqual(res["decision"], "APPROVED", f"Normal transaction should be approved, got: {res}")
        self.assertEqual(res["risk_tier"], "LOW")
        self.assertFalse(res["is_anomaly"])
        self.assertLess(res["risk_score"], 40.0)

    def test_extreme_amount_nocturnal_burst_fraud(self):
        # ₹180,000 payment at 3:00 AM (03:00 UTC) with 8 rapid bursts
        res = fraud_model.score_transaction(amount=180000.0, velocity_count=8, hour_of_day=3, target_account_entropy=0.9)
        self.assertEqual(res["decision"], "BLOCKED_HIGH_RISK", f"Extreme anomaly should be blocked, got: {res}")
        self.assertEqual(res["risk_tier"], "CRITICAL")
        self.assertTrue(res["is_anomaly"])
        self.assertGreaterEqual(res["risk_score"], 70.0)
        self.assertGreaterEqual(len(res["anomaly_factors"]), 2)

    def test_velocity_burst_spike(self):
        # ₹5,000 payment but 9 previous transactions in 10 minutes
        res = fraud_model.score_transaction(amount=5000.0, velocity_count=9, hour_of_day=11, target_account_entropy=0.2)
        self.assertIn(res["decision"], ["FLAG_MANUAL_REVIEW", "BLOCKED_HIGH_RISK"])
        self.assertGreaterEqual(res["risk_score"], 40.0)

if __name__ == "__main__":
    unittest.main()
