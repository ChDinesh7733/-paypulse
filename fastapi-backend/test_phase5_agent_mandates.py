"""
Unit and Integration Test Suite for PayPulse Phase 5: Demo Personas & AI Agent Mandates
========================================================================================
Validates:
1. Biscuit/Macaroon-style capability token minting with Datalog caveats
2. Valid execution within spending and merchant bounds
3. Scope enforcement: transactions exceeding spending cap are rejected (MANDATE_CAP_EXCEEDED)
4. Scope enforcement: disallowed merchant VPA is rejected (MERCHANT_DISALLOWED)
5. Scope enforcement: disallowed category is rejected (CATEGORY_DISALLOWED)
6. Expiry enforcement: expired tokens are rejected (MANDATE_EXPIRED)
7. Decentralized offline attenuation: holder appends stricter caveats without root key
8. Security invariant: attenuation can NEVER widen scope (monotonic non-widening guarantee)
9. Security invariant: attenuation cannot widen merchant allowlist
10. Cryptographic tampering detection (signature chain forgery rejection)
11. Instant Redis revocation: revoked revocation_id invalidates tokens across all gates
12. Demo personas (Merchant, Auditor, Maker/Admin) fast-access login in DEMO_MODE=true
13. AI Agent persona disallows interactive UI session and isolates machine tokens
14. HARD RULE 1: Demo login endpoint strictly returns HTTP 404 when DEMO_MODE=false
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
from core_auth_engine import auth_storage, verify_access_token
from agent_token_engine import (
    mandate_engine,
    AgentCapabilityToken,
    REVOKED_MANDATES,
    MANDATE_AUDIT_LOGS
)

class TestPhase5AgentMandatesAndPersonas(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    def setUp(self):
        auth_storage.reset_all()
        mandate_engine.reset_all()
        settings.DEMO_MODE = True

    def test_01_mint_capability_token_structure_and_signature(self):
        """Test 1: Mints attenuable Biscuit capability token with Datalog caveats and HMAC signature."""
        res = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0,
            allowed_categories=["cloud", "saas"],
            allowed_merchants=["vpa_aws@icici", "vpa_github@hdfc"],
            expiry_hours=24.0
        )

        self.assertEqual(res["status"], "MINTED")
        self.assertTrue(res["token"].startswith("biscuit_v2_"))
        self.assertTrue(len(res["signature"]) == 64) # 32-byte SHA256 hex
        self.assertEqual(res["maxSpendInr"], 5000.0)
        self.assertIn("vpa_aws@icici", res["allowedMerchants"])
        self.assertGreater(len(res["decodedCaveats"]), 3)

    def test_02_verify_valid_token_within_bounds(self):
        """Test 2: Token verification passes at API gate when terms satisfy all caveats."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0,
            allowed_categories=["cloud", "saas"],
            allowed_merchants=["vpa_aws@icici", "vpa_github@hdfc"]
        )

        # Within bounds: INR 3,500 to AWS for cloud
        is_valid, msg, meta = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=3500.0,
            recipient_vpa="vpa_aws@icici",
            category="cloud"
        )
        self.assertTrue(is_valid)
        self.assertIn("VERIFIED", msg)
        self.assertEqual(meta["effectiveMaxSpend"], 5000.0)

    def test_03_scope_enforcement_exceeds_max_spend(self):
        """Test 3: Request exceeding max spend ceiling fails verification."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0
        )

        # Exceeds cap: INR 6,500 > 5,000
        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=6500.0,
            recipient_vpa="vpa_aws@icici",
            category="cloud"
        )
        self.assertFalse(is_valid)
        self.assertIn("MANDATE_CAP_EXCEEDED", msg)
        self.assertIn("exceeds effective ceiling", msg)

    def test_04_scope_enforcement_disallowed_merchant(self):
        """Test 4: Request to unapproved recipient VPA is rejected."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            allowed_merchants=["vpa_aws@icici", "vpa_github@hdfc"]
        )

        # Unauthorized merchant
        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=1000.0,
            recipient_vpa="vpa_unauthorized_casino@axis",
            category="cloud"
        )
        self.assertFalse(is_valid)
        self.assertIn("MERCHANT_DISALLOWED", msg)

    def test_05_scope_enforcement_disallowed_category(self):
        """Test 5: Request with unapproved category is rejected."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            allowed_categories=["cloud", "saas"]
        )

        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=1000.0,
            recipient_vpa="vpa_aws@icici",
            category="gambling"
        )
        self.assertFalse(is_valid)
        self.assertIn("CATEGORY_DISALLOWED", msg)

    def test_06_expiry_enforcement(self):
        """Test 6: Expired capability token fails verification."""
        now = time.time()
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            expiry_hours=1.0
        )

        # Verify 2 hours in the future
        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=500.0,
            recipient_vpa="vpa_aws@icici",
            category="cloud",
            current_timestamp=now + 7200.0
        )
        self.assertFalse(is_valid)
        self.assertIn("MANDATE_EXPIRED", msg)

    def test_07_decentralized_offline_attenuation(self):
        """Test 7: Holder attenuates token to stricter spend ceiling without root key."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0
        )

        # Holder attenuates max spend to INR 2,000
        attenuated = mandate_engine.attenuate_token(
            token_str=minted["token"],
            stricter_max_spend=2000.0
        )

        self.assertEqual(attenuated["status"], "ATTENUATED")
        self.assertNotEqual(attenuated["token"], minted["token"])

        # Spend 1,500 passes under attenuated cap 2,000
        ok, _, meta = mandate_engine.verify_token(
            token_str=attenuated["token"],
            amount_inr=1500.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertTrue(ok)
        self.assertEqual(meta["effectiveMaxSpend"], 2000.0)

        # Spend 2,500 fails under attenuated cap 2,000 (even though original was 5,000)
        blocked, msg, _ = mandate_engine.verify_token(
            token_str=attenuated["token"],
            amount_inr=2500.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertFalse(blocked)
        self.assertIn("MANDATE_CAP_EXCEEDED", msg)

    def test_08_attenuation_cannot_widen_scope(self):
        """Test 8: SECURITY INVARIANT - Attenuation can NEVER widen spending cap."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0
        )

        # Attacker attempts to widen cap to INR 100,000
        attenuated = mandate_engine.attenuate_token(
            token_str=minted["token"],
            stricter_max_spend=100000.0
        )

        # Attempting to spend 6,000 must STILL be blocked because min(5000, 100000) = 5000
        is_valid, msg, meta = mandate_engine.verify_token(
            token_str=attenuated["token"],
            amount_inr=6000.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertFalse(is_valid)
        self.assertIn("MANDATE_CAP_EXCEEDED", msg)

    def test_09_attenuation_cannot_widen_merchant_allowlist(self):
        """Test 9: SECURITY INVARIANT - Attenuation cannot inject new unauthorized merchants."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            allowed_merchants=["vpa_aws@icici"]
        )

        # Attenuating with extra merchant fails because intersection with original excludes it
        attenuated = mandate_engine.attenuate_token(
            token_str=minted["token"],
            narrowed_merchants=["vpa_aws@icici", "vpa_rogue@bank"]
        )

        # Paying rogue merchant fails
        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=attenuated["token"],
            amount_inr=100.0,
            recipient_vpa="vpa_rogue@bank"
        )
        self.assertFalse(is_valid)
        self.assertIn("MERCHANT_DISALLOWED", msg)

    def test_10_signature_tampering_rejected(self):
        """Test 10: Modifying caveats or signature string results in signature forgery failure."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0
        )

        # Deserialize and tamper with raw caveat without valid HMAC
        token_obj = AgentCapabilityToken.deserialize(minted["token"])
        token_obj.caveats[1]["value"] = 999999.0 # Tamper with max_spend
        tampered_token = token_obj.serialize()

        is_valid, msg, _ = mandate_engine.verify_token(
            token_str=tampered_token,
            amount_inr=1000.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertFalse(is_valid)
        self.assertIn("SIGNATURE_FORGERY", msg)

    def test_11_redis_revocation_invalidates_token(self):
        """Test 11: Revoking a revocation ID invalidates all matching capability tokens."""
        minted = mandate_engine.mint_capability_token(
            user_id="usr_admin",
            agent_id="agent_trader_01",
            max_spend_inr=5000.0
        )

        # Verify before revocation -> Valid
        ok_before, _, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=1000.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertTrue(ok_before)

        # Revoke token
        rev_res = mandate_engine.revoke_token(minted["revocationId"])
        self.assertEqual(rev_res["status"], "REVOKED")

        # Verify after revocation -> Blocked
        ok_after, msg, _ = mandate_engine.verify_token(
            token_str=minted["token"],
            amount_inr=1000.0,
            recipient_vpa="vpa_aws@icici"
        )
        self.assertFalse(ok_after)
        self.assertIn("MANDATE_REVOKED", msg)

    def test_12_demo_login_personas_work_in_demo_mode(self):
        """Test 12: Demo personas (Merchant, Auditor, Maker/Admin) login cleanly in DEMO_MODE=true."""
        # Merchant Persona
        res_m = self.client.post("/api/v1/auth/demo-login", json={"persona": "merchant"})
        self.assertEqual(res_m.status_code, 200)
        data_m = res_m.json()
        self.assertEqual(data_m["role"], "MERCHANT")
        self.assertIn("paypulse_refresh_token", res_m.cookies)

        # Auditor Persona (Read-Only)
        res_a = self.client.post("/api/v1/auth/demo-login", json={"persona": "auditor"})
        self.assertEqual(res_a.status_code, 200)
        data_a = res_a.json()
        self.assertEqual(data_a["role"], "AUDITOR")
        self.assertIn("read:ledger", data_a["permissions"])
        self.assertNotIn("send:money", data_a["permissions"])

        # Maker/Admin Persona
        res_ad = self.client.post("/api/v1/auth/demo-login", json={"persona": "maker_admin"})
        self.assertEqual(res_ad.status_code, 200)
        data_ad = res_ad.json()
        self.assertIn("approve:dual_control", data_ad["permissions"])

    def test_13_ai_agent_persona_rejects_interactive_session(self):
        """Test 13: AI Agent persona disallows interactive UI session and returns token config."""
        res = self.client.post("/api/v1/auth/demo-login", json={"persona": "agent"})
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "AGENT_PERSONA_SELECTED")
        self.assertTrue(data["isMachineOnly"])
        # No session cookies issued
        self.assertNotIn("paypulse_refresh_token", res.cookies)

    def test_14_hard_rule_1_demo_login_404_when_demo_false(self):
        """Test 14: HARD RULE 1 - Demo login strictly returns HTTP 404 when DEMO_MODE=false."""
        settings.DEMO_MODE = False
        try:
            res = self.client.post("/api/v1/auth/demo-login", json={"persona": "merchant"})
            self.assertEqual(res.status_code, 404)
        finally:
            settings.DEMO_MODE = True


if __name__ == "__main__":
    unittest.main()
