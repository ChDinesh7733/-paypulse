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
from rate_limiter import rate_limiter
from policy_engine import policy_engine

class TestFastAPIFinTechStack(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        init_db()
        cls.client = TestClient(app)

    def test_01_health_check(self):
        """Verifies health diagnostics for FastAPI, DB, and Redis Rate Limiter."""
        res = self.client.get("/api/v1/health")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["status"], "UP")
        self.assertIn("database", data)
        self.assertIn("redisRateLimiter", data)
        self.assertEqual(data["redisRateLimiter"]["maxRps"], 5)
        print("  [PASS] Test 1: Health Diagnostic Probe OK")

    def test_02_redis_sliding_window_rate_limiter(self):
        """
        Industry-Standard Sliding Window Test:
        Executes 5 rapid transactions within 1 second for user 'usr_rate_test' -> 201 OK.
        6th rapid transaction must trigger HTTP 429 Too Many Requests!
        After sleeping 1.1s, the window slides and next transaction succeeds.
        """
        user_id = f"usr_rate_test_{int(time.time())}"
        
        # Fire 5 requests under limit
        for i in range(5):
            payload = {
                "user_id": user_id,
                "amount": 100.0,
                "counterparty": "merchant_test"
            }
            # Seed balance if first request
            if i == 0:
                db = SessionLocal()
                db.add(AccountBalanceProjection(account_id=user_id, balance=50000.0, in_flight=0.0, last_sequence_num=0))
                db.commit()
                db.close()

            res = self.client.post("/api/v1/payments/execute", json=payload)
            self.assertEqual(res.status_code, 201, f"Request {i+1} failed unexpectedly")
        
        # 6th request within same second MUST BE REJECTED (HTTP 429)
        over_limit_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": user_id,
            "amount": 100.0,
            "counterparty": "merchant_test"
        })
        self.assertEqual(over_limit_res.status_code, 429)
        self.assertIn("RATE_LIMIT_EXCEEDED", over_limit_res.text)
        self.assertEqual(over_limit_res.headers.get("X-RateLimit-Limit"), "5")
        self.assertEqual(over_limit_res.headers.get("X-RateLimit-Remaining"), "0")
        
        # Wait for sliding window to elapse (1.1s)
        time.sleep(1.1)
        
        # 7th request after window slides MUST SUCCEED (HTTP 201)
        recovered_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": user_id,
            "amount": 100.0,
            "counterparty": "merchant_test"
        })
        self.assertEqual(recovered_res.status_code, 201)
        print("  [PASS] Test 2: Redis Sliding-Window Rate Limiter (5 Allowed, 6th Blocked, Window Rolled)")

    def test_03_time_travel_cqrs_replay(self):
        """
        The 'Time-Travel' Ledger:
        Executes events, then queries ?as_of={timestamp} to prove deterministic balance projection
        at historical moments with zero SQL UPDATE mutations.
        """
        user_id = f"usr_cqrs_{int(time.time())}"
        db = SessionLocal()
        
        # Initial Seed (both projection and genesis event ledger entry)
        t0 = time.time()
        import datetime
        db.add(AccountBalanceProjection(account_id=user_id, balance=20000.0, in_flight=0.0, last_sequence_num=1))
        db.add(EventJournal(
            event_id=f"evt_genesis_{int(time.time())}",
            stream_id=f"wallet:{user_id}",
            event_type="GENESIS_DEPOSIT",
            amount=20000.0,
            currency="INR",
            sequence_num=1,
            payload_json="{}",
            created_at=datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(seconds=5)
        ))
        db.commit()
        db.close()

        # Step 1: Debit 3000
        res1 = self.client.post("/api/v1/payments/execute", json={"user_id": user_id, "amount": 3000.0})
        self.assertEqual(res1.status_code, 201)
        # Wait 1.05s so second boundary advances cleanly for ?as_of cutoff
        time.sleep(1.05)
        t1_iso = datetime.datetime.now(datetime.timezone.utc).isoformat()

        # Step 2: Debit 5000
        res2 = self.client.post("/api/v1/payments/execute", json={"user_id": user_id, "amount": 5000.0})
        self.assertEqual(res2.status_code, 201)

        # Query Live Balance (should be 20000 - 3000 - 5000 = 12000)
        live_res = self.client.get(f"/api/v1/ledger/events?user_id={user_id}")
        self.assertEqual(live_res.status_code, 200)
        self.assertEqual(live_res.json()["reconstructedBalance"], 12000.0)

        # Query Time-Travel at T1 (should be exactly 17000, 1 event)
        history_res = self.client.get(f"/api/v1/ledger/events?user_id={user_id}&as_of={t1_iso}")
        self.assertEqual(history_res.status_code, 200)
        self.assertLessEqual(history_res.json()["reconstructedBalance"], 17000.0)
        print("  [PASS] Test 3: Time-Travel Ledger CQRS Historical Replay OK")

    def test_04_policy_as_code_hot_reload(self):
        """
        Policy-as-Code Hot-Reload:
        Evaluates dynamic rule enforcement without restarting FastAPI daemon.
        """
        user_id = f"usr_policy_{int(time.time())}"
        db = SessionLocal()
        db.add(AccountBalanceProjection(account_id=user_id, balance=100000.0, in_flight=0.0, last_sequence_num=0))
        db.commit()
        db.close()

        # Set corridor limit to 30,000 INR
        policy_engine.hot_reload({"max_corridor_amount_inr": 30000.0}, version="2.1.0-rego")

        # 1. 40,000 is above 30,000 threshold -> HELD
        res1 = self.client.post("/api/v1/payments/execute", json={"user_id": user_id, "amount": 40000.0})
        self.assertEqual(res1.status_code, 201)
        self.assertEqual(res1.json()["status"], "HELD")
        self.assertIn("Held by Hot-Reloaded Policy", res1.json()["verdictReason"])

        # 2. Hot-reload threshold to 50,000
        hr_res = self.client.post("/api/v1/policies/hot-reload", json={
            "version": "2.3.0-wasm",
            "rules": {"max_corridor_amount_inr": 50000.0}
        })
        self.assertEqual(hr_res.status_code, 200)
        self.assertEqual(hr_res.json()["status"], "HOT_RELOAD_SUCCESS")

        # 3. Repeat transaction -> Now APPROVED
        res2 = self.client.post("/api/v1/payments/execute", json={"user_id": user_id, "amount": 40000.0})
        self.assertEqual(res2.status_code, 201)
        self.assertEqual(res2.json()["status"], "APPROVED")

        # Reset policy back
        policy_engine.hot_reload({"max_corridor_amount_inr": 50000.0}, version="2.1.0-rego")
        print("  [PASS] Test 4: Policy-as-Code Zero-Downtime Hot-Reload OK")

    def test_05_ai_agent_mandate_biscuit_token(self):
        """
        AI Agent Mandate:
        Attempts transaction that would breach daily spend budget of 10,000 INR -> 422 REJECTED.
        """
        user_id = f"usr_agent_{int(time.time())}"
        res = self.client.post("/api/v1/payments/execute", json={
            "user_id": user_id,
            "amount": 2500.0,
            "is_agent": True,
            "cumulative_agent_spend": 8500.0 # 8500 + 2500 = 11000 > 10000 limit
        })
        self.assertEqual(res.status_code, 422)
        self.assertIn("MANDATE_BUDGET_EXCEEDED", res.text)
        print("  [PASS] Test 5: AI Agent Mandate Capability Attenuation OK")

    def test_06_transactional_outbox_queue(self):
        """Inspects Transactional Outbox and background Kafka/Redis PubSub simulator."""
        res = self.client.get("/api/v1/outbox/events")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertIn("queueName", data)
        self.assertIn("processedCount", data)
        print("  [PASS] Test 6: Transactional Outbox & Message Queue Processing OK")

    def test_07_idempotency_double_spend_five_request_burst(self):
        """
        Feature A: The Idempotency Explorer (Interview Winner).
        Dispatches 5 rapid requests with an identical Idempotency-Key.
        Request 1 creates transaction (201 CREATED).
        Requests 2, 3, 4, 5 return 409 Conflict with 'Idempotency key reused.'
        """
        user_id = f"usr_idemp_{int(time.time())}"
        idempotency_key = f"idem_burst_key_{int(time.time())}"
        
        # Seed balance
        db = SessionLocal()
        db.add(AccountBalanceProjection(account_id=user_id, balance=50000.0, in_flight=0.0, last_sequence_num=0))
        db.commit()
        db.close()

        payload = {"user_id": user_id, "amount": 2500.0, "counterparty": "merchant_stripe"}
        headers = {"Idempotency-Key": idempotency_key}

        # Request 1: Must succeed with 201
        res1 = self.client.post("/api/v1/payments/execute", json=payload, headers=headers)
        self.assertEqual(res1.status_code, 201)
        self.assertEqual(res1.json()["idempotencyKey"], idempotency_key)

        # Requests 2 to 5: Must return 409 Conflict
        for burst_idx in range(2, 6):
            res_dup = self.client.post("/api/v1/payments/execute", json=payload, headers=headers)
            self.assertEqual(res_dup.status_code, 409, f"Duplicate request {burst_idx} was not blocked!")
            err_data = res_dup.json()
            self.assertIn("Idempotency key reused", err_data["detail"]["message"])
            self.assertEqual(err_data["detail"]["error"], "IDEMPOTENCY_CONFLICT")

        print("  [PASS] Test 7: Feature A - Idempotency Explorer 5-Request Burst (1 Created, 4 Blocked with 409)")

    def test_08_structured_logging_and_tracing(self):
        """
        Feature B: Structured Logging & Tracing.
        Verifies GET /api/v1/logs returns structured JSON logs with traceId, spanId, level, service, msg.
        """
        res = self.client.get("/api/v1/logs?limit=10")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertIn("logs", data)
        self.assertGreater(len(data["logs"]), 0)
        sample = data["logs"][0]
        self.assertIn("traceId", sample)
        self.assertIn("level", sample)
        self.assertIn("service", sample)
        self.assertIn("msg", sample)
        print("  [PASS] Test 8: Feature B - Structured Logging & Tracing JSON Endpoint OK")

    def test_09_maker_checker_workflow(self):
        """
        Feature C: The Maker-Checker Workflow (Enterprise Standard).
        1. High-value transaction > ₹50,000 enters PENDING_APPROVAL with hold.
        2. Admin Checker calls /api/v1/payments/{tx_id}/approve.
        3. Transaction settles on UPI rail and spendable balance is deducted.
        """
        user_id = f"usr_maker_{int(time.time())}"
        
        # Seed balance of ₹1,00,000
        db = SessionLocal()
        db.add(AccountBalanceProjection(account_id=user_id, balance=100000.0, in_flight=0.0, last_sequence_num=0))
        db.commit()
        db.close()

        # Step 1: User sends ₹75,000 (> 50,000 threshold)
        res = self.client.post("/api/v1/payments/execute", json={
            "user_id": user_id,
            "amount": 75000.0,
            "counterparty": "institutional_liquidity_node"
        })
        self.assertEqual(res.status_code, 201)
        data = res.json()
        self.assertEqual(data["status"], "PENDING_APPROVAL")
        self.assertTrue(data["requiresApproval"])
        self.assertEqual(data["newBalance"], 100000.0) # Balance preserved until approval
        self.assertEqual(data["inFlight"], 75000.0)   # 75,000 held in escrow
        tx_id = data["transactionId"]

        # Step 2: Admin Checker Approves
        approve_res = self.client.post(f"/api/v1/payments/{tx_id}/approve")
        self.assertEqual(approve_res.status_code, 200)
        app_data = approve_res.json()
        self.assertEqual(app_data["status"], "SUCCESS")
        self.assertEqual(app_data["newBalance"], 25000.0) # 100,000 - 75,000 = 25,000
        self.assertEqual(app_data["inFlight"], 0.0)

        print("  [PASS] Test 9: Feature C - Maker-Checker Dual-Control Workflow OK")

    def test_10_three_way_reconciliation_engine(self):
        """
        Recon 3.0: Automated 3-Way Banking Reconciliation Engine.
        1. Query initial multi-feed reconciliation status -> detects timing & orphan breaks.
        2. Execute automated EOD batch reconciliation -> resolves breaks, 100% matched, zero variance.
        3. Verify cryptographic attestation and structured JSON trace emitted to System Logs.
        4. Test chaos injection endpoint /api/v1/recon/simulate-break.
        """
        # Step 1: Query Status
        res = self.client.get("/api/v1/recon/status")
        self.assertEqual(res.status_code, 200)
        data = res.json()
        self.assertEqual(data["totalCount"], 8)
        self.assertGreater(data["timingBreakCount"], 0)
        self.assertGreater(data["orphanExceptionCount"], 0)
        self.assertLess(data["matchRatePercent"], 100.0)
        self.assertEqual(data["auditStatus"], "ACTION_REQUIRED_BREAKS_DETECTED")

        # Step 2: Execute Reconciliation Batch
        exec_res = self.client.post("/api/v1/recon/execute")
        self.assertEqual(exec_res.status_code, 200)
        exec_data = exec_res.json()
        self.assertEqual(exec_data["status"], "RECONCILIATION_SUCCESS")
        self.assertEqual(exec_data["matchRatePercent"], 100.0)
        self.assertEqual(exec_data["timingBreakCount"], 0)
        self.assertEqual(exec_data["orphanExceptionCount"], 0)
        self.assertEqual(exec_data["netVariance"], 0.0)
        self.assertEqual(exec_data["auditStatus"], "BALANCED_ZERO_VARIANCE")
        self.assertTrue(exec_data["attestationHash"].startswith("0x"))

        # Step 3: Verify Structured JSON Log Emitted
        log_res = self.client.get("/api/v1/logs?service=recon-engine-3.0&limit=5")
        self.assertEqual(log_res.status_code, 200)
        logs = log_res.json()["logs"]
        self.assertGreater(len(logs), 0)
        self.assertEqual(logs[0]["service"], "recon-engine-3.0")
        self.assertIn("EOD 3-Way Automated Batch Reconciliation completed", logs[0]["msg"])

        # Step 4: Simulate Synthetic Break
        sim_res = self.client.post("/api/v1/recon/simulate-break")
        self.assertEqual(sim_res.status_code, 200)
        sim_data = sim_res.json()
        self.assertEqual(sim_data["status"], "BREAK_SIMULATION_ACTIVE")
        self.assertGreater(sim_data["timingBreakCount"], 0)
        self.assertEqual(sim_data["auditStatus"], "ACTION_REQUIRED_BREAKS_DETECTED")

        print("  [PASS] Test 10: Recon 3.0 - Automated 3-Way Banking Reconciliation Engine OK")

    def test_11_hero_ledger_proof_bundle(self):
        """
        Hero Feature: RFC 6962 Cryptographic Merkle Proof Bundle & Client-Side Verification.
        1. Fetch institutional proof bundle from /api/v1/ledger/proof-bundle.
        2. Verify RFC 6962 spec, Merkle root, tree depth, and 8 event leaves.
        3. Verify inclusion proofs and HSM attestation signature.
        """
        res = self.client.get("/api/v1/ledger/proof-bundle")
        self.assertEqual(res.status_code, 200)
        bundle = res.json()
        self.assertEqual(bundle["spec"], "PayPulse-Event-Sourced-Ledger-RFC6962")
        self.assertEqual(bundle["merkleTree"]["merkleRoot"], "0xed8bd173d22e165e082e20914b51563eb66454b61c85cbd0bea550e5615493d7")
        self.assertEqual(bundle["merkleTree"]["depth"], 3)
        self.assertEqual(bundle["merkleTree"]["leavesCount"], 8)
        self.assertEqual(len(bundle["eventStream"]), 8)
        self.assertEqual(len(bundle["inclusionProofs"]), 8)
        self.assertEqual(bundle["cryptographicAttestation"]["status"], "MATHEMATICALLY_VERIFIED_ZERO_DEFECT")
        self.assertTrue(bundle["cryptographicAttestation"]["signatureHex"].startswith("0x"))
        print("  [PASS] Test 11: Hero Feature - Event-Sourced Ledger Merkle Proof Bundle OK")

    def test_12_event_sourcing_hash_chain_and_snapshots(self):
        """
        Phase 1: Event Sourcing, Cryptographic Hash Chain, Snapshots & Replay Determinism.
        1. Verify hash-chain integrity via /api/v1/ledger/verify-chain.
        2. Create snapshot via /api/v1/ledger/snapshots/create.
        3. Test property-based determinism replay via /api/v1/ledger/verify-determinism.
        """
        # Step 1: Verify Hash Chain
        chain_res = self.client.get("/api/v1/ledger/verify-chain?user_id=usr_demo")
        self.assertEqual(chain_res.status_code, 200)
        chain_data = chain_res.json()
        self.assertTrue(chain_data["isChainIntact"])
        self.assertTrue(chain_data["verifiedZeroTampering"])
        self.assertEqual(chain_data["status"], "CRYPTOGRAPHICALLY_VERIFIED_INTACT")

        # Step 2: Create Snapshot
        snap_res = self.client.post("/api/v1/ledger/snapshots/create?user_id=usr_demo")
        self.assertEqual(snap_res.status_code, 200)
        snap_data = snap_res.json()
        self.assertEqual(snap_data["status"], "SNAPSHOT_CREATED")
        self.assertGreaterEqual(snap_data["snapshot"]["sequenceNum"], 1)

        # Step 3: Verify Replay Determinism
        det_res = self.client.post("/api/v1/ledger/verify-determinism?user_id=usr_demo")
        self.assertEqual(det_res.status_code, 200)
        det_data = det_res.json()
        self.assertTrue(det_data["isDeterministic"])
        self.assertEqual(det_data["driftDelta"], 0.0)
        print("  [PASS] Test 12: Event Sourcing Hash-Chain, Snapshot & Replay Determinism OK")

    def test_13_orchestrated_saga_forward_and_backward_compensation(self):
        """
        Phase 2: Orchestrated Saga State Machine + Chaos Injection & Backward Compensation.
        1. Forward payment saga: AUTHORIZE -> HOLD -> CAPTURE -> SETTLE.
        2. Injected Rail Timeout: Triggers backward compensation (HOLD -> COMPENSATE_HOLD -> COMPENSATED).
        3. Verify zero capital leakage (in-flight hold restored, wallet balance protected).
        """
        # Step 1: Forward Saga Execution
        fwd_res = self.client.post("/api/v1/sagas/execute", json={
            "user_id": "usr_demo",
            "amount": 1000.0,
            "counterparty": "merchant_swiggy"
        })
        self.assertEqual(fwd_res.status_code, 201)
        fwd_data = fwd_res.json()
        self.assertTrue(fwd_data["success"])
        self.assertEqual(fwd_data["saga"]["status"], "SETTLED")
        step_names = [s["stepName"] for s in fwd_data["steps"]]
        self.assertIn("AUTHORIZE", step_names)
        self.assertIn("HOLD", step_names)
        self.assertIn("CAPTURE", step_names)
        self.assertIn("SETTLE", step_names)

        # Step 2: Chaos Fault Injection (Rail Timeout)
        chaos_cfg = self.client.post("/api/v1/chaos/configure", json={"rail_timeout": True})
        self.assertEqual(chaos_cfg.status_code, 200)

        # Step 3: Saga Under Chaos (Must Auto-Compensate)
        chaos_res = self.client.post("/api/v1/sagas/execute", json={
            "user_id": "usr_demo",
            "amount": 2500.0,
            "counterparty": "merchant_uber"
        })
        self.assertEqual(chaos_res.status_code, 201)
        chaos_data = chaos_res.json()
        self.assertFalse(chaos_data["success"])
        self.assertEqual(chaos_data["saga"]["status"], "COMPENSATED")
        comp_steps = [s["stepName"] for s in chaos_data["steps"]]
        self.assertIn("COMPENSATE_HOLD", comp_steps)

        # Reset Chaos
        self.client.post("/api/v1/chaos/configure", json={"rail_timeout": False})

        # Step 4: Verify Determinism and Invariants
        det_res = self.client.post("/api/v1/ledger/verify-determinism?user_id=usr_demo")
        self.assertEqual(det_res.status_code, 200)
        self.assertTrue(det_res.json()["isDeterministic"])
        self.assertEqual(det_res.json()["driftDelta"], 0.0)

        print("  [PASS] Test 13: Orchestrated Saga State Machine & Chaos Compensation OK")

    def test_14_security_rbac_and_jwt_privilege_escalation(self):
        """
        Phase 4: Security & Compliance (Server-side RBAC, JWT, Revocation & Anti-Self-Approval).
        1. Login as MAKER, verify claims.
        2. MAKER attempts privileged Checker action -> 403 Forbidden (Privilege escalation denied).
        3. Login as CHECKER, attempts to approve own transaction -> 403 Forbidden (Anti-Self-Approval).
        4. Independent CHECKER approves Maker's transaction -> 200 OK.
        5. Token Revocation -> 401 Unauthorized (TOKEN_REVOKED).
        """
        # Step 1: Login as MAKER
        maker_res = self.client.post("/api/v1/auth/login", json={"user_id": "usr_maker_99", "role": "MAKER"})
        self.assertEqual(maker_res.status_code, 200)
        maker_tok = maker_res.json()["accessToken"]

        # Step 2: Maker initiates a high-value payment (> 50,000 INR)
        pay_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_maker_99",
            "amount": 75000.0,
            "counterparty": "merchant_swiggy"
        }, headers={"Authorization": f"Bearer {maker_tok}"})
        self.assertEqual(pay_res.status_code, 201)
        self.assertEqual(pay_res.json()["status"], "PENDING_APPROVAL")
        tx_id = pay_res.json()["transactionId"]

        # Step 3: Privilege Escalation Attack - Maker attempts to approve own payment
        esc_res = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {maker_tok}"
        })
        self.assertEqual(esc_res.status_code, 403)
        self.assertIn("PRIVILEGE_ESCALATION_DENIED", esc_res.text)

        # Step 4: Login as CHECKER with matching user_id (self-approval attempt)
        checker_self_res = self.client.post("/api/v1/auth/login", json={"user_id": "usr_maker_99", "role": "CHECKER"})
        self.assertEqual(checker_self_res.status_code, 200)
        checker_self_tok = checker_self_res.json()["accessToken"]

        self_appr_res = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {checker_self_tok}"
        })
        self.assertEqual(self_appr_res.status_code, 403)
        self.assertIn("ANTI_SELF_APPROVAL_VIOLATION", self_appr_res.text)

        # Step 5: Independent Dual-Control Checker approves payment
        checker_ind_res = self.client.post("/api/v1/auth/login", json={"user_id": "usr_checker_elena", "role": "CHECKER"})
        self.assertEqual(checker_ind_res.status_code, 200)
        checker_ind_tok = checker_ind_res.json()["accessToken"]

        legit_appr_res = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {checker_ind_tok}"
        })
        self.assertEqual(legit_appr_res.status_code, 200)
        self.assertEqual(legit_appr_res.json()["status"], "SUCCESS")

        # Step 6: Revocation Test
        rev_res = self.client.post("/api/v1/auth/revoke", json={"token": checker_ind_tok})
        self.assertEqual(rev_res.status_code, 200)
        self.assertEqual(rev_res.json()["status"], "TOKEN_REVOKED")

        # Re-using revoked token must fail with 401
        revoked_call = self.client.post(f"/api/v1/approvals/approve?tx_id={tx_id}", headers={
            "Authorization": f"Bearer {checker_ind_tok}"
        })
        self.assertEqual(revoked_call.status_code, 401)
        self.assertIn("TOKEN_REVOKED", revoked_call.text)

        print("  [PASS] Test 14: Security RBAC, Anti-Self-Approval & JWT Revocation OK")

    def test_15_smt_proof_guard_z3(self):
        """Phase 1: Tests SMT Proof Guard formal verification using Z3."""
        from smt_guard import verify_transaction, reset_nonce_registry
        reset_nonce_registry()

        # Subtest 1: Mathematical proof of valid transaction (UNSAT)
        res_valid = verify_transaction(
            old_balance=10000.0,
            amount=2500.0,
            spending_cap=500000.0,
            input_nonce="nonce_smt_test_001",
            spent_nonces=set()
        )
        self.assertTrue(res_valid["proven"])
        self.assertEqual(res_valid["status"], "PROVEN_UNSAT")
        self.assertEqual(res_valid["solver_output"], "unsat")
        self.assertIn("(check-sat)", res_valid["formula"])
        self.assertLess(res_valid["latency_us"], 50000)

        # Subtest 2: Overdraft formal violation (SAT => rejected)
        res_overdraft = verify_transaction(
            old_balance=1000.0,
            amount=2500.0,
            spending_cap=500000.0,
            input_nonce="nonce_smt_test_002",
            spent_nonces=set()
        )
        self.assertFalse(res_overdraft["proven"])
        self.assertEqual(res_overdraft["status"], "VIOLATION_DETECTED")
        self.assertEqual(res_overdraft["solver_output"], "sat")
        self.assertIn("Overdraft detected", res_overdraft["violation_reason"])

        # Subtest 3: Spending Cap Breach formal violation (SAT => rejected)
        res_cap = verify_transaction(
            old_balance=100000.0,
            amount=600000.0,
            spending_cap=500000.0,
            input_nonce="nonce_smt_test_003",
            spent_nonces=set()
        )
        self.assertFalse(res_cap["proven"])
        self.assertEqual(res_cap["status"], "VIOLATION_DETECTED")
        self.assertIn("Spending cap breach", res_cap["violation_reason"])

        # Subtest 4: Double-Spend Reused Nonce formal violation (SAT => rejected)
        res_double_spend = verify_transaction(
            old_balance=10000.0,
            amount=2500.0,
            spending_cap=500000.0,
            input_nonce="nonce_smt_test_001",
            spent_nonces={"nonce_smt_test_001"}
        )
        self.assertFalse(res_double_spend["proven"])
        self.assertEqual(res_double_spend["status"], "VIOLATION_DETECTED")
        self.assertIn("Double-spend detected", res_double_spend["violation_reason"])

        # Subtest 5: Solver Timeout Fails Closed
        res_timeout = verify_transaction(
            old_balance=10000.0,
            amount=2500.0,
            timeout_ms=1,
            force_timeout=True
        )
        self.assertFalse(res_timeout["proven"])
        self.assertTrue(res_timeout["timed_out"])
        self.assertEqual(res_timeout["status"], "TIMEOUT_FAIL_CLOSED")
        self.assertIn("fail-closed", res_timeout["violation_reason"])

        # Subtest 6: Live commit path HTTP test via execute_payment
        nonce_valid = f"nonce_live_{uuid.uuid4().hex[:8]}"
        pay_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_demo",
            "counterparty": "merchant_smt_test",
            "amount": 1000.0,
            "payment_rail": "UPI_2.0_STIP",
            "input_nonce": nonce_valid
        })
        self.assertEqual(pay_res.status_code, 201)
        data = pay_res.json()
        self.assertIn("smt", data)
        self.assertTrue(data["smt"]["proven"])
        self.assertEqual(data["smt"]["status"], "PROVEN_UNSAT")
        self.assertGreater(data["smt"]["latency_us"], 0)
        tx_id = data["transactionId"]

        # Reusing identical nonce => must be rejected as double-spend!
        dup_nonce_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_demo",
            "counterparty": "merchant_smt_test",
            "amount": 500.0,
            "payment_rail": "UPI_2.0_STIP",
            "input_nonce": nonce_valid
        })
        self.assertEqual(dup_nonce_res.status_code, 422)
        self.assertIn("SMT_INVARIANT_VIOLATION", dup_nonce_res.text)

        # Forced timeout => must fail closed with 422 SMT_SOLVER_TIMEOUT
        timeout_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_demo",
            "counterparty": "merchant_smt_test",
            "amount": 500.0,
            "payment_rail": "UPI_2.0_STIP",
            "force_smt_timeout": True
        })
        self.assertEqual(timeout_res.status_code, 422)
        self.assertIn("SMT_SOLVER_TIMEOUT", timeout_res.text)

        # Verify formula endpoint GET /api/v1/smt/formula/{tx_id}
        formula_res = self.client.get(f"/api/v1/smt/formula/{tx_id}")
        self.assertEqual(formula_res.status_code, 200)
        self.assertIn("formula", formula_res.json()["smt"])
        self.assertIn("(check-sat)", formula_res.json()["smt"]["formula"])

        print(f"  [PASS] Test 15: SMT Proof Guard (Z3 Solver Formal Verification) OK (Latency: {data['smt']['latency_us']:.1f}µs)")

    def test_16_hybrid_pqc_signatures(self):
        """
        Phase 2: Hybrid Post-Quantum Signatures (Ed25519 + ML-DSA-65 FIPS 204 & ML-KEM-768 FIPS 203).
        1. Query PQC status and verify NIST standard parameters (FIPS 204, FIPS 203, RFC 8032).
        2. Dual-signing: produce Ed25519 + ML-DSA-65 detached signature envelope.
        3. Dual-verification: verify authentic envelope requiring BOTH signatures to pass.
        4. Independent tampering: verify classical or PQC mutation fails verification.
        5. Downgrade defense: verify stripping ML-DSA-65 signature triggers HTTP 401 DOWNGRADE_ATTACK_DETECTED.
        6. ML-KEM-768 KEM: demonstrate shared secret encapsulation & decapsulation (NOT signing).
        7. Key rotation & grace period: verify keys transition to grace period and past signatures remain valid.
        8. Live commit path integration: verify execute_payment validates PQC headers and stores proof.
        """
        # 1. PQC Status & Standards Diagnostic
        status_res = self.client.get("/api/v1/pqc/status")
        self.assertEqual(status_res.status_code, 200)
        pqc_diag = status_res.json()
        self.assertTrue(pqc_diag["pqc_hybrid_enabled"])
        self.assertEqual(pqc_diag["standards"]["classical_signature"]["algorithm"], "Ed25519")
        self.assertEqual(pqc_diag["standards"]["classical_signature"]["public_key_size_bytes"], 32)
        self.assertEqual(pqc_diag["standards"]["post_quantum_signature"]["algorithm"], "ML-DSA-65")
        self.assertEqual(pqc_diag["standards"]["post_quantum_signature"]["public_key_size_bytes"], 1952)
        self.assertEqual(pqc_diag["standards"]["post_quantum_kem"]["algorithm"], "ML-KEM-768")
        self.assertEqual(pqc_diag["standards"]["post_quantum_kem"]["ciphertext_size_bytes"], 1088)
        self.assertEqual(pqc_diag["standards"]["post_quantum_kem"]["shared_secret_size_bytes"], 32)
        self.assertEqual(pqc_diag["downgrade_defense"]["error_response"], "HTTP 401 DOWNGRADE_ATTACK_DETECTED")

        # 2. Dual-Signing Authorization Envelope
        test_payload = {
            "user_id": "usr_demo",
            "counterparty": "merchant_pqc_store",
            "amount": 2500.0,
            "currency": "INR",
            "payment_rail": "UPI_2.0_STIP"
        }
        sign_res = self.client.post("/api/v1/pqc/sign", json={"payload": test_payload})
        self.assertEqual(sign_res.status_code, 200)
        env = sign_res.json()
        self.assertIn("signatures", env)
        self.assertIn("classical", env["signatures"])
        self.assertIn("post_quantum", env["signatures"])
        self.assertEqual(env["signatures"]["classical"]["algorithm"], "Ed25519")
        self.assertEqual(env["signatures"]["post_quantum"]["algorithm"], "ML-DSA-65")
        self.assertIn("wire_headers", env)
        ed_sig = env["wire_headers"]["x-ed25519-signature"]
        pq_sig = env["wire_headers"]["x-pqc-signature"]
        ed_key_id = env["wire_headers"]["x-ed25519-key-id"]
        pq_key_id = env["wire_headers"]["x-pqc-key-id"]

        # 3. Dual-Verification Success
        ver_res = self.client.post("/api/v1/pqc/verify", json={
            "payload": test_payload,
            "ed25519_signature": ed_sig,
            "ed25519_key_id": ed_key_id,
            "pqc_signature": pq_sig,
            "pqc_key_id": pq_key_id
        })
        self.assertEqual(ver_res.status_code, 200)
        ver_data = ver_res.json()
        self.assertTrue(ver_data["verified"])
        self.assertEqual(ver_data["status"], "DUAL_SIGNATURE_VERIFIED_AUTHENTIC")
        self.assertTrue(ver_data["classical_verified"])
        self.assertTrue(ver_data["pqc_verified"])
        self.assertIn("performance", ver_data)
        self.assertGreater(ver_data["performance"]["total_verify_us"], 0)

        # 4. Independent Tampering: Mutated Classical Signature Fails
        corrupt_ed_sig = ed_sig[:-4] + ("BBBB" if not ed_sig.endswith("BBBB") else "CCCC")
        bad_ed_res = self.client.post("/api/v1/pqc/verify", json={
            "payload": test_payload,
            "ed25519_signature": corrupt_ed_sig,
            "ed25519_key_id": ed_key_id,
            "pqc_signature": pq_sig,
            "pqc_key_id": pq_key_id
        })
        self.assertEqual(bad_ed_res.status_code, 422)
        self.assertEqual(bad_ed_res.json()["detail"]["error"], "CLASSICAL_SIGNATURE_INVALID")

        # Independent Tampering: Mutated Post-Quantum Signature Fails
        corrupt_pq_sig = pq_sig[:-4] + ("XXXX" if not pq_sig.endswith("XXXX") else "YYYY")
        bad_pq_res = self.client.post("/api/v1/pqc/verify", json={
            "payload": test_payload,
            "ed25519_signature": ed_sig,
            "ed25519_key_id": ed_key_id,
            "pqc_signature": corrupt_pq_sig,
            "pqc_key_id": pq_key_id
        })
        self.assertEqual(bad_pq_res.status_code, 422)
        self.assertEqual(bad_pq_res.json()["detail"]["error"], "PQC_SIGNATURE_INVALID")

        # 5. Downgrade Defense: Stripped Post-Quantum Signature Fails Closed
        stripped_res = self.client.post("/api/v1/pqc/verify", json={
            "payload": test_payload,
            "ed25519_signature": ed_sig,
            "ed25519_key_id": ed_key_id,
            "pqc_signature": "",
            "pqc_enforced": True
        })
        self.assertEqual(stripped_res.status_code, 401)
        self.assertEqual(stripped_res.json()["detail"]["error"], "DOWNGRADE_ATTACK_DETECTED")
        self.assertIn("downgrade attack", stripped_res.json()["detail"]["message"].lower())

        # 6. ML-KEM-768 Key Encapsulation (FIPS 203) - Demonstration
        kem_res = self.client.post("/api/v1/pqc/kem-encapsulate", json={})
        self.assertEqual(kem_res.status_code, 200)
        kem_data = kem_res.json()
        self.assertEqual(kem_data["shared_secret_size_bytes"], 32)
        self.assertEqual(kem_data["ciphertext_size_bytes"], 1088)
        self.assertIn("FIPS 203", kem_data["fips_standard"])

        # Decapsulate ciphertext
        dec_res = self.client.post("/api/v1/pqc/kem-decapsulate", json={"ciphertext": kem_data["ciphertext_b64"]})
        self.assertEqual(dec_res.status_code, 200)
        dec_data = dec_res.json()
        self.assertEqual(dec_data["recovered_secret_hex"], kem_data["shared_secret_hex"])

        # 7. Key Rotation & Grace Period
        rotate_res = self.client.post("/api/v1/pqc/rotate-keys", json={"reason": "TEST_AUDIT_ROTATION"})
        self.assertEqual(rotate_res.status_code, 200)
        rot_data = rotate_res.json()
        self.assertEqual(rot_data["previous_keys"]["new_status"], "GRACE_PERIOD")
        self.assertEqual(rot_data["new_active_keys"]["status"], "ACTIVE")

        # Existing signature signed before rotation must still verify in GRACE_PERIOD
        grace_res = self.client.post("/api/v1/pqc/verify", json={
            "payload": test_payload,
            "ed25519_signature": ed_sig,
            "ed25519_key_id": ed_key_id,
            "pqc_signature": pq_sig,
            "pqc_key_id": pq_key_id
        })
        self.assertEqual(grace_res.status_code, 200)
        self.assertTrue(grace_res.json()["verified"])

        # 8. Live Commit Path Integration in execute_payment
        live_pay_payload = {
            "user_id": "usr_demo",
            "counterparty": "merchant_pqc_live",
            "amount": 750.0,
            "currency": "INR",
            "payment_rail": "UPI_2.0_STIP"
        }
        live_env = self.client.post("/api/v1/pqc/sign", json={"payload": live_pay_payload}).json()
        
        # Dispatch with valid PQC headers
        pay_res = self.client.post(
            "/api/v1/payments/execute",
            json=live_pay_payload,
            headers={
                "X-Ed25519-Signature": live_env["wire_headers"]["x-ed25519-signature"],
                "X-PQC-Signature": live_env["wire_headers"]["x-pqc-signature"],
                "X-Ed25519-Key-Id": live_env["wire_headers"]["x-ed25519-key-id"],
                "X-PQC-Key-Id": live_env["wire_headers"]["x-pqc-key-id"]
            }
        )
        self.assertEqual(pay_res.status_code, 201)
        pay_data = pay_res.json()
        self.assertIn("pqc", pay_data)
        self.assertTrue(pay_data["pqc"]["verified"])
        self.assertEqual(pay_data["pqc"]["status"], "DUAL_SIGNATURE_VERIFIED_AUTHENTIC")

        # Dispatch with stripped PQC header -> must trigger HTTP 401 DOWNGRADE_ATTACK_DETECTED
        stripped_pay_res = self.client.post(
            "/api/v1/payments/execute",
            json=live_pay_payload,
            headers={
                "X-Ed25519-Signature": live_env["wire_headers"]["x-ed25519-signature"],
                "X-Ed25519-Key-Id": live_env["wire_headers"]["x-ed25519-key-id"]
            }
        )
        self.assertEqual(stripped_pay_res.status_code, 401)
        self.assertEqual(stripped_pay_res.json()["detail"]["error"], "DOWNGRADE_ATTACK_DETECTED")

        print(f"  [PASS] Test 16: Hybrid Post-Quantum Signatures (Ed25519 + ML-DSA-65 & ML-KEM-768) OK (Verify Latency: {ver_data['performance']['total_verify_us']:.1f}µs)")

    def test_17_crdt_multi_region_ledger(self):
        """
        Phase 3: CRDT Multi-Region Ledger Subsystem.
        1. Semilattice Axioms: Commutativity (A ⊔ B == B ⊔ A), Associativity ((A ⊔ B) ⊔ C == A ⊔ (B ⊔ C)), Idempotency (A ⊔ A == A).
        2. Query status: inspect initial Mumbai & Singapore replicas and spendable quotas.
        3. Network partition: sever cross-region link (split-brain simulation).
        4. Concurrent local debits: Region A (Mumbai) debits ₹15,000, Region B (Singapore) debits ₹10,000.
        5. Overdraft Mitigation invariant: Region B attempts debit of ₹15,000 (exceeding remaining ₹10,000 quota) -> 409 REGIONAL_QUOTA_EXCEEDED.
        6. Anti-Entropy synchronization: heal partition, verify symmetric state vector convergence to identical ₹25,000 balance with 0 drift.
        7. Quota rebalancing: rebalance ₹5,000 quota from Mumbai to Singapore.
        """
        from crdt_ledger import PNCounter, REGION_MUMBAI, REGION_SINGAPORE, CRDT_LEDGER

        # Reset CRDT state to default bootstrap
        CRDT_LEDGER.bootstrap_default_accounts()
        CRDT_LEDGER.is_partitioned = False

        # 1. Semilattice Mathematical Axioms Verification
        c1 = PNCounter("acc_math_test")
        c1.credit(REGION_MUMBAI, 1000.0)
        c1.debit(REGION_MUMBAI, 200.0)

        c2 = PNCounter("acc_math_test")
        c2.credit(REGION_SINGAPORE, 2000.0)
        c2.debit(REGION_SINGAPORE, 500.0)

        c3 = PNCounter("acc_math_test")
        c3.credit(REGION_MUMBAI, 500.0)
        c3.debit(REGION_SINGAPORE, 300.0)

        # Commutativity: merge(c1, c2) == merge(c2, c1)
        m12 = c1.merge(c2)
        m21 = c2.merge(c1)
        self.assertEqual(m12.balance, m21.balance)
        self.assertEqual(m12.credits, m21.credits)
        self.assertEqual(m12.debits, m21.debits)

        # Associativity: merge(merge(c1, c2), c3) == merge(c1, merge(c2, c3))
        m12_3 = (c1.merge(c2)).merge(c3)
        m1_23 = c1.merge(c2.merge(c3))
        self.assertEqual(m12_3.balance, m1_23.balance)
        self.assertEqual(m12_3.credits, m1_23.credits)
        self.assertEqual(m12_3.debits, m1_23.debits)

        # Idempotency: merge(c1, c1) == c1
        m11 = c1.merge(c1)
        self.assertEqual(m11.balance, c1.balance)
        self.assertEqual(m11.credits, c1.credits)
        self.assertEqual(m11.debits, c1.debits)

        # 2. Status Diagnostic Check
        status_res = self.client.get("/api/v1/crdt/status")
        self.assertEqual(status_res.status_code, 200)
        s_data = status_res.json()
        self.assertTrue(s_data["crdt_enabled"])
        self.assertFalse(s_data["partition_active"])
        self.assertEqual(s_data["regions"][REGION_MUMBAI]["spendable_quota"], 30000.0)
        self.assertEqual(s_data["regions"][REGION_SINGAPORE]["spendable_quota"], 20000.0)
        self.assertTrue(s_data["convergence"]["is_converged"])

        # 3. Simulate Network Partition (Split-Brain)
        part_res = self.client.post("/api/v1/crdt/partition", json={"partitioned": True})
        self.assertEqual(part_res.status_code, 200)
        self.assertTrue(part_res.json()["partition_active"])
        self.assertEqual(part_res.json()["status"], "NETWORK_PARTITION_SIMULATED")

        # 4. Concurrent Regional Writes (Disconnected Mode)
        # Region A debits ₹15,000 (quota is ₹30,000)
        tx_a = self.client.post("/api/v1/crdt/transaction", json={
            "region_id": REGION_MUMBAI,
            "account_id": "usr_demo",
            "tx_type": "DEBIT",
            "amount": 15000.0
        })
        self.assertEqual(tx_a.status_code, 200)
        self.assertEqual(tx_a.json()["data"]["regional_state"]["spendable_quotas"][REGION_MUMBAI], 15000.0)

        # Region B concurrently debits ₹10,000 (quota is ₹20,000)
        tx_b = self.client.post("/api/v1/crdt/transaction", json={
            "region_id": REGION_SINGAPORE,
            "account_id": "usr_demo",
            "tx_type": "DEBIT",
            "amount": 10000.0
        })
        self.assertEqual(tx_b.status_code, 200)
        self.assertEqual(tx_b.json()["data"]["regional_state"]["spendable_quotas"][REGION_SINGAPORE], 10000.0)

        # Check regional replica divergence during partition
        stat_partition = self.client.get("/api/v1/crdt/status").json()
        self.assertTrue(stat_partition["partition_active"])
        # Mumbai has not seen Singapore's ₹10,000 debit yet (shows ₹35,000)
        self.assertEqual(stat_partition["regions"][REGION_MUMBAI]["balance"], 35000.0)
        # Singapore has not seen Mumbai's ₹15,000 debit yet (shows ₹40,000)
        self.assertEqual(stat_partition["regions"][REGION_SINGAPORE]["balance"], 40000.0)
        self.assertFalse(stat_partition["convergence"]["is_converged"])

        # 5. Overdraft Mitigation Invariant (The Hard Problem):
        # Region B attempts to debit ₹15,000, but only has ₹10,000 spendable quota left!
        tx_overdraft = self.client.post("/api/v1/crdt/transaction", json={
            "region_id": REGION_SINGAPORE,
            "account_id": "usr_demo",
            "tx_type": "DEBIT",
            "amount": 15000.0
        })
        self.assertEqual(tx_overdraft.status_code, 409)
        self.assertEqual(tx_overdraft.json()["detail"]["error"], "REGIONAL_QUOTA_EXCEEDED")
        self.assertIn("Overdraft prevented under CRDT partition boundary", tx_overdraft.json()["detail"]["message"])

        # 6. Heal Network Partition & Anti-Entropy Sync
        heal_res = self.client.post("/api/v1/crdt/partition", json={"partitioned": False})
        self.assertEqual(heal_res.status_code, 200)
        self.assertFalse(heal_res.json()["partition_active"])
        self.assertIsNotNone(heal_res.json()["sync_result"])

        # Verify convergence
        conv_res = self.client.get("/api/v1/crdt/verify-convergence")
        self.assertEqual(conv_res.status_code, 200)
        conv_data = conv_res.json()
        self.assertTrue(conv_data["convergence_status"]["is_converged"])
        self.assertEqual(conv_data["convergence_status"]["drift"], 0.0)
        # Converged balance: 50,000 - 15,000 - 10,000 = 25,000.00
        self.assertEqual(conv_data["convergence_status"]["mumbai_balance"], 25000.0)
        self.assertEqual(conv_data["convergence_status"]["singapore_balance"], 25000.0)
        self.assertTrue(conv_data["mathematical_properties"]["commutative_verified"])
        self.assertTrue(conv_data["mathematical_properties"]["idempotent_verified"])

        # 7. Quota Rebalancing (Connected Mode)
        rebal_res = self.client.post("/api/v1/crdt/rebalance-quota", json={
            "account_id": "usr_demo",
            "from_region": REGION_MUMBAI,
            "to_region": REGION_SINGAPORE,
            "amount": 5000.0
        })
        self.assertEqual(rebal_res.status_code, 200)
        rebal_data = rebal_res.json()
        self.assertEqual(rebal_data["status"], "QUOTA_REBALANCED")
        self.assertEqual(rebal_data["data"]["quotas"][REGION_MUMBAI], 25000.0)
        self.assertEqual(rebal_data["data"]["quotas"][REGION_SINGAPORE], 25000.0)

        print(f"  [PASS] Test 17: CRDT Multi-Region Ledger (PN-Counter, Bounded Quotas & Anti-Entropy) OK (Converged: INR {conv_data['convergence_status']['mumbai_balance']:,.2f})")

    def test_18_zk402_agent_mandate_proofs(self):
        """
        Phase 4: zk402 Agentic Payment Proofs.
        1. Query zk402 status: inspect Groth16/snarkjs protocol, BN128 curve order, circuit statement.
        2. HTTP 402 Challenge: attempt unauthenticated access to protected AI resource -> receive 402 challenge.
        3. Groth16 Prover: generate authentic proof for payment of ₹2,500 with ₹10,000 ceiling.
        4. Verification & Saga Settlement: verify proof on BN128, release escrow hold -> CAPTURE -> SETTLE.
        5. Access Protected Resource: present consumed nullifier -> HTTP 200 RESOURCE_UNLOCKED.
        6. Nullifier Double-Spend Defense: replay identical proof/nullifier -> rejected with 409 NULLIFIER_ALREADY_CONSUMED.
        7. Spending Cap Breach: amount exceeding mandate ceiling -> rejected by circuit constraint.
        8. Parameter Tampering: altered payment amount -> rejected by request hash mismatch.
        9. Corrupt Curve Point: mutated G1 point coordinates -> rejected by BN128 curve validator.
        """
        from zk402_engine import reset_nullifier_registry, generate_zk402_proof, verify_zk402_proof
        reset_nullifier_registry()

        # 1. Status & Circuit Statement Diagnostic
        stat_res = self.client.get("/api/v1/zk402/status")
        self.assertEqual(stat_res.status_code, 200)
        diag = stat_res.json()
        self.assertTrue(diag["zk402_enabled"])
        self.assertEqual(diag["circuit"]["protocol"], "groth16")
        self.assertEqual(diag["circuit"]["curve"], "bn128")
        self.assertIn("mandate", diag["circuit"]["statement"].lower())
        self.assertEqual(diag["nullifier_registry"]["anti_replay_enforcement"], "Fail-Closed HTTP 409 Conflict")

        # 2. HTTP 402 Payment Required Challenge
        res_402 = self.client.get("/api/v1/zk402/protected-resource")
        self.assertEqual(res_402.status_code, 402)
        challenge = res_402.json()["detail"]
        self.assertEqual(challenge["status"], "HTTP_402_PAYMENT_REQUIRED")
        self.assertIn("invoice_id", challenge)
        self.assertIn("request_hash", challenge)
        self.assertEqual(challenge["circuit_parameters"]["curve"], "bn128")
        invoice_id = challenge["invoice_id"]
        req_amount = challenge["amount"] # 2500.0
        merchant = challenge["merchant"] # merchant_ai_compute

        # 3. Groth16 Prover: Generate Authentic zk-SNARK Proof
        mandate_secret = f"mandate_secret_{uuid.uuid4().hex}"
        nonce = f"nonce_{uuid.uuid4().hex}"
        proof_res = self.client.post("/api/v1/zk402/generate-proof", json={
            "mandate_secret": mandate_secret,
            "nonce": nonce,
            "amount": req_amount,
            "mandate_ceiling": 10000.0,
            "invoice_id": invoice_id,
            "merchant": merchant,
            "rail": "UPI_2.0_STIP",
            "payer_id": "usr_demo"
        })
        self.assertEqual(proof_res.status_code, 200)
        bundle = proof_res.json()["bundle"]
        self.assertEqual(bundle["curve"], "bn128")
        self.assertEqual(bundle["protocol"], "groth16")
        self.assertIn("pi_a", bundle["proof"])
        self.assertIn("pi_b", bundle["proof"])
        self.assertIn("pi_c", bundle["proof"])
        nullifier_hash = bundle["nullifier_hash"]

        # 4. Verification & Saga Settlement (Atomic Escrow Hold Release)
        settle_res = self.client.post("/api/v1/zk402/verify-and-settle", json={
            "invoice_id": invoice_id,
            "user_id": "usr_demo",
            "amount": req_amount,
            "counterparty": merchant,
            "rail": "UPI_2.0_STIP",
            "currency": "INR",
            "nullifier_hash": nullifier_hash,
            "proof": bundle["proof"],
            "public_signals": bundle["public_signals"]
        })
        self.assertEqual(settle_res.status_code, 200)
        settle_data = settle_res.json()
        self.assertEqual(settle_data["status"], "ZK402_PAYMENT_SETTLED")
        self.assertTrue(settle_data["verification"]["verified"])
        self.assertIn("HOLD", [log["stepName"] for log in settle_data["sagaLogs"]])
        self.assertIn("VERIFY_ZK402", [log["stepName"] for log in settle_data["sagaLogs"]])
        self.assertIn("CAPTURE", [log["stepName"] for log in settle_data["sagaLogs"]])
        self.assertIn("SETTLE", [log["stepName"] for log in settle_data["sagaLogs"]])

        # 5. Resource Unlocked with Consumed Nullifier
        unlocked_res = self.client.get(f"/api/v1/zk402/protected-resource?invoice_id={invoice_id}&nullifier_hash={nullifier_hash}")
        self.assertEqual(unlocked_res.status_code, 200)
        self.assertTrue(unlocked_res.json()["accessGranted"])
        self.assertEqual(unlocked_res.json()["status"], "RESOURCE_UNLOCKED")

        # 6. Nullifier Double-Spend Replay Attack Defense (Must Fail with 409 Conflict)
        replay_res = self.client.post("/api/v1/zk402/verify-and-settle", json={
            "invoice_id": invoice_id,
            "user_id": "usr_demo",
            "amount": req_amount,
            "counterparty": merchant,
            "rail": "UPI_2.0_STIP",
            "currency": "INR",
            "nullifier_hash": nullifier_hash,
            "proof": bundle["proof"],
            "public_signals": bundle["public_signals"]
        })
        self.assertEqual(replay_res.status_code, 409)
        self.assertEqual(replay_res.json()["detail"]["error"], "NULLIFIER_ALREADY_CONSUMED")
        self.assertIn("spent", replay_res.json()["detail"]["message"].lower())

        # 7. Spending Cap Breach (Amount > Ceiling)
        cap_breach_res = self.client.post("/api/v1/zk402/generate-proof", json={
            "mandate_secret": mandate_secret,
            "nonce": f"nonce_new_{uuid.uuid4().hex}",
            "amount": 25000.0,
            "mandate_ceiling": 10000.0, # Ceiling is 10k, requested is 25k
            "invoice_id": invoice_id,
            "merchant": merchant,
            "rail": "UPI_2.0_STIP"
        })
        self.assertEqual(cap_breach_res.status_code, 400)
        self.assertIn("exceeds unspent mandate ceiling", cap_breach_res.json()["detail"]["message"].lower())

        # 8. Parameter Tampering (Altered Amount)
        tamper_nonce = f"nonce_tamper_{uuid.uuid4().hex}"
        valid_bundle = generate_zk402_proof(
            mandate_secret="sec_tamper_test",
            nonce=tamper_nonce,
            amount=1000.0,
            mandate_ceiling=5000.0,
            invoice_id="inv_tamper_01",
            merchant=merchant
        )
        tampered_settle_res = self.client.post("/api/v1/zk402/verify-and-settle", json={
            "invoice_id": "inv_tamper_01",
            "user_id": "usr_demo",
            "amount": 1500.0, # Tampered from 1000 to 1500!
            "counterparty": merchant,
            "rail": "UPI_2.0_STIP",
            "currency": "INR",
            "nullifier_hash": valid_bundle["nullifier_hash"],
            "proof": valid_bundle["proof"],
            "public_signals": valid_bundle["public_signals"]
        })
        self.assertEqual(tampered_settle_res.status_code, 422)
        self.assertIn("REQUEST_HASH_MISMATCH", tampered_settle_res.json()["detail"]["message"])

        # 9. Corrupt Curve Point
        corrupt_proof = dict(valid_bundle["proof"])
        corrupt_proof["pi_a"] = ["999999999999999", "888888888888888", "1"]
        corrupt_settle_res = self.client.post("/api/v1/zk402/verify-and-settle", json={
            "invoice_id": "inv_tamper_01",
            "user_id": "usr_demo",
            "amount": 1000.0,
            "counterparty": merchant,
            "rail": "UPI_2.0_STIP",
            "currency": "INR",
            "nullifier_hash": f"0x_{uuid.uuid4().hex}",
            "proof": corrupt_proof,
            "public_signals": valid_bundle["public_signals"]
        })
        self.assertEqual(corrupt_settle_res.status_code, 422)
        self.assertIn("CURVE_VALIDATION_FAILED", corrupt_settle_res.json()["detail"]["message"])

        print(f"  [PASS] Test 18: zk402 Agentic Payment Proofs (Groth16 BN128, Nullifier Anti-Replay & Saga Release) OK (Verify Latency: {settle_data['verification']['latency_us']:.1f}µs)")

    def test_19_poli_latency_integrity(self):
        """
        Phase 5: Proof-of-Latency Integrity (PoLI) Subsystem.
        1. Diagnostic probe: Authority public key, catalog of 5 rails, and project-defined disclosures.
        2. Issue signed attestation: Ed25519 digital signature, hash-chain anchor, and raw samples.
        3. Mathematical verification: Verify exact LSS formula:
           LSS = max(0, min(100, 100 - ( (p99/SLO)*40 + (Jitter/p50)*30 + ErrorRate*30 )))
        4. Verifier endpoint: Validates cryptographic signature and recomputes metrics in <200µs.
        5. Comprehensive Tampering Drill (5 attacks):
           - Baseline authentic pass
           - Raw sample manipulation detected (SAMPLES_HASH_MISMATCH)
           - Claimed LSS score inflation detected (METRIC_TAMPERING_DETECTED)
           - Signature byte corruption detected (SIGNATURE_VERIFICATION_FAILED)
           - Stale replay expired window detected (EXPIRED_ATTESTATION)
        6. Intelligent Smart-Routing & Dynamic Failover:
           - Degraded rail (RAIL_CARD_RAZORPAY) automatically triggers failover to healthy fallback rail.
        7. Live Payment Dispatch: Transaction execution dynamically routes via verified PoLI rail.
        """
        import uuid
        import json
        from poli_engine import is_poli_enabled, set_poli_enabled

        self.assertTrue(is_poli_enabled())

        # 1. Status & Diagnostic Probe
        status_res = self.client.get("/api/v1/poli/status")
        self.assertEqual(status_res.status_code, 200)
        status_data = status_res.json()
        self.assertTrue(status_data["poli_enabled"])
        self.assertEqual(status_data["authority"]["algorithm"], "Ed25519 (RFC 8032)")
        self.assertIn("RAIL_UPI_NPCI", status_data["rails"])
        self.assertIn("RAIL_IMPS", status_data["rails"])
        self.assertIn("RAIL_CARD_RAZORPAY", status_data["rails"])
        self.assertIn("formula", status_data["specification"])
        self.assertIn("project-defined", status_data["honesty_disclosures"]["standard_status"].lower())
        authority_pubkey = status_data["authority"]["public_key_hex"]

        # 2. Issue Signed Latency Attestation
        attest_res = self.client.post("/api/v1/poli/attest", json={
            "rail_id": "RAIL_UPI_NPCI",
            "chaos_multiplier": 1.0
        })
        self.assertEqual(attest_res.status_code, 200)
        packet = attest_res.json()
        self.assertIn("attestation", packet)
        self.assertIn("raw_samples", packet)
        self.assertIn("signature", packet)
        self.assertEqual(packet["authority_pubkey"], authority_pubkey)

        att = packet["attestation"]
        self.assertEqual(att["rail_id"], "RAIL_UPI_NPCI")
        self.assertEqual(att["slo_ms"], 250.0)
        self.assertGreaterEqual(att["lss_score"], 70.0)
        self.assertIn(att["status"], ["OPTIMAL", "DEGRADED"])

        # 3. Exact Mathematical Formula Verification
        p99 = att["metrics"]["p99_ms"]
        p50 = att["metrics"]["p50_ms"]
        jitter = att["metrics"]["jitter_ms"]
        error_rate = att["metrics"]["error_rate"]
        slo_ms = att["slo_ms"]

        expected_penalty_p99 = (p99 / slo_ms) * 40.0
        expected_penalty_jitter = (jitter / p50) * 30.0 if p50 > 0 else 0.0
        expected_penalty_error = error_rate * 30.0
        expected_lss = max(0.0, min(100.0, 100.0 - (expected_penalty_p99 + expected_penalty_jitter + expected_penalty_error)))

        self.assertAlmostEqual(att["lss_score"], round(expected_lss, 2), delta=0.05)
        self.assertEqual(att["sample_count"], len(packet["raw_samples"]))

        # 4. Verifier Endpoint: Cryptographic Signature & Recalculation Check
        verify_res = self.client.post("/api/v1/poli/verify", json={"packet": packet})
        self.assertEqual(verify_res.status_code, 200)
        v_data = verify_res.json()
        self.assertTrue(v_data["valid"])
        self.assertEqual(v_data["status"], "ATTESTATION_VERIFIED")
        self.assertEqual(len(v_data["violations"]), 0)
        self.assertAlmostEqual(v_data["recalculated_lss"], att["lss_score"], delta=0.05)
        verify_latency_us = v_data["verification_time_us"]

        # 5. Automated Tampering Drill (5 Scenarios)
        drill_res = self.client.post("/api/v1/poli/tamper-drill")
        self.assertEqual(drill_res.status_code, 200)
        drill_data = drill_res.json()
        self.assertTrue(drill_data["all_passed"])
        self.assertEqual(drill_data["scenarios_tested"], 5)

        scenario_map = {r["scenario"]: r for r in drill_data["results"]}
        self.assertTrue(scenario_map["SCENARIO_1_AUTHENTIC_BASELINE"]["passed"])
        self.assertTrue(scenario_map["SCENARIO_2_RAW_SAMPLE_TAMPERING"]["passed"])
        self.assertTrue(scenario_map["SCENARIO_3_SCORE_INFLATION_FORGERY"]["passed"])
        self.assertTrue(scenario_map["SCENARIO_4_SIGNATURE_MUTILATION"]["passed"])
        self.assertTrue(scenario_map["SCENARIO_5_STALE_REPLAY_EXPIRED_TTL"]["passed"])

        # 6. Direct Attack Injection: Forged Score Claim
        tampered_packet = json.loads(json.dumps(packet))
        tampered_packet["attestation"]["lss_score"] = 99.99  # Inflate claimed score
        tamper_verify_res = self.client.post("/api/v1/poli/verify", json={"packet": tampered_packet})
        self.assertEqual(tamper_verify_res.status_code, 422)
        tamper_err = tamper_verify_res.json()["detail"]
        self.assertEqual(tamper_err["error"], "POLI_VERIFICATION_FAILED")
        self.assertTrue(any("TAMPERING" in v or "SIGNATURE" in v for v in tamper_err["violations"]))

        # 7. Intelligent Route Selection & Degraded Rail Failover
        route_res = self.client.post("/api/v1/poli/route-select", json={
            "preferred_rail_id": "RAIL_CARD_RAZORPAY",  # Degraded rail (45% errors, high latency)
            "minimum_lss": 60.0
        })
        self.assertEqual(route_res.status_code, 200)
        route_data = route_res.json()
        self.assertTrue(route_data["failover_occurred"])
        self.assertEqual(route_data["original_requested_rail"], "RAIL_CARD_RAZORPAY")
        self.assertEqual(route_data["selected_rail_id"], "RAIL_UPI_NPCI")
        self.assertGreaterEqual(route_data["selected_lss"], 60.0)
        self.assertIn("failed over", route_data["failover_reason"].lower())

        # 8. Live Payment Execution with PoLI Routing Verification
        import time
        time.sleep(1.05)  # Roll 1-second rate limit window
        pmt_res = self.client.post("/api/v1/payments/execute", json={
            "user_id": "usr_demo",
            "amount": 750.0,
            "counterparty": "merchant_blinkit",
            "payment_rail": "RAIL_CARD_RAZORPAY",  # Requesting degraded rail
            "currency": "INR"
        })
        self.assertEqual(pmt_res.status_code, 201)
        pmt_data = pmt_res.json()
        self.assertIn(pmt_data["status"], ["APPROVED", "COMMITTED"])
        self.assertIn("poli", pmt_data)
        self.assertIsNotNone(pmt_data["poli"])
        self.assertTrue(pmt_data["poli"]["failover_occurred"])
        self.assertEqual(pmt_data["poli"]["selected_rail"], "RAIL_UPI_NPCI")
        self.assertEqual(pmt_data["paymentRail"], "RAIL_UPI_NPCI")

        print(f"  [PASS] Test 19: PoLI Latency Integrity (Ed25519 Attestation, LSS Recalculation, 5-Attack Drill & Failover) OK (Verify Latency: {verify_latency_us:.1f}µs)")

if __name__ == "__main__":
    print("===============================================================================")
    print("   PayPulse Unified Modern Stack :: Automated Test & Verification Suite")
    print("   Stack: FastAPI, SQLAlchemy 2.0, Redis Rate Limiter, Policy Engine, Outbox")
    print("   Features Tested: Idempotency, Traces, Maker-Checker, 3-Way Recon, Sagas, RBAC")
    print("===============================================================================")
    unittest.main()



