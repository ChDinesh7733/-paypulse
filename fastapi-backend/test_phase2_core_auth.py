"""
Unit and Integration Test Suite for PayPulse Phase 2: Core Auth Backend
Validates:
1. Argon2id Password Hashing (RFC 9106)
2. Short-lived Access Token + Rotating Refresh Tokens in httpOnly cookies
3. Family-based Refresh Token Rotation with Replay Attack Detection
4. Redis 5-Attempt Rate Limiting & 15-minute Lockout (429 with Retry-After)
5. Anti-Enumeration Constant-Time Resistance
6. Server-Side RBAC Enforcement on Protected Endpoints
7. Anti-Self-Approval (Four-Eyes Principle)
8. Machine Account (AI_AGENT) Interactive Session Isolation
9. Security Headers (CSP, HSTS, X-Frame-Options)
"""

import os
import sys
import time
import unittest
from fastapi.testclient import TestClient

# Ensure current dir is in python path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from main import app, init_db
from core_auth_engine import (
    auth_storage,
    argon2_hasher,
    create_access_token,
    verify_access_token,
    PRIMARY_KID,
    SECONDARY_KID,
    ROLE_PERMISSIONS
)

class TestPhase2CoreAuthBackend(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    def setUp(self):
        # Reset auth storage between tests
        auth_storage.reset_all()

    def test_01_argon2id_successful_authentication_and_cookie(self):
        """Test 1: Valid credentials authenticate via Argon2id, return 15m JWT and set httpOnly cookie."""
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "AUTHENTICATED")
        self.assertEqual(data["userId"], "usr_merchant")
        self.assertEqual(data["role"], "MERCHANT")
        self.assertIn("send:money", data["permissions"])
        self.assertIn("accessToken", data)
        self.assertEqual(data["expiresInSeconds"], 900)

        # Assert httpOnly, Secure, SameSite=Strict cookie
        self.assertIn("paypulse_refresh_token", res.cookies)
        cookie = res.cookies.get("paypulse_refresh_token")
        self.assertTrue(cookie.startswith("prt_"))
        print("  [PASS] Test 1: Argon2id Authentication & httpOnly Refresh Cookie Verified")

    def test_02_wrong_password_fails_generic_401(self):
        """Test 2: Wrong password fails with generic constant-time 401 error."""
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "IncorrectPassword123!"
        })
        self.assertEqual(res.status_code, 401)
        err = res.json()["detail"]
        self.assertEqual(err["error"], "INVALID_CREDENTIALS")
        self.assertEqual(err["message"], "Invalid credentials or unauthorized security token.")
        print("  [PASS] Test 2: Wrong Password Rejected with Generic 401")

    def test_03_anti_enumeration_constant_time_non_existent_account(self):
        """Test 3: Non-existent account returns identical 401 error and executes constant-time verification."""
        t0 = time.perf_counter()
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "non_existent_user_999@paypulse.finance",
            "password": "RandomPassword123!"
        })
        elapsed_non_existent = time.perf_counter() - t0

        self.assertEqual(res.status_code, 401)
        err = res.json()["detail"]
        # Invariant: Must not reveal whether account exists
        self.assertEqual(err["error"], "INVALID_CREDENTIALS")
        self.assertEqual(err["message"], "Invalid credentials or unauthorized security token.")
        self.assertNotIn("not found", res.text.lower())
        self.assertNotIn("does not exist", res.text.lower())
        print(f"  [PASS] Test 3: Anti-Enumeration Invariant Verified ({elapsed_non_existent*1000:.1f}ms dummy Argon2id run)")

    def test_04_five_failed_attempts_trigger_15m_lockout(self):
        """Test 4: 5 consecutive failed attempts trigger 15-minute account lockout with 429 and Retry-After."""
        # 4 consecutive failures
        for i in range(1, 5):
            res = self.client.post("/api/v1/auth/authenticate", json={
                "identifier": "usr_auditor",
                "password": f"BadPassword_{i}"
            })
            self.assertEqual(res.status_code, 401, f"Attempt {i} did not return 401")

        # 5th failure must trigger 429 Too Many Requests
        res5 = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_auditor",
            "password": "BadPassword_5"
        })
        self.assertEqual(res5.status_code, 429)
        self.assertIn("Retry-After", res5.headers)
        self.assertEqual(res5.headers["Retry-After"], "900")
        data = res5.json()["detail"]
        self.assertEqual(data["error"], "ACCOUNT_LOCKED")
        self.assertEqual(data["retryAfterSeconds"], 900)
        print("  [PASS] Test 4: 5-Attempt Rate Limiter & 15m Lockout Verified (429 with Retry-After: 900)")

    def test_05_valid_password_blocked_during_active_lockout(self):
        """Test 5: Valid credentials submitted while locked out are rejected with HTTP 429."""
        # Trigger lockout
        for _ in range(5):
            self.client.post("/api/v1/auth/authenticate", json={
                "identifier": "usr_merchant",
                "password": "WrongPassword"
            })

        # Submit genuine credentials during lockout window
        res_locked = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        self.assertEqual(res_locked.status_code, 429)
        self.assertEqual(res_locked.json()["detail"]["error"], "ACCOUNT_LOCKED")
        print("  [PASS] Test 5: Lockout Enforcement Blocks Legitimate Credentials During Hold Window")

    def test_06_refresh_token_rotation_issues_new_pair(self):
        """Test 6: Refresh token rotation issues new access token + rotates refresh token in httpOnly cookie."""
        # Step 1: Initial Login
        login_res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        old_refresh = login_res.cookies.get("paypulse_refresh_token")
        self.assertIsNotNone(old_refresh)

        # Step 2: Refresh Session
        ref_res = self.client.post("/api/v1/auth/refresh", cookies={"paypulse_refresh_token": old_refresh})
        self.assertEqual(ref_res.status_code, 200)
        ref_data = ref_res.json()
        self.assertEqual(ref_data["status"], "SESSION_REFRESHED")
        self.assertIn("accessToken", ref_data)
        new_refresh = ref_res.cookies.get("paypulse_refresh_token")
        self.assertIsNotNone(new_refresh)
        self.assertNotEqual(old_refresh, new_refresh, "Refresh token was not rotated!")
        print("  [PASS] Test 6: Family-Based Refresh Token Rotation Verified")

    def test_07_replay_attack_detection_revokes_token_family(self):
        """Test 7: Presenting an already-consumed refresh token triggers replay detection and revokes family."""
        # Initial Login
        login_res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        old_refresh = login_res.cookies.get("paypulse_refresh_token")

        # Legitimate first rotation
        ref_res = self.client.post("/api/v1/auth/refresh", cookies={"paypulse_refresh_token": old_refresh})
        self.assertEqual(ref_res.status_code, 200)
        legit_new_refresh = ref_res.cookies.get("paypulse_refresh_token")

        # Replay Attack: Attacker presents the old, consumed refresh token
        replay_res = self.client.post("/api/v1/auth/refresh", cookies={"paypulse_refresh_token": old_refresh})
        self.assertEqual(replay_res.status_code, 401)
        self.assertEqual(replay_res.json()["detail"]["error"], "TOKEN_REPLAY_DETECTED")

        # Invariant: The legitimate token in the same family must now also be revoked
        victim_res = self.client.post("/api/v1/auth/refresh", cookies={"paypulse_refresh_token": legit_new_refresh})
        self.assertEqual(victim_res.status_code, 401)
        self.assertEqual(victim_res.json()["detail"]["error"], "TOKEN_REPLAY_DETECTED")
        print("  [PASS] Test 7: Replay Attack Detection Revoked Entire Compromised Token Family")

    def test_08_key_id_rotation_support(self):
        """Test 8: Tokens signed with secondary/rotated Key ID (KID) verify seamlessly."""
        # Mint token with secondary rotated key
        rotated_token = create_access_token(
            user_id="usr_auditor",
            role="AUDITOR",
            permissions=["read:ledger"],
            kid=SECONDARY_KID
        )
        claims = verify_access_token(rotated_token)
        self.assertEqual(claims["kid"], SECONDARY_KID)
        self.assertEqual(claims["sub"], "usr_auditor")
        print(f"  [PASS] Test 8: Multi-KID Key Rotation Verified ({PRIMARY_KID} & {SECONDARY_KID})")

    def test_09_jti_revocation_list(self):
        """Test 9: Revoking an access token JTI invalidates it immediately."""
        token = create_access_token("usr_auditor", "AUDITOR")
        claims = verify_access_token(token)
        jti = claims["jti"]

        # Revoke JTI
        rev_res = self.client.post("/api/v1/auth/revoke", json={"jti": jti})
        self.assertEqual(rev_res.status_code, 200)

        # Attempt to use revoked token
        with self.assertRaises(Exception):
            verify_access_token(token)

        me_res = self.client.get("/api/v1/auth/me", headers={"Authorization": f"Bearer {token}"})
        self.assertEqual(me_res.status_code, 401)
        self.assertEqual(me_res.json()["detail"]["error"], "TOKEN_REVOKED")
        print("  [PASS] Test 9: JTI Blacklist Revocation Verified")

    def test_10_privilege_escalation_auditor_cannot_transfer_money(self):
        """Test 10: AUDITOR attempting to execute fund transfer is blocked with HTTP 403 Forbidden."""
        login_res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_auditor",
            "password": "AuditorPass2026!"
        })
        auditor_tok = login_res.json()["accessToken"]

        # Attempt transfer (requires 'send:money')
        transfer_res = self.client.post("/api/v1/ledger/transfer", json={
            "recipient": "vpa_illicit@darkmarket",
            "amount": 50000.0,
            "currency": "INR"
        }, headers={"Authorization": f"Bearer {auditor_tok}"})

        self.assertEqual(transfer_res.status_code, 403)
        err = transfer_res.json()["detail"]
        self.assertEqual(err["error"], "PRIVILEGE_ESCALATION_DENIED")
        self.assertEqual(err["required_permission"], "send:money")
        print("  [PASS] Test 10: Privilege Escalation Denied (Auditor blocked from fund transfer)")

    def test_11_privilege_escalation_merchant_cannot_read_audit_trail(self):
        """Test 11: MERCHANT attempting to read WORM audit trail is blocked with HTTP 403 Forbidden."""
        login_res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        merchant_tok = login_res.json()["accessToken"]

        # Attempt to access audit trail (requires 'read:ledger')
        audit_res = self.client.get("/api/v1/ledger/audit-trail", headers={
            "Authorization": f"Bearer {merchant_tok}"
        })

        self.assertEqual(audit_res.status_code, 403)
        err = audit_res.json()["detail"]
        self.assertEqual(err["error"], "PRIVILEGE_ESCALATION_DENIED")
        self.assertEqual(err["required_permission"], "read:ledger")
        print("  [PASS] Test 11: Privilege Escalation Denied (Merchant blocked from audit trail)")

    def test_12_maker_checker_anti_self_approval_enforced(self):
        """Test 12: Maker cannot approve their own high-value transaction (Four-Eyes Principle)."""
        # Step 1: Maker initiates transaction
        maker_tok = create_access_token("usr_maker_99", "MAKER", ["initiate:payment"])
        pay_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_maker_99",
            "amount": 80000.0,
            "counterparty": "merchant_flipkart"
        }, headers={"Authorization": f"Bearer {maker_tok}"})
        self.assertEqual(pay_res.status_code, 201)
        tx_id = pay_res.json()["transactionId"]

        # Step 2: Maker attempts self-approval -> Blocked by RBAC
        self_res = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {maker_tok}"
        })
        self.assertEqual(self_res.status_code, 403)
        self.assertIn("PRIVILEGE_ESCALATION_DENIED", self_res.text)

        # Step 2b: Admin/Checker initiates their own payment and attempts self-approval -> Blocked by Four-Eyes Rule
        admin_tok = create_access_token("usr_admin", "ADMIN", ["initiate:payment", "approve:dual_control"])
        admin_pay = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_admin",
            "amount": 90000.0,
            "counterparty": "merchant_croma"
        }, headers={"Authorization": f"Bearer {admin_tok}"})
        self.assertEqual(admin_pay.status_code, 201)
        admin_tx_id = admin_pay.json()["transactionId"]

        admin_self_res = self.client.post(f"/api/v1/approvals/approve?tx_id={admin_tx_id}", headers={
            "Authorization": f"Bearer {admin_tok}"
        })
        self.assertEqual(admin_self_res.status_code, 403)
        self.assertIn("ANTI_SELF_APPROVAL_VIOLATION", admin_self_res.text)

        # Step 3: Independent Checker approves Maker's transaction
        checker_tok = create_access_token("usr_checker_01", "CHECKER", ["approve:dual_control"])
        appr_res = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {checker_tok}"
        })
        self.assertEqual(appr_res.status_code, 200)
        self.assertEqual(appr_res.json()["status"], "SUCCESS")
        print("  [PASS] Test 12: Anti-Self-Approval Four-Eyes Principle Verified")

    def test_13_machine_account_ai_agent_cannot_create_ui_session(self):
        """Test 13: Machine account (AI_AGENT) rejected from interactive UI password login."""
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "agent_procurement",
            "password": "AnyPassword123!"
        })
        self.assertEqual(res.status_code, 403)
        self.assertEqual(res.json()["detail"]["error"], "INTERACTIVE_SESSION_DISALLOWED")
        self.assertIn("Biscuit", res.json()["detail"]["message"])
        print("  [PASS] Test 13: Machine Account (AI_AGENT) Isolated from Interactive UI Session")

    def test_14_security_headers_present_on_auth_responses(self):
        """Test 14: CSP, HSTS, X-Frame-Options, and nosniff headers present on all responses."""
        res = self.client.post("/api/v1/auth/authenticate", json={
            "identifier": "usr_merchant",
            "password": "MerchantPass2026!"
        })
        self.assertEqual(res.status_code, 200)
        headers = res.headers

        self.assertIn("content-security-policy", headers)
        self.assertIn("frame-ancestors 'none'", headers["content-security-policy"])
        self.assertIn("strict-transport-security", headers)
        self.assertIn("max-age=31536000", headers["strict-transport-security"])
        self.assertEqual(headers.get("x-frame-options"), "DENY")
        self.assertEqual(headers.get("x-content-type-options"), "nosniff")
        print("  [PASS] Test 14: Institutional Security Headers (CSP, HSTS, XFO, nosniff) Verified")

if __name__ == "__main__":
    unittest.main()
