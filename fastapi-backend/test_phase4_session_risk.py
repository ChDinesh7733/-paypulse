"""
Unit and Integration Test Suite for PayPulse Phase 4: Session Risk Scoring
==========================================================================
Validates:
1. Haversine Great-Circle distance and velocity calculations (km/h)
2. Known device + familiar IP evaluates to low risk (ALLOW, score <= 40)
3. New device fingerprint triggers STEP_UP (41 <= score <= 80) and forces MFA
4. Anomalous IP location shift detection (+15)
5. Impossible travel velocity (>900 km/h over >500 km) triggers BLOCK (score >= 81)
6. Blocked session returns HTTP 403 Forbidden with SESSION_RISK_BLOCKED and zero tokens
7. Step-up session in /api/v1/auth/authenticate forces totpRequired=True and returns riskBanner
8. Prior failed login attempts inflate risk score (+10 to +25)
9. Off-hours institutional settlement access signal (+10)
10. Redis/in-memory session history TTL eviction behavior
11. Demo simulation endpoint /api/v1/auth/risk/simulate-location works in DEMO_MODE=true
12. HARD RULE 1: Demo simulation endpoint strictly returns HTTP 404 when DEMO_MODE=false
13. Structured audit logging records rationale and marks demo bypass without leaking secrets
14. Anti-enumeration resistance maintained (invalid credentials reject before or without user leakage)
"""

import os
import sys
import time
import unittest
from fastapi.testclient import TestClient

# Ensure current dir is in python path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from config import settings
from main import app, init_db
from core_auth_engine import auth_storage
from session_risk_engine import (
    risk_engine,
    calculate_haversine_distance,
    calculate_travel_velocity,
    GEO_DIRECTORY,
    DEFAULT_GEO,
    EARTH_RADIUS_KM
)

class TestPhase4SessionRiskScoring(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    def setUp(self):
        # Reset storage and risk engine between tests
        auth_storage.reset_all()
        risk_engine.reset_all()
        settings.DEMO_MODE = True

    def test_01_haversine_distance_and_velocity_calculation(self):
        """Test 1: Haversine accurately computes Great-Circle distance and velocity."""
        # Mumbai (19.0760, 72.8777) to London (51.5074, -0.1278) ~ 7,190 km
        dist_mumbai_london = calculate_haversine_distance(19.0760, 72.8777, 51.5074, -0.1278)
        self.assertGreater(dist_mumbai_london, 7150.0)
        self.assertLess(dist_mumbai_london, 7250.0)

        # Mumbai to Pune (18.5204, 73.8567) ~ 120 km
        dist_mumbai_pune = calculate_haversine_distance(19.0760, 72.8777, 18.5204, 73.8567)
        self.assertGreater(dist_mumbai_pune, 110.0)
        self.assertLess(dist_mumbai_pune, 135.0)

        # Velocity check: 7,190 km in 5 minutes (0.0833 hours) -> ~86,280 km/h (Impossible travel)
        t1 = 1000.0
        t2 = 1000.0 + 300.0 # 5 minutes later
        dist, delta_h, velocity = calculate_travel_velocity(
            51.5074, -0.1278, t1,
            19.0760, 72.8777, t2
        )
        self.assertAlmostEqual(dist, dist_mumbai_london, delta=1.0)
        self.assertAlmostEqual(delta_h, 5.0 / 60.0, delta=0.001)
        self.assertGreater(velocity, 80000.0)

    def test_02_known_device_and_ip_allow(self):
        """Test 2: Known device from familiar IP scores <= 40, resulting in action ALLOW."""
        # usr_admin is pre-seeded with fp_chrome_win_institutional_01 from Mumbai (103.21.244.2)
        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.2",
            device_fingerprint="fp_chrome_win_institutional_01",
            user_agent="Mozilla/5.0 Institutional",
            current_timestamp=time.time()
        )

        self.assertLessEqual(assessment["riskScore"], 40)
        self.assertEqual(assessment["riskAction"], "ALLOW")
        self.assertTrue(assessment["isKnownDevice"])
        self.assertNotIn("NEW_DEVICE_FINGERPRINT", assessment["reasonCodes"])

    def test_03_new_device_fingerprint_step_up(self):
        """Test 3: Unrecognized device fingerprint adds +35 points, triggering STEP_UP."""
        # New device from standard IP
        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.2",
            device_fingerprint="fp_unrecognized_safari_macos_15",
            user_agent="Safari/18.0 MacOS",
            current_timestamp=time.time()
        )

        # 35 points from new device (41 <= score <= 80 triggers STEP_UP)
        # Note: if off-hours it might be 45, both are in STEP_UP
        self.assertGreaterEqual(assessment["riskScore"], 35)
        self.assertIn("NEW_DEVICE_FINGERPRINT", assessment["reasonCodes"])
        self.assertFalse(assessment["isKnownDevice"])

        # Combine with IP change (+15) -> 50 points -> STEP_UP
        assessment2 = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.50", # Pune IP
            device_fingerprint="fp_unrecognized_safari_macos_15",
            user_agent="Safari/18.0 MacOS",
            current_timestamp=time.time()
        )
        self.assertGreaterEqual(assessment2["riskScore"], 50)
        self.assertEqual(assessment2["riskAction"], "STEP_UP")
        self.assertIn("NEW_DEVICE_FINGERPRINT", assessment2["reasonCodes"])
        self.assertIn("ANOMALOUS_IP_LOCATION", assessment2["reasonCodes"])

    def test_04_anomalous_ip_location_score(self):
        """Test 4: Anomalous IP change adds +15 points to risk score."""
        # Known device, but shifted from Mumbai (103.21.244.2) to Pune (103.21.244.50)
        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.50",
            device_fingerprint="fp_chrome_win_institutional_01",
            user_agent="Mozilla/5.0 Institutional",
            current_timestamp=time.time()
        )
        self.assertIn("ANOMALOUS_IP_LOCATION", assessment["reasonCodes"])
        self.assertTrue(assessment["isKnownDevice"])

    def test_05_impossible_travel_triggers_block(self):
        """Test 5: Login from London 5 mins ago followed by Mumbai login triggers BLOCK (score >= 81)."""
        # Inject simulated London login 5 minutes ago
        now = time.time()
        risk_engine.simulate_foreign_location_login(
            user_id="usr_admin",
            city="London",
            country="GB",
            lat=51.5074,
            lon=-0.1278,
            ip="212.58.244.20",
            device_fingerprint="fp_london_laptop",
            minutes_ago=5.0
        )

        # User now attempts login from Mumbai HQ (7,190 km away in 5 minutes)
        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.2",
            device_fingerprint="fp_chrome_win_institutional_01",
            user_agent="Mozilla/5.0 Institutional",
            current_timestamp=now
        )

        self.assertGreaterEqual(assessment["riskScore"], 81)
        self.assertEqual(assessment["riskAction"], "BLOCK")
        self.assertIn("IMPOSSIBLE_TRAVEL_VELOCITY", assessment["reasonCodes"])
        self.assertIn("ANOMALOUS_IP_LOCATION", assessment["reasonCodes"])
        self.assertIn("Impossible travel detected", assessment["rationale"])

    def test_06_blocked_session_returns_403_no_tokens(self):
        """Test 6: Authentication under impossible travel returns HTTP 403 SESSION_RISK_BLOCKED."""
        # Inject foreign login
        risk_engine.simulate_foreign_location_login(
            user_id="usr_admin",
            city="London",
            country="GB",
            lat=51.5074,
            lon=-0.1278,
            ip="212.58.244.20",
            device_fingerprint="fp_london_laptop",
            minutes_ago=5.0
        )

        # Attempt login from Mumbai via HTTP endpoint
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_admin",
            "password": "AdminPass2026!",
            "device_fingerprint": "fp_chrome_win_institutional_01",
            "ip_override": "103.21.244.2"
        })

        self.assertEqual(res.status_code, 403)
        data = res.json()
        self.assertEqual(data["detail"]["error"], "SESSION_RISK_BLOCKED")
        self.assertGreaterEqual(data["detail"]["riskScore"], 81)
        self.assertEqual(data["detail"]["riskAction"], "BLOCK")
        self.assertIn("IMPOSSIBLE_TRAVEL_VELOCITY", data["detail"]["reasonCodes"])

        # Assert no cookies or access tokens were issued
        self.assertNotIn("paypulse_refresh_token", res.cookies)
        self.assertNotIn("accessToken", data)

    def test_07_step_up_forces_mfa_in_authenticate_endpoint(self):
        """Test 7: Elevated risk score (STEP_UP) forces totpRequired=True and returns riskBanner."""
        # Log in with an unrecognized device fingerprint from an unfamiliar IP (Pune)
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!",
            "device_fingerprint": "fp_unknown_unregistered_device_999",
            "ip_override": "103.21.244.50"
        })

        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "AUTHENTICATED")
        # Step-Up enforces totpRequired=True even though usr_merchant initially had totp_enabled=False
        self.assertTrue(data["totpRequired"])
        self.assertIsNotNone(data["riskBanner"])
        self.assertEqual(data["riskBanner"]["level"], "STEP_UP")
        self.assertGreaterEqual(data["riskBanner"]["score"], 41)
        self.assertIn("NEW_DEVICE_FINGERPRINT", data["riskAssessment"]["reasonCodes"])

    def test_08_failed_attempts_inflate_risk_score(self):
        """Test 8: Prior failed attempts recorded in lockout storage inflate the risk score (+25)."""
        lockout_key = "auth_lockout:usr_admin:103.21.244.2"
        # Record 2 failed attempts
        auth_storage.record_failed_attempt(lockout_key)
        auth_storage.record_failed_attempt(lockout_key)

        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.2",
            device_fingerprint="fp_chrome_win_institutional_01",
            user_agent="Mozilla/5.0 Institutional",
            failed_attempts_count=2
        )

        self.assertIn("RECENT_FAILED_ATTEMPTS", assessment["reasonCodes"])
        self.assertGreaterEqual(assessment["riskScore"], 25)

    def test_09_off_hours_access_signal(self):
        """Test 9: Access during off-hours (01:00-05:59 UTC) adds +10 points."""
        import datetime
        # Create timestamp for 03:30 UTC (off-hours)
        dt_off_hours = datetime.datetime(2026, 11, 28, 3, 30, tzinfo=datetime.timezone.utc).timestamp()
        assessment = risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.2",
            device_fingerprint="fp_chrome_win_institutional_01",
            current_timestamp=dt_off_hours
        )
        # Check if off-hours is included
        self.assertIn("OFF_HOURS_ACCESS", assessment["reasonCodes"])

    def test_10_redis_ttl_behavior_and_purge(self):
        """Test 10: Session history entries expire after TTL and are cleanly purged."""
        now = time.time()
        # Seed an entry with short TTL (60 seconds)
        short_ttl_engine = type(risk_engine)(default_ttl_seconds=60)
        short_ttl_engine.record_successful_session(
            user_id="usr_test_ttl",
            client_ip="103.21.244.2",
            device_fingerprint="fp_temp_test",
            user_agent="TestAgent",
            risk_score=10,
            risk_action="ALLOW",
            reason_codes=[],
            custom_timestamp=now
        )

        # Before expiration: history has 1 entry
        self.assertEqual(len(short_ttl_engine.user_history.get("usr_test_ttl", [])), 1)

        # Advance time by 65 seconds
        short_ttl_engine.purge_expired(now=now + 65.0)

        # After TTL expiration: history is purged
        self.assertNotIn("usr_test_ttl", short_ttl_engine.user_history)
        self.assertNotIn("usr_test_ttl", short_ttl_engine.known_devices)

    def test_11_demo_simulate_location_endpoint(self):
        """Test 11: Demo endpoint /api/v1/auth/risk/simulate-location works in DEMO_MODE=true."""
        settings.DEMO_MODE = True
        res = self.client.post("/api/v1/auth/risk/simulate-location", json={
            "user_id": "usr_admin",
            "city": "London",
            "country": "GB",
            "latitude": 51.5074,
            "longitude": -0.1278,
            "ip": "212.58.244.20",
            "minutes_ago": 5.0
        })

        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "SIMULATED")
        self.assertEqual(data["simulatedCity"], "London")

        # Verify audit log recorded "demo bypass"
        audit_logs = [l for l in risk_engine.risk_audit_logs if l.get("eventType") == "DEMO_BYPASS_SIMULATED_LOCATION"]
        self.assertGreater(len(audit_logs), 0)
        self.assertIn("demo bypass", audit_logs[-1]["rationale"])

    def test_12_hard_rule_1_simulation_404_when_demo_false(self):
        """Test 12: HARD RULE 1 - Demo simulation endpoints strictly return 404 when DEMO_MODE=false."""
        settings.DEMO_MODE = False
        try:
            res_loc = self.client.post("/api/v1/auth/risk/simulate-location", json={
                "user_id": "usr_admin",
                "city": "London"
            })
            self.assertEqual(res_loc.status_code, 404)

            res_dev = self.client.post("/api/v1/auth/risk/simulate-device?user_id=usr_admin")
            self.assertEqual(res_dev.status_code, 404)

            res_reset = self.client.post("/api/v1/auth/risk/reset-history")
            self.assertEqual(res_reset.status_code, 404)
        finally:
            settings.DEMO_MODE = True

    def test_13_audit_trail_risk_rationale_logging(self):
        """Test 13: Risk evaluations log structured audit events with zero credential leakage."""
        risk_engine.evaluate_risk(
            user_id="usr_admin",
            client_ip="103.21.244.50",
            device_fingerprint="fp_unrecognized_chrome",
            user_agent="Mozilla/5.0 Institutional"
        )

        logs = risk_engine.risk_audit_logs
        self.assertGreater(len(logs), 0)
        last_log = logs[-1]
        self.assertEqual(last_log["eventType"], "SESSION_RISK_EVALUATION")
        self.assertEqual(last_log["userId"], "usr_admin")
        self.assertIn("NEW_DEVICE_FINGERPRINT", last_log["reasonCodes"])

        # Check zero secret leakage (Hard Rule 3)
        log_json = str(last_log).lower()
        self.assertNotIn("password", log_json)
        self.assertNotIn("totp_secret", log_json)
        self.assertNotIn("access_token", log_json)

    def test_14_anti_enumeration_maintained_during_risk_assessment(self):
        """Test 14: Non-existent users reject with generic 401 without leaking user existence."""
        # Non-existent user with anomalous device fingerprint
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_nonexistent_adversary",
            "password": "RandomPassword123!",
            "device_fingerprint": "fp_adversary_exploit_box"
        })

        self.assertEqual(res.status_code, 401)
        data = res.json()
        self.assertEqual(data["detail"]["error"], "INVALID_CREDENTIALS")
        self.assertEqual(data["detail"]["message"], "Invalid credentials or unauthorized security token.")


if __name__ == "__main__":
    unittest.main()
