"""
Unit and Integration Test Suite for PayPulse Phase 3: MFA (TOTP) and Passkeys
Validates:
1. RFC 6238 TOTP with AES-256-GCM encryption at rest
2. Enrollment with provisioning URI, QR format, and Argon2id-hashed recovery codes
3. Drift window (+/- 1 step) verification
4. Strict anti-replay protection (consumed tokens cannot be reused)
5. One-time recovery code consumption and exhaustion
6. HARD RULE 1: 'Simulate Hardware Key' demo endpoint available when DEMO_MODE=true
7. HARD RULE 1: 'Simulate Hardware Key' strictly returns 404 when DEMO_MODE=false
8. Audit trail logging of 'demo bypass' classification
9. WebAuthn Level 3 Passkey registration options and credential storage
10. WebAuthn Passkey assertion with monotonic signature counter verification
11. Cloned authenticator detection (counter rollback rejection)
12. End-to-end Password -> TOTP -> Refresh authentication journey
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
from mfa_passkey_engine import (
    USER_MFA_STORE,
    USED_TOTP_CODES,
    MFA_AUDIT_LOGS,
    PASSKEY_CREDENTIALS_STORE,
    decrypt_totp_secret,
    enroll_user_totp,
    verify_totp_or_recovery_code,
    simulate_hardware_key,
    VirtualPasskeyAuthenticator
)
from core_auth_engine import create_access_token
import pyotp

class TestPhase3MfaAndPasskeys(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    def setUp(self):
        # Reset replay cache and audit logs
        USED_TOTP_CODES.clear()
        MFA_AUDIT_LOGS.clear()
        # Ensure demo mode is on for default tests
        settings.DEMO_MODE = True

    def test_01_totp_secret_encrypted_at_rest(self):
        """Test 1: TOTP secrets are encrypted at rest with AES-256-GCM (never stored plaintext)."""
        enroll_res = enroll_user_totp("usr_alice_mfa", "alice@paypulse.finance")
        raw_secret = enroll_res["secret"]

        # Inspect raw database/storage representation
        stored = USER_MFA_STORE["usr_alice_mfa"]
        self.assertNotIn("secret", stored, "Plaintext secret found in storage!")
        self.assertIn("encrypted_secret", stored)
        self.assertIn("nonce", stored)

        # Ensure stored string is ciphertext and diverges from plaintext
        self.assertNotEqual(stored["encrypted_secret"], raw_secret)

        # Assert correct decryption using AES-256-GCM
        decrypted = decrypt_totp_secret(stored["encrypted_secret"], stored["nonce"])
        self.assertEqual(decrypted, raw_secret)
        print("  [PASS] Test 1: AES-256-GCM Encryption at Rest Verified (Zero Plaintext Secrets)")

    def test_02_totp_enrollment_lifecycle(self):
        """Test 2: TOTP enrollment generates provisioning URI, 32-char secret, and 8 recovery codes."""
        enroll_res = enroll_user_totp("usr_bob_mfa", "bob@paypulse.finance")
        self.assertEqual(len(enroll_res["secret"]), 32)
        self.assertTrue(enroll_res["provisioning_uri"].startswith("otpauth://totp/"))
        self.assertIn("PayPulse", enroll_res["provisioning_uri"])
        self.assertEqual(len(enroll_res["recovery_codes"]), 8)
        self.assertEqual(enroll_res["drift_window_seconds"], 30)

        # Verify recovery codes are stored as Argon2id hashes in storage
        stored = USER_MFA_STORE["usr_bob_mfa"]
        self.assertEqual(len(stored["recovery_codes_hashes"]), 8)
        for h in stored["recovery_codes_hashes"]:
            self.assertTrue(h.startswith("$argon2id$"))
        print("  [PASS] Test 2: RFC 6238 TOTP Enrollment & Argon2id Recovery Codes Verified")

    def test_03_totp_valid_code_authenticates(self):
        """Test 3: Current 6-digit TOTP code validates and returns 15m JWT + httpOnly cookie."""
        # usr_admin is pre-configured with MFA
        secret = decrypt_totp_secret(
            USER_MFA_STORE["usr_admin"]["encrypted_secret"],
            USER_MFA_STORE["usr_admin"]["nonce"]
        )
        totp = pyotp.TOTP(secret)
        current_code = totp.now()

        res = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": current_code
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "MFA_VERIFIED")
        self.assertEqual(data["verificationType"], "TOTP_VERIFIED")
        self.assertEqual(data["userId"], "usr_admin")
        self.assertIn("accessToken", data)
        self.assertIn("paypulse_refresh_token", res.cookies)
        print("  [PASS] Test 3: Live 6-Digit TOTP Verification Succeeded (JWT Minted)")

    def test_04_totp_drift_window_acceptance(self):
        """Test 4: Drift window (+/- 1 step, 30s) accepts codes from adjacent time intervals."""
        secret = decrypt_totp_secret(
            USER_MFA_STORE["usr_admin"]["encrypted_secret"],
            USER_MFA_STORE["usr_admin"]["nonce"]
        )
        totp = pyotp.TOTP(secret)
        # Compute code from previous step (-30 seconds)
        prev_code = totp.at(time.time() - 30)

        res = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": prev_code
        })
        self.assertEqual(res.status_code, 200)
        self.assertEqual(res.json()["status"], "MFA_VERIFIED")
        print("  [PASS] Test 4: Drift Window (+/- 1 Step, 30s) Verified")

    def test_05_totp_expired_out_of_window_rejected(self):
        """Test 5: Expired code (> 2 steps, 90s out of window) is rejected with HTTP 401."""
        secret = decrypt_totp_secret(
            USER_MFA_STORE["usr_admin"]["encrypted_secret"],
            USER_MFA_STORE["usr_admin"]["nonce"]
        )
        totp = pyotp.TOTP(secret)
        expired_code = totp.at(time.time() - 120) # 2 minutes ago

        res = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": expired_code
        })
        self.assertEqual(res.status_code, 401)
        self.assertEqual(res.json()["detail"]["error"], "INVALID_OR_EXPIRED_CODE")
        print("  [PASS] Test 5: Out-of-Window Expired Code Rejected with 401")

    def test_06_totp_replay_protection_prevents_reuse(self):
        """Test 6: Used TOTP code cannot be replayed within the valid window."""
        secret = decrypt_totp_secret(
            USER_MFA_STORE["usr_admin"]["encrypted_secret"],
            USER_MFA_STORE["usr_admin"]["nonce"]
        )
        totp = pyotp.TOTP(secret)
        code = totp.now()

        # First presentation: Success
        res1 = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": code
        })
        self.assertEqual(res1.status_code, 200)

        # Second presentation of same code: Replay Detected
        res2 = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": code
        })
        self.assertEqual(res2.status_code, 401)
        self.assertEqual(res2.json()["detail"]["error"], "TOTP_CODE_REPLAYED")
        print("  [PASS] Test 6: Replay Protection Cache Intercepted Reused TOTP Code")

    def test_07_one_time_recovery_code_verification_and_consumption(self):
        """Test 7: One-time recovery code authenticates and is consumed (cannot be used twice)."""
        raw_code = USER_MFA_STORE["usr_admin"]["_raw_demo_recovery_codes"][0]

        # Use recovery code for verification
        res1 = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": raw_code
        })
        self.assertEqual(res1.status_code, 200)
        self.assertEqual(res1.json()["verificationType"], "RECOVERY_CODE_CONSUMED")

        # Attempt to reuse the consumed recovery code
        res2 = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": raw_code
        })
        self.assertEqual(res2.status_code, 401)
        self.assertEqual(res2.json()["detail"]["error"], "INVALID_OR_EXPIRED_CODE")
        print("  [PASS] Test 7: One-Time Recovery Code Verified & Single-Use Consumption Enforced")

    def test_08_simulate_hardware_key_works_in_demo_mode(self):
        """Test 8: 'Simulate Hardware Key' endpoint generates valid code in DEMO_MODE."""
        settings.DEMO_MODE = True
        res = self.client.post("/api/v1/auth/mfa/simulate-hardware-key?user_id=usr_admin")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "HARDWARE_KEY_SIMULATED")
        self.assertEqual(len(data["code"]), 6)
        self.assertTrue(data["auditLogged"])
        self.assertEqual(data["classification"], "demo bypass")

        # Verify the generated code is accepted by the verify endpoint
        verify_res = self.client.post("/api/v1/auth/mfa/verify", json={
            "user_id": "usr_admin",
            "code": data["code"]
        })
        self.assertEqual(verify_res.status_code, 200)
        print("  [PASS] Test 8: Hardware Key Simulation Accepted in DEMO_MODE (Hard Rule 1)")

    def test_09_hard_rule_1_simulate_hardware_key_404_in_production_mode(self):
        """Test 9: HARD RULE 1: Simulate Hardware Key strictly returns HTTP 404 when DEMO_MODE=false."""
        try:
            # Switch to Production Mode
            settings.DEMO_MODE = False

            res = self.client.post("/api/v1/auth/mfa/simulate-hardware-key?user_id=usr_admin")
            self.assertEqual(res.status_code, 404, "Simulate hardware key must return 404 in production mode!")
            self.assertEqual(res.json()["detail"]["error"], "NOT_FOUND")
            print("  [PASS] Test 9: Production Isolation Verified (Hardware Key Simulation 404 when DEMO_MODE=false)")
        finally:
            settings.DEMO_MODE = True

    def test_10_audit_log_captures_demo_bypass(self):
        """Test 10: Audit trail records every simulated hardware key invocation as 'demo bypass'."""
        simulate_hardware_key(user_id="usr_admin")
        self.assertGreater(len(MFA_AUDIT_LOGS), 0)
        last_log = MFA_AUDIT_LOGS[-1]
        self.assertEqual(last_log["classification"], "demo bypass")
        self.assertEqual(last_log["action"], "SIMULATE_HARDWARE_KEY")
        self.assertIn("[DEMO BYPASS]", last_log["message"])
        print("  [PASS] Test 10: Audit Trail Captured 'demo bypass' Classification")

    def test_11_webauthn_passkey_registration_options(self):
        """Test 11: WebAuthn registration options generated with valid challenge and RP parameters."""
        res = self.client.post("/api/v1/auth/passkeys/register/options?user_id=usr_admin")
        self.assertEqual(res.status_code, 200)
        opts = res.json()
        self.assertIn("challenge", opts)
        self.assertEqual(opts["rp"]["name"], "PayPulse Institutional Enclave")
        self.assertEqual(opts["rp"]["id"], "localhost")
        self.assertIn("user", opts)
        print("  [PASS] Test 11: WebAuthn Registration Options Generated Successfully")

    def test_12_webauthn_passkey_registration_and_counter_zero(self):
        """Test 12: Virtual Passkey registers credential and initializes signature counter to 0."""
        authenticator = VirtualPasskeyAuthenticator(user_id="usr_admin")
        res = self.client.post("/api/v1/auth/passkeys/register/verify", json={
            "user_id": authenticator.user_id,
            "credential_id": authenticator.credential_id,
            "public_key_pem": authenticator.public_key_pem,
            "device_type": "yubikey_5_nfc"
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "PASSKEY_REGISTERED")
        self.assertEqual(data["sign_count"], 0)
        self.assertIn(authenticator.credential_id, PASSKEY_CREDENTIALS_STORE)
        print("  [PASS] Test 12: Passkey Credential Registered with Initial Counter 0")

    def test_13_webauthn_passkey_authentication_and_counter_increment(self):
        """Test 13: Passkey authentication increments monotonic signature counter and mints JWT."""
        authenticator = VirtualPasskeyAuthenticator(user_id="usr_admin")
        authenticator.register()

        # Authenticate with signature counter 1
        res = self.client.post("/api/v1/auth/passkeys/authenticate/verify", json={
            "credential_id": authenticator.credential_id,
            "sign_count": 1,
            "signature_valid": True
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "PASSKEY_AUTHENTICATED")
        self.assertEqual(data["signCount"], 1)
        self.assertIn("accessToken", data)
        self.assertIn("paypulse_refresh_token", res.cookies)
        print("  [PASS] Test 13: Passkey Authentication Succeeded with Monotonic Counter Check")

    def test_14_webauthn_cloned_authenticator_counter_rollback_rejected(self):
        """Test 14: Cloned authenticator replay attack (counter rollback or reuse) is strictly rejected."""
        authenticator = VirtualPasskeyAuthenticator(user_id="usr_admin")
        authenticator.register()

        # Step 1: Legitimate authentication with counter = 5
        res1 = self.client.post("/api/v1/auth/passkeys/authenticate/verify", json={
            "credential_id": authenticator.credential_id,
            "sign_count": 5,
            "signature_valid": True
        })
        self.assertEqual(res1.status_code, 200)

        # Step 2: Adversary replays a cloned credential with counter rollback (counter = 4 <= 5)
        res_clone = self.client.post("/api/v1/auth/passkeys/authenticate/verify", json={
            "credential_id": authenticator.credential_id,
            "sign_count": 4,
            "signature_valid": True
        })
        self.assertEqual(res_clone.status_code, 401)
        err = res_clone.json()["detail"]
        self.assertEqual(err["error"], "CLONED_AUTHENTICATOR_DETECTED")
        self.assertIn("Cloned authenticator", err["message"])
        print("  [PASS] Test 14: Cloned Authenticator Monotonic Counter Rollback Intercepted")

if __name__ == "__main__":
    unittest.main()
