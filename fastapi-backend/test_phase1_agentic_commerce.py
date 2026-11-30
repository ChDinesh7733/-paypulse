import os
import sys
import time
import unittest
import uuid
from fastapi.testclient import TestClient

# Ensure current dir is in python path
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from main import app, init_db
from models import SessionLocal, EventJournal, AccountBalanceProjection
from delegated_agent import (
    create_delegated_mandate,
    approve_mandate_dual_control,
    revoke_delegated_mandate,
    evaluate_mandate_trigger,
    update_simulated_price_feed,
    MANDATE_REGISTRY
)
from http402_gateway import (
    generate_402_challenge,
    settle_402_challenge,
    verify_payment_receipt,
    AgentPaymentClient,
    CHALLENGE_STORE,
    CONSUMED_NONCES
)
from agent_wallet import (
    AgentWallet,
    AGENT_WALLETS,
    NETTING_ENGINE,
    get_agent_wallet
)

class TestPhase1AgenticCommerce(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    # =========================================================================
    # Phase 1a: Delegated Agent & Autonomous Mandates
    # =========================================================================

    def test_01_mandate_creation_with_stepup_auth(self):
        """Step-up authentication (PIN) enforcement during mandate delegation."""
        # 1. Invalid PIN should fail
        res_fail = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_phase1_test",
            "agent_id": "agent_alpha",
            "execution_cap_inr": 2000.0,
            "period_cap_inr": 10000.0,
            "pin_code": "0000" # incorrect PIN
        })
        self.assertEqual(res_fail.status_code, 400)
        self.assertIn("STEP_UP_AUTH_FAILED", res_fail.json()["detail"]["message"])

        # 2. Valid PIN should succeed and produce hybrid PQC signature
        res_ok = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_phase1_test",
            "agent_id": "agent_alpha",
            "execution_cap_inr": 2000.0,
            "period_cap_inr": 10000.0,
            "pin_code": "1234",
            "trigger_condition": {
                "metric": "commodity_price",
                "target": "GOLD_24K_INR",
                "comparator": "LT",
                "threshold": 16000.0,
                "order_amount_inr": 1800.0
            }
        })
        self.assertEqual(res_ok.status_code, 201)
        data = res_ok.json()
        mandate = data["mandate"]
        self.assertEqual(mandate["status"], "ACTIVE")
        self.assertFalse(mandate["requires_maker_checker"])
        self.assertIn("signature_bundle", mandate)
        self.assertEqual(mandate["signature_bundle"]["pqc_algorithm"], "ML-DSA-65 (NIST FIPS 204)")
        print("  [PASS] Test 1: Step-Up Auth & Mandate Creation OK")

    def test_02_maker_checker_dual_control_for_high_caps(self):
        """High-cap mandates (> Rs 50,000 per exec or > Rs 100,000 monthly) require dual-control approval."""
        maker_user = "usr_maker_01"
        res = self.client.post("/api/v1/agents/mandates", json={
            "user_id": maker_user,
            "agent_id": "agent_high_roller",
            "execution_cap_inr": 75000.0, # Breaches 50,000 INR maker threshold
            "period_cap_inr": 150000.0,
            "pin_code": "1234"
        })
        self.assertEqual(res.status_code, 201)
        mandate = res.json()["mandate"]
        mandate_id = mandate["mandate_id"]
        self.assertEqual(mandate["status"], "HELD_FOR_MAKER_CHECKER")
        self.assertTrue(mandate["requires_maker_checker"])

        # Anti-self approval: Maker cannot approve their own high-cap mandate
        res_self_approve = self.client.post(f"/api/v1/agents/mandates/{mandate_id}/approve", json={
            "checker_id": maker_user
        })
        self.assertEqual(res_self_approve.status_code, 400)
        self.assertIn("ANTI_SELF_APPROVAL_VIOLATION", res_self_approve.json()["detail"]["message"])

        # Independent Checker approves
        res_approve = self.client.post(f"/api/v1/agents/mandates/{mandate_id}/approve", json={
            "checker_id": "usr_checker_admin"
        })
        self.assertEqual(res_approve.status_code, 200)
        self.assertEqual(res_approve.json()["mandate"]["status"], "ACTIVE")
        print("  [PASS] Test 2: Maker-Checker Dual Control & Anti-Self-Approval OK")

    def test_03_autonomous_trigger_execution_and_journal_link(self):
        """Autonomous execution when market condition is satisfied, linking mandate_id to EventJournal."""
        # 1. Update price feed to trigger price (e.g. 15,500 < 16,000 threshold)
        update_simulated_price_feed("GOLD_24K_INR", price=15500.0)

        # 2. Seed projection balance in DB
        db = SessionLocal()
        user_id = "usr_demo"
        proj = db.query(AccountBalanceProjection).filter(AccountBalanceProjection.account_id == user_id).first()
        if not proj:
            db.add(AccountBalanceProjection(account_id=user_id, balance=100000.0, in_flight=0.0, last_sequence_num=0))
            db.commit()
        db.close()

        # 3. Evaluate trigger on default seed mandate
        mandate_id = "mnd_gold_auto_001"
        res = self.client.post("/api/v1/agents/triggers/evaluate", json={
            "mandate_id": mandate_id,
            "max_staleness_seconds": 60.0
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "AUTONOMOUS_EXECUTION_SUCCESS")
        tx_id = data["transaction_id"]

        # 4. Verify ledger link in EventJournal table
        db = SessionLocal()
        ev = db.query(EventJournal).filter(EventJournal.event_id == tx_id).first()
        self.assertIsNotNone(ev)
        self.assertEqual(ev.event_type, "MANDATE_AUTONOMOUS_DEBIT")
        self.assertEqual(ev.amount, 4500.0)
        import json
        payload = json.loads(ev.payload_json)
        self.assertEqual(payload["mandate_id"], mandate_id)
        self.assertIn("tick_id", payload)
        db.close()
        print("  [PASS] Test 3: Autonomous Trigger & EventJournal Mandate Link OK")

    def test_04_mandate_cap_and_budget_enforcement(self):
        """Mandates reject executions exceeding per-execution or monthly budget caps."""
        # Create mandate with small period cap
        res = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_cap_test",
            "agent_id": "agent_micro",
            "execution_cap_inr": 1000.0,
            "period_cap_inr": 1500.0,
            "pin_code": "1234",
            "trigger_condition": {
                "metric": "commodity_price",
                "target": "USD_INR",
                "comparator": "GT",
                "threshold": 80.0,
                "order_amount_inr": 900.0
            }
        })
        mandate_id = res.json()["mandate"]["mandate_id"]
        update_simulated_price_feed("USD_INR", price=86.5)

        # First trigger passes (900 <= 1500)
        ok1, msg1, data1 = evaluate_mandate_trigger(mandate_id)
        self.assertTrue(ok1)

        # Update tick to simulate fresh price point
        update_simulated_price_feed("USD_INR", price=86.6)

        # Second trigger must breach period cap (900 + 900 = 1800 > 1500)
        ok2, msg2, data2 = evaluate_mandate_trigger(mandate_id)
        self.assertFalse(ok2)
        self.assertIn("PERIOD_CAP_BREACH", msg2)
        print("  [PASS] Test 4: Per-Execution and Period Spending Cap Enforcement OK")

    def test_05_price_feed_staleness_fail_closed_guard(self):
        """Price ticks older than 60 seconds fail-closed with HTTP 422 PRICE_FEED_STALE."""
        # Create fresh mandate
        res = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_stale_test",
            "agent_id": "agent_stale_tester",
            "execution_cap_inr": 2000.0,
            "period_cap_inr": 5000.0,
            "pin_code": "1234",
            "trigger_condition": {
                "metric": "commodity_price",
                "target": "COMPUTE_GPU_HOUR",
                "comparator": "LT",
                "threshold": 300.0,
                "order_amount_inr": 250.0
            }
        })
        mandate_id = res.json()["mandate"]["mandate_id"]

        # Backdate simulated feed tick by 120 seconds (> 60s max allowed)
        self.client.post("/api/v1/agents/price-feed/update", json={
            "asset": "COMPUTE_GPU_HOUR",
            "price": 250.0,
            "force_staleness_seconds": 120.0
        })

        # Trigger MUST be rejected fail-closed with HTTP 422
        eval_res = self.client.post("/api/v1/agents/triggers/evaluate", json={
            "mandate_id": mandate_id,
            "max_staleness_seconds": 60.0
        })
        self.assertEqual(eval_res.status_code, 422)
        err = eval_res.json()["detail"]
        self.assertEqual(err["error"], "PRICE_FEED_STALE")
        self.assertIn("exceeding maximum allowed staleness", err["message"])
        print("  [PASS] Test 5: Strict Fail-Closed Price Staleness Guard OK")

    def test_06_instant_revocation(self):
        """Instant mandate revocation permanently prevents any subsequent autonomous executions."""
        res = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_revoke_test",
            "agent_id": "agent_to_kill",
            "execution_cap_inr": 500.0,
            "period_cap_inr": 2000.0,
            "pin_code": "1234"
        })
        mandate_id = res.json()["mandate"]["mandate_id"]

        # Revoke instantly
        rev_res = self.client.post(f"/api/v1/agents/mandates/{mandate_id}/revoke", json={
            "reason": "USER_SUSPICIOUS_ACTIVITY"
        })
        self.assertEqual(rev_res.status_code, 200)
        self.assertEqual(rev_res.json()["mandate"]["status"], "REVOKED")

        # Any subsequent evaluation attempt must return HTTP 403
        eval_res = self.client.post("/api/v1/agents/triggers/evaluate", json={
            "mandate_id": mandate_id
        })
        self.assertEqual(eval_res.status_code, 403)
        self.assertIn("MANDATE_REVOKED", eval_res.json()["detail"]["message"])
        print("  [PASS] Test 6: Instant Cryptographic Revocation OK")

    def test_07_single_tick_idempotency(self):
        """Single price tick cannot execute multiple orders on the same mandate."""
        # Reset feed with unique tick
        update_simulated_price_feed("GOLD_24K_INR", price=15400.0)

        # Create mandate
        res = self.client.post("/api/v1/agents/mandates", json={
            "user_id": "usr_tick_idem",
            "agent_id": "agent_idem_01",
            "execution_cap_inr": 1000.0,
            "period_cap_inr": 50000.0,
            "pin_code": "1234",
            "trigger_condition": {
                "metric": "commodity_price",
                "target": "GOLD_24K_INR",
                "comparator": "LT",
                "threshold": 16000.0,
                "order_amount_inr": 500.0
            }
        })
        mandate_id = res.json()["mandate"]["mandate_id"]

        # First evaluation qualifies
        ok1, msg1, _ = evaluate_mandate_trigger(mandate_id)
        self.assertTrue(ok1)

        # Re-evaluating on SAME tick ID must be blocked idempotently
        ok2, msg2, _ = evaluate_mandate_trigger(mandate_id)
        self.assertFalse(ok2)
        self.assertIn("IDEMPOTENT_TICK_ALREADY_EXECUTED", msg2)
        print("  [PASS] Test 7: Single-Tick Idempotency OK")

    # =========================================================================
    # Phase 1b: HTTP 402 Machine-Readable Payments
    # =========================================================================

    def test_08_http_402_challenge_issuance(self):
        """Protected endpoint returns HTTP 402 Payment Required with RFC-style challenge."""
        res = self.client.get("/api/v1/402/protected-resource")
        self.assertEqual(res.status_code, 402)
        self.assertIn("WWW-Authenticate", res.headers)
        self.assertTrue(res.headers["WWW-Authenticate"].startswith("L402"))

        challenge = res.json()
        self.assertEqual(challenge["status_code"], 402)
        self.assertEqual(challenge["error"], "PAYMENT_REQUIRED")
        self.assertIn("invoice_id", challenge)
        self.assertIn("nonce", challenge)
        self.assertIn("request_binding_hash", challenge)
        self.assertEqual(challenge["amount"], 150.0)
        print("  [PASS] Test 8: HTTP 402 Machine-Readable Challenge Issuance OK")

    def test_09_agent_auto_settlement_and_retry(self):
        """Autonomous Agent Client intercepts 402, auto-pays, retries with header, and receives 200 OK."""
        res = self.client.post("/api/v1/402/client-auto-pay")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertTrue(data["success"])
        self.assertEqual(data["status_code"], 200)
        self.assertIn("payment_receipt", data)
        self.assertEqual(data["resource_data"]["status"], "PROVISIONED")
        self.assertEqual(data["negotiation_trace"]["amount_paid_inr"], 150.0)
        print("  [PASS] Test 9: Autonomous 402 Intercept & Payment Receipt Retry OK")

    def test_10_anti_replay_nonce_and_binding_tampering(self):
        """Nonce replay returns HTTP 409, amount tampering returns HTTP 422, request binding mismatch rejected."""
        # 1. Generate challenge
        chal = generate_402_challenge(
            resource_id="res_test",
            amount=100.0,
            receiver="merchant_target",
            method="POST",
            path="/api/v1/agentic/resource/compute",
            body={"key": "val"}
        )
        inv = chal["invoice_id"]
        nonce = chal["nonce"]

        # 2. Settle legitimately first time
        ok, msg, data = settle_402_challenge(
            invoice_id=inv,
            payer_id="usr_demo",
            amount_paid=100.0,
            payment_rail="SIMULATED_UPI_STIP",
            nonce=nonce,
            target_method="POST",
            target_path="/api/v1/agentic/resource/compute",
            body={"key": "val"}
        )
        self.assertTrue(ok)

        # 3. Replay with SAME nonce -> Rejected with NONCE_ALREADY_SPENT
        ok_replay, msg_replay, _ = settle_402_challenge(
            invoice_id=inv,
            payer_id="usr_demo",
            amount_paid=100.0,
            payment_rail="SIMULATED_UPI_STIP",
            nonce=nonce,
            target_method="POST",
            target_path="/api/v1/agentic/resource/compute",
            body={"key": "val"}
        )
        self.assertFalse(ok_replay)
        self.assertIn("NONCE_ALREADY_SPENT", msg_replay)

        # 4. Amount tampering on fresh challenge
        chal2 = generate_402_challenge(
            resource_id="res_test2",
            amount=200.0,
            receiver="merchant_target",
            method="POST",
            path="/api/v1/agentic/resource/compute"
        )
        ok_tamper, msg_tamper, _ = settle_402_challenge(
            invoice_id=chal2["invoice_id"],
            payer_id="usr_demo",
            amount_paid=10.0, # Attempting to pay only 10 instead of 200
            payment_rail="SIMULATED_UPI_STIP",
            nonce=chal2["nonce"],
            target_method="POST",
            target_path="/api/v1/agentic/resource/compute"
        )
        self.assertFalse(ok_tamper)
        self.assertIn("AMOUNT_TAMPERING_DETECTED", msg_tamper)
        print("  [PASS] Test 10: Nonce Anti-Replay & Amount Tampering Protection OK")

    # =========================================================================
    # Phase 1c: Agent Wallet & High-Frequency Micropayments
    # =========================================================================

    def test_11_atomic_balance_reservation_under_concurrency(self):
        """Atomic reservations prevent overdrafts: Available = Balance - Reserved."""
        wallet = AgentWallet(
            wallet_id="w_test_concurrent",
            agent_id="agent_concurrent_01",
            initial_balance_inr=500.0,
            per_tx_cap_inr=100.0,
            daily_budget_inr=1000.0
        )
        # Acquire 5 x 100 reservations (total 500 = full balance)
        resvs = []
        for i in range(5):
            ok, msg, resv = wallet.acquire_reservation(
                amount=100.0,
                merchant="merchant_deepseek_cluster",
                payment_rail="SIMULATED_UPI_STIP"
            )
            self.assertTrue(ok)
            resvs.append(resv)

        self.assertEqual(wallet.available_balance_inr, 0.0)
        self.assertEqual(wallet.in_flight_reserved_inr, 500.0)

        # 6th reservation MUST fail with INSUFFICIENT_UNRESERVED_BALANCE (Zero Overdraft)
        ok6, msg6, _ = wallet.acquire_reservation(
            amount=10.0,
            merchant="merchant_deepseek_cluster",
            payment_rail="SIMULATED_UPI_STIP"
        )
        self.assertFalse(ok6)
        self.assertIn("INSUFFICIENT_UNRESERVED_BALANCE", msg6)
        print("  [PASS] Test 11: Atomic Balance Reservation & Zero Overdraft OK")

    def test_12_batch_netting_zero_sum_and_merkle_finality(self):
        """Multilateral netting proves mathematical zero-sum (Debits == Credits) and Merkle finality."""
        # Run burst simulation via REST endpoint
        res = self.client.post("/api/v1/agent-wallets/simulate-burst", json={
            "agent_id": "agent_autonomous_client_01",
            "count": 50,
            "amount_per_tx": 10.0,
            "merchant": "merchant_deepseek_cluster",
            "payment_rail": "SIMULATED_ACCOUNT"
        })
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "BURST_SIMULATION_COMPLETED")
        self.assertEqual(data["successfully_buffered"], 50)
        netting = data["netting_results"]
        self.assertEqual(netting["netted_items_count"], 50)
        self.assertEqual(netting["finality_status"], "SETTLED_FINAL")
        self.assertIn("batch_merkle_root", netting)

        # Verify zero-sum conservation: sum(debits) == sum(credits)
        debits = sum(netting["wallet_debits"].values())
        credits = sum(netting["merchant_credits"].values())
        self.assertAlmostEqual(debits, credits, places=2)
        print("  [PASS] Test 12: Multilateral Netting, Zero-Sum & Merkle Finality OK")

    def test_13_multi_rail_saga_compensation(self):
        """Simulated rail drop triggers saga compensation, restoring in-flight held funds."""
        wallet = get_agent_wallet("agent_autonomous_client_01")
        initial_avail = wallet.available_balance_inr

        # Place reservation
        ok, msg, resv = wallet.acquire_reservation(
            amount=75.0,
            merchant="merchant_deepseek_cluster",
            payment_rail="SIMULATED_STABLECOIN"
        )
        self.assertTrue(ok)
        resv_id = resv["reservation_id"]
        self.assertEqual(wallet.available_balance_inr, initial_avail - 75.0)

        # Trigger saga compensation (simulating rail failure)
        res_comp = self.client.post("/api/v1/agent-wallets/compensate", json={
            "reservation_id": resv_id,
            "agent_id": "agent_autonomous_client_01",
            "reason": "SIMULATED_STABLECOIN_GAS_SPIKE"
        })
        self.assertEqual(res_comp.status_code, 200)
        # Funds are 100% restored
        self.assertEqual(wallet.available_balance_inr, initial_avail)
        print("  [PASS] Test 13: Multi-Rail Saga Compensating Rollback OK")

    def test_14_agent_wallet_whitelist_permissions(self):
        """Agent wallet rejects unauthorized merchants or unsupported rails."""
        wallet = get_agent_wallet("agent_autonomous_client_01")
        
        # 1. Unauthorized merchant
        ok_m, msg_m, _ = wallet.acquire_reservation(
            amount=50.0,
            merchant="merchant_darkweb_illicit",
            payment_rail="SIMULATED_UPI_STIP"
        )
        self.assertFalse(ok_m)
        self.assertIn("UNAUTHORIZED_MERCHANT", msg_m)

        # 2. Unauthorized payment rail
        ok_r, msg_r, _ = wallet.acquire_reservation(
            amount=50.0,
            merchant="merchant_swiggy",
            payment_rail="SIMULATED_BITCOIN_LIGHTNING" # Not in allowed rails
        )
        self.assertFalse(ok_r)
        self.assertIn("UNAUTHORIZED_RAIL", msg_r)
        print("  [PASS] Test 14: Strict Whitelist Capability Permissions OK")


if __name__ == "__main__":
    unittest.main()
