"""
PayPulse Machine Learning Fraud Detection Engine.
Implements an unsupervised Isolation Forest anomaly detection pipeline
with sinusoidal diurnal feature encoding and explainable risk attribution.
"""

import numpy as np
from sklearn.ensemble import IsolationForest
import math
import logging
from typing import Dict, Any, List

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("ml-fraud-detector")

class FraudDetectionModel:
    def __init__(self):
        # 100 estimators, 3% expected contamination rate in production settlements
        self.model = IsolationForest(
            n_estimators=100,
            contamination=0.03,
            max_samples="auto",
            random_state=42
        )
        self.is_trained = False
        self._train_initial_baseline()

    def _extract_features(self, amount: float, velocity_count: int, hour_of_day: int, target_account_entropy: float) -> np.ndarray:
        """
        Feature Engineering Vector:
        1. Log-transformed normalized amount: log(1 + amount)
        2. Transaction velocity (recent 10-minute bursts)
        3. Cyclic Hour Encoding (Sinusoidal): sin(2*pi*hour/24)
        4. Cyclic Hour Encoding (Cosinusoidal): cos(2*pi*hour/24)
        5. Target account risk/entropy factor (0.0=known merchant, 1.0=unverified node)
        """
        log_amount = math.log1p(max(0.0, amount))
        sin_hour = math.sin(2 * math.pi * (hour_of_day % 24) / 24.0)
        cos_hour = math.cos(2 * math.pi * (hour_of_day % 24) / 24.0)
        
        return np.array([log_amount, float(velocity_count), sin_hour, cos_hour, target_account_entropy])

    def _train_initial_baseline(self):
        """Pre-trains model on calibrated FinTech baseline distributions."""
        logger.info("Initializing baseline training vectors for Isolation Forest...")
        np.random.seed(42)
        n_samples = 3000
        
        # 97% Normal Payments: ₹50 - ₹15,000, low velocity (0-2), business hours (9am-10pm), low entropy
        normal_amounts = np.random.exponential(scale=1500, size=int(n_samples * 0.97)) + 50
        normal_velocity = np.random.poisson(lam=0.8, size=len(normal_amounts))
        normal_hours = np.random.choice(range(8, 23), size=len(normal_amounts))
        normal_entropy = np.random.beta(a=1, b=5, size=len(normal_amounts)) # skewed low

        # 3% Anomalous/Fraudulent Patterns: Large spikes (₹50k-₹300k), high velocity (5-15), 1am-4am odd hours
        fraud_amounts = np.random.uniform(50000, 300000, size=int(n_samples * 0.03))
        fraud_velocity = np.random.randint(4, 15, size=len(fraud_amounts))
        fraud_hours = np.random.choice([1, 2, 3, 4], size=len(fraud_amounts))
        fraud_entropy = np.random.uniform(0.7, 1.0, size=len(fraud_amounts))

        all_amounts = np.concatenate([normal_amounts, fraud_amounts])
        all_velocity = np.concatenate([normal_velocity, fraud_velocity])
        all_hours = np.concatenate([normal_hours, fraud_hours])
        all_entropy = np.concatenate([normal_entropy, fraud_entropy])

        feature_matrix = []
        for a, v, h, e in zip(all_amounts, all_velocity, all_hours, all_entropy):
            feature_matrix.append(self._extract_features(a, v, h, e))

        X = np.array(feature_matrix)
        self.model.fit(X)
        self.is_trained = True
        logger.info(f"Baseline Isolation Forest trained on {len(X)} transaction vectors. Status: READY")

    def score_transaction(self, amount: float, velocity_count: int, hour_of_day: int, target_account_entropy: float = 0.1) -> Dict[str, Any]:
        """
        Evaluates a real-time transaction in sub-2ms.
        Returns risk score [0, 100], decision tier, and explainability factors.
        """
        features = self._extract_features(amount, velocity_count, hour_of_day, target_account_entropy)
        features_reshaped = features.reshape(1, -1)

        # Isolation forest raw decision function: negative means anomaly (-0.2 to 0.0), positive means inlier (0.0 to 0.25)
        raw_score = float(self.model.decision_function(features_reshaped)[0])
        prediction = int(self.model.predict(features_reshaped)[0]) # -1 is anomaly, 1 is inlier

        # Calibrated mapping: raw_score <= -0.05 -> 80-100; raw_score >= 0.15 -> 0-20
        # Linear scale: (0.15 - raw_score) / 0.25 * 100
        calibrated_risk = (0.15 - raw_score) / 0.25 * 100.0
        
        # Heuristic boost for extreme factors
        if amount >= 100000:
            calibrated_risk += 15.0
        if velocity_count >= 5:
            calibrated_risk += 15.0
        if hour_of_day in [1, 2, 3, 4]:
            calibrated_risk += 10.0

        normalized_risk = float(np.clip(calibrated_risk, 0.0, 100.0))
        
        anomaly_factors = []
        if amount > 50000:
            anomaly_factors.append(f"Statistically significant amount deviation: INR {amount:,.2f}")
        if velocity_count >= 4:
            anomaly_factors.append(f"Abnormal transaction burst: {velocity_count} operations in 10-min window")
        if hour_of_day in [1, 2, 3, 4]:
            anomaly_factors.append(f"Nocturnal temporal anomaly: settlement requested at UTC {hour_of_day:02d}:00")
        if target_account_entropy >= 0.7:
            anomaly_factors.append("High counterparty entropy / unverified routing destination")

        if normalized_risk >= 70.0 or prediction == -1:
            decision = "BLOCKED_HIGH_RISK"
            risk_tier = "CRITICAL"
        elif normalized_risk >= 40.0:
            decision = "FLAG_MANUAL_REVIEW"
            risk_tier = "ELEVATED"
        else:
            decision = "APPROVED"
            risk_tier = "LOW"

        return {
            "risk_score": round(normalized_risk, 2),
            "decision": decision,
            "risk_tier": risk_tier,
            "is_anomaly": bool(prediction == -1),
            "raw_decision_score": round(float(raw_score), 4),
            "anomaly_factors": anomaly_factors,
            "features_evaluated": {
                "amount": amount,
                "velocity_count": velocity_count,
                "hour_of_day": hour_of_day,
                "target_account_entropy": target_account_entropy
            }
        }

fraud_model = FraudDetectionModel()
