import asyncio
import datetime
import json
import time
import uuid
import logging
from typing import Dict, Any, Optional, Tuple, List
from sqlalchemy.orm import Session

from models import (
    EventJournal,
    AccountBalanceProjection,
    TransactionalOutbox,
    SagaInstance,
    SagaStepLog,
    compute_hash_chain_link
)

logger = logging.getLogger("saga-orchestrator")

class RailTimeoutException(Exception):
    pass

class RailDeclinedException(Exception):
    pass

class InsufficientFundsException(Exception):
    pass

class ZkProofVerificationException(Exception):
    pass

class NullifierConsumedException(Exception):
    pass

class SagaOrchestrator:
    """
    Enterprise Orchestrated Saga State Machine for Payment Processing.
    Implements: AUTHORIZE -> HOLD -> CAPTURE -> SETTLE.
    Guarantees backward compensation on failures: COMPENSATING -> COMPENSATED.
    """
    def __init__(self):
        self.active_chaos_toggles: Dict[str, Any] = {
            "latency_ms": 0,
            "rail_timeout": False,
            "duplicate_delivery": False,
            "partial_failure_step": None, # e.g. "CAPTURE"
            "crash_at_step": None
        }

    def set_chaos(self, toggles: Dict[str, Any]):
        self.active_chaos_toggles.update(toggles)

    def get_chaos_status(self) -> Dict[str, Any]:
        return dict(self.active_chaos_toggles)

    def _append_event(
        self,
        db: Session,
        stream_id: str,
        event_type: str,
        amount: float,
        currency: str,
        payload: Dict[str, Any]
    ) -> EventJournal:
        """Appends an event with hash-chain integrity to EventJournal."""
        db.flush()
        last_ev = db.query(EventJournal).filter(
            EventJournal.stream_id == stream_id
        ).order_by(EventJournal.sequence_num.desc(), EventJournal.id.desc()).first()

        prev_hash = last_ev.event_hash if (last_ev and last_ev.event_hash) else "0" * 64
        next_seq = (last_ev.sequence_num if last_ev else 0) + 1
        payload_str = json.dumps(payload)
        ev_hash = compute_hash_chain_link(prev_hash, next_seq, event_type, amount, payload_str)

        event = EventJournal(
            event_id=f"evt_{uuid.uuid4().hex[:12]}",
            stream_id=stream_id,
            event_type=event_type,
            amount=amount,
            currency=currency,
            sequence_num=next_seq,
            payload_json=payload_str,
            prev_hash=prev_hash,
            event_hash=ev_hash,
            created_at=datetime.datetime.now(datetime.timezone.utc)
        )
        db.add(event)
        db.flush()
        return event


    def _log_step(
        self,
        db: Session,
        saga_id: str,
        step_name: str,
        action_type: str,
        status: str,
        latency_ms: float,
        details: Optional[Dict[str, Any]] = None
    ):
        log = SagaStepLog(
            saga_id=saga_id,
            step_name=step_name,
            action_type=action_type,
            status=status,
            latency_ms=latency_ms,
            details_json=json.dumps(details or {}),
            created_at=datetime.datetime.now(datetime.timezone.utc)
        )
        db.add(log)

    def execute_saga(
        self,
        db: Session,
        user_id: str,
        amount: float,
        counterparty: str,
        rail: str = "UPI_2.0_STIP",
        currency: str = "INR",
        idempotency_key: Optional[str] = None
    ) -> Tuple[bool, SagaInstance, List[Dict[str, Any]]]:
        """
        Executes the payment saga through forward steps.
        If any step breaks, executes compensating actions to guarantee zero orphaned funds.
        """
        payment_id = f"pay_{uuid.uuid4().hex[:12]}"
        saga = SagaInstance(
            payment_id=payment_id,
            user_id=user_id,
            amount=amount,
            currency=currency,
            status="STARTED",
            current_step="INIT",
            retries=0,
            payload_json=json.dumps({
                "counterparty": counterparty,
                "rail": rail,
                "idempotencyKey": idempotency_key
            }),
            created_at=datetime.datetime.now(datetime.timezone.utc),
            updated_at=datetime.datetime.now(datetime.timezone.utc)
        )
        db.add(saga)
        db.commit()

        stream_id = f"wallet:{user_id}"
        t0 = time.perf_counter()

        try:
            # ----------------- STEP 1: AUTHORIZE -----------------
            saga.current_step = "AUTHORIZE"
            saga.status = "IN_PROGRESS"
            s1_t0 = time.perf_counter()

            if self.active_chaos_toggles.get("latency_ms", 0) > 0:
                time.sleep(self.active_chaos_toggles["latency_ms"] / 1000.0)

            # Check KYC & Account active status
            proj = db.query(AccountBalanceProjection).filter(
                AccountBalanceProjection.account_id == user_id
            ).first()

            avail_bal = proj.balance if proj else 0.0
            if avail_bal < amount:
                raise InsufficientFundsException(
                    f"Requested INR {amount:,.2f} exceeds available balance of INR {avail_bal:,.2f}"
                )

            self._log_step(db, saga.saga_id, "AUTHORIZE", "FORWARD", "SUCCESS", (time.perf_counter() - s1_t0) * 1000, {
                "availableBalance": avail_bal,
                "status": "APPROVED"
            })
            db.commit()

            # ----------------- STEP 2: HOLD (ESCROW) -----------------
            saga.current_step = "HOLD"
            s2_t0 = time.perf_counter()

            # Place escrow hold: balance remains, in_flight increments
            proj.in_flight += amount
            proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

            self._append_event(db, stream_id, "ESCROW_HELD", amount, currency, {
                "sagaId": saga.saga_id,
                "paymentId": payment_id,
                "counterparty": counterparty,
                "rail": rail
            })

            self._log_step(db, saga.saga_id, "HOLD", "FORWARD", "SUCCESS", (time.perf_counter() - s2_t0) * 1000, {
                "inFlightHold": amount,
                "escrowAccount": "escrow_settlement_pool"
            })
            db.commit()

            # Check if chaos injection specifies failure at HOLD
            if self.active_chaos_toggles.get("partial_failure_step") == "HOLD":
                raise RailDeclinedException("Chaos Injected: Escrow hold allocation rejected by credit risk daemon")

            # ----------------- STEP 3: CAPTURE (BANK RAIL DISPATCH) -----------------
            saga.current_step = "CAPTURE"
            s3_t0 = time.perf_counter()

            # Check if chaos injection triggers rail timeout
            if self.active_chaos_toggles.get("rail_timeout", False):
                raise RailTimeoutException(f"Chaos Injected: External banking rail {rail} timed out after 3000ms")

            if self.active_chaos_toggles.get("partial_failure_step") == "CAPTURE":
                raise RailDeclinedException(f"Chaos Injected: Gateway rail switch {rail} returned 502 Bad Gateway")

            self._log_step(db, saga.saga_id, "CAPTURE", "FORWARD", "SUCCESS", (time.perf_counter() - s3_t0) * 1000, {
                "switchRef": f"RRN-{uuid.uuid4().hex[:12].upper()}",
                "clearingRail": rail
            })
            db.commit()

            # ----------------- STEP 4: SETTLE -----------------
            saga.current_step = "SETTLE"
            s4_t0 = time.perf_counter()

            # Settle: Deduct balance, decrement in_flight
            proj.balance -= amount
            proj.in_flight = max(0.0, proj.in_flight - amount)
            proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

            # Record settlement in EventJournal
            self._append_event(db, stream_id, "PAYMENT_SETTLED_UPI", amount, currency, {
                "sagaId": saga.saga_id,
                "paymentId": payment_id,
                "counterparty": counterparty,
                "status": "SETTLED"
            })

            # Atomically enqueue Outbox record
            outbox = TransactionalOutbox(
                event_type="PAYMENT_SETTLED_UPI",
                payload_json=json.dumps({
                    "sagaId": saga.saga_id,
                    "paymentId": payment_id,
                    "userId": user_id,
                    "counterparty": counterparty,
                    "amount": amount,
                    "currency": currency,
                    "status": "SETTLED"
                }),
                status="PENDING"
            )
            db.add(outbox)

            saga.status = "SETTLED"
            saga.updated_at = datetime.datetime.now(datetime.timezone.utc)

            self._log_step(db, saga.saga_id, "SETTLE", "FORWARD", "SUCCESS", (time.perf_counter() - s4_t0) * 1000, {
                "netBalanceAfterSettlement": proj.balance,
                "outboxMessageId": outbox.id
            })

            db.commit()
            return True, saga, self.get_saga_logs(db, saga.saga_id)

        except Exception as e:
            # ----------------- BACKWARD COMPENSATION SAGA -----------------
            db.rollback()
            comp_saga = db.query(SagaInstance).filter(SagaInstance.payment_id == payment_id).first()
            if comp_saga:
                comp_saga.status = "COMPENSATING"
                comp_saga.error_message = str(e)
                comp_saga.updated_at = datetime.datetime.now(datetime.timezone.utc)
                db.flush()

                c_t0 = time.perf_counter()
                proj = db.query(AccountBalanceProjection).filter(
                    AccountBalanceProjection.account_id == user_id
                ).first()

                if comp_saga.current_step in ["HOLD", "CAPTURE"]:
                    # Release in-flight hold back to wallet
                    if proj:
                        proj.in_flight = max(0.0, proj.in_flight - amount)
                        proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

                    self._append_event(db, stream_id, "ESCROW_RELEASED", amount, currency, {
                        "sagaId": comp_saga.saga_id,
                        "paymentId": payment_id,
                        "reason": str(e),
                        "status": "COMPENSATED"
                    })

                    self._log_step(db, comp_saga.saga_id, "COMPENSATE_HOLD", "COMPENSATION", "SUCCESS", (time.perf_counter() - c_t0) * 1000, {
                        "action": "Escrow hold released back to user wallet",
                        "unlockedAmount": amount,
                        "reason": str(e)
                    })

                comp_saga.status = "COMPENSATED"
                comp_saga.current_step = "COMPENSATED"
                comp_saga.updated_at = datetime.datetime.now(datetime.timezone.utc)

                self._log_step(db, comp_saga.saga_id, "SAGA_COMPLETED", "COMPENSATION", "SUCCESS", (time.perf_counter() - t0) * 1000, {
                    "finalState": "COMPENSATED_CLEAN_ROLLBACK",
                    "invariantsMaintained": "Zero Funds Lost; Wallet Balance Intact"
                })

                db.commit()
                return False, comp_saga, self.get_saga_logs(db, comp_saga.saga_id)
            else:
                return False, saga, []

    def execute_zk402_saga(
        self,
        db: Session,
        user_id: str,
        amount: float,
        counterparty: str,
        invoice_id: str,
        proof: Dict[str, Any],
        public_signals: List[str],
        nullifier_hash: str,
        rail: str = "UPI_2.0_STIP",
        currency: str = "INR"
    ) -> Tuple[bool, SagaInstance, List[Dict[str, Any]], Dict[str, Any]]:
        """
        Executes the zk402 Zero-Knowledge Agentic Payment Saga:
          Step 1: AUTHORIZE - Checks user solvency and active mandate parameters.
          Step 2: HOLD (ESCROW) - Places in-flight hold reserving funds in escrow pool.
          Step 3: VERIFY_ZK402 - Validates Groth16 zk-SNARK proof on BN128 & enforces nullifier anti-replay.
                  If proof verification fails, triggers compensating rollback releasing escrow hold!
          Step 4: CAPTURE - Proof verified! Atomically releases escrow hold to payment rail switch.
          Step 5: SETTLE - Deducts wallet balance, consumes nullifier, records immutable hash-chained event,
                  and issues cryptographic settlement receipt.
        """
        from zk402_engine import verify_zk402_proof, record_consumed_nullifier, is_nullifier_consumed

        payment_id = f"pay_zk402_{uuid.uuid4().hex[:10]}"
        saga = SagaInstance(
            payment_id=payment_id,
            user_id=user_id,
            amount=amount,
            currency=currency,
            status="STARTED",
            current_step="INIT",
            retries=0,
            payload_json=json.dumps({
                "invoiceId": invoice_id,
                "counterparty": counterparty,
                "rail": rail,
                "nullifierHash": nullifier_hash,
                "flow": "zk402_agentic_challenge_response"
            }),
            created_at=datetime.datetime.now(datetime.timezone.utc),
            updated_at=datetime.datetime.now(datetime.timezone.utc)
        )
        db.add(saga)
        db.commit()

        stream_id = f"wallet:{user_id}"
        t0 = time.perf_counter()
        verification_data = {}

        try:
            # ----------------- STEP 1: AUTHORIZE -----------------
            saga.current_step = "AUTHORIZE"
            saga.status = "IN_PROGRESS"
            s1_t0 = time.perf_counter()

            proj = db.query(AccountBalanceProjection).filter(
                AccountBalanceProjection.account_id == user_id
            ).first()

            avail_bal = proj.balance if proj else 0.0
            if avail_bal < amount:
                raise InsufficientFundsException(
                    f"Requested INR {amount:,.2f} exceeds available balance of INR {avail_bal:,.2f}"
                )

            self._log_step(db, saga.saga_id, "AUTHORIZE", "FORWARD", "SUCCESS", (time.perf_counter() - s1_t0) * 1000, {
                "availableBalance": avail_bal,
                "authorizationType": "ZK402_CHALLENGE_MATCHED",
                "status": "APPROVED"
            })
            db.commit()

            # ----------------- STEP 2: HOLD (ESCROW) -----------------
            saga.current_step = "HOLD"
            s2_t0 = time.perf_counter()

            # Escrow hold placed: balance remains, in_flight increments
            proj.in_flight += amount
            proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

            self._append_event(db, stream_id, "ESCROW_HELD_ZK402", amount, currency, {
                "sagaId": saga.saga_id,
                "paymentId": payment_id,
                "invoiceId": invoice_id,
                "nullifierHash": nullifier_hash,
                "counterparty": counterparty
            })

            self._log_step(db, saga.saga_id, "HOLD", "FORWARD", "SUCCESS", (time.perf_counter() - s2_t0) * 1000, {
                "inFlightHold": amount,
                "escrowPool": "zk402_agentic_escrow_pool",
                "status": "FUNDS_LOCKED_PENDING_ZK_PROOF"
            })
            db.commit()

            # ----------------- STEP 3: VERIFY ZK402 PROOF -----------------
            saga.current_step = "VERIFY_ZK402"
            s3_t0 = time.perf_counter()

            # Nullifier Double-Spend Pre-Check
            if is_nullifier_consumed(nullifier_hash):
                raise NullifierConsumedException(
                    f"NULLIFIER_ALREADY_CONSUMED: Nullifier {nullifier_hash} was previously spent. Anti-replay defense activated."
                )

            verified, v_msg, v_data = verify_zk402_proof(
                proof=proof,
                public_signals=public_signals,
                nullifier_hash=nullifier_hash,
                invoice_id=invoice_id,
                amount=amount,
                merchant=counterparty,
                rail=rail
            )
            verification_data = v_data

            if not verified:
                raise ZkProofVerificationException(f"Zero-knowledge verification failed: {v_msg}")

            self._log_step(db, saga.saga_id, "VERIFY_ZK402", "FORWARD", "SUCCESS", (time.perf_counter() - s3_t0) * 1000, {
                "verified": True,
                "nullifierHash": nullifier_hash,
                "proofCurve": "BN128",
                "protocol": "Groth16",
                "proofLatencyUs": v_data.get("latency_us", 0),
                "constraintsSatisfied": v_data.get("constraints_satisfied", [])
            })
            db.commit()

            # ----------------- STEP 4: CAPTURE (RELEASE HOLD TO RAIL) -----------------
            saga.current_step = "CAPTURE"
            s4_t0 = time.perf_counter()

            self._log_step(db, saga.saga_id, "CAPTURE", "FORWARD", "SUCCESS", (time.perf_counter() - s4_t0) * 1000, {
                "action": "Escrow hold released to settlement rail switch upon cryptographic proof verification",
                "clearingRail": rail,
                "clearingRef": f"ZK402-{uuid.uuid4().hex[:8].upper()}"
            })
            db.commit()

            # ----------------- STEP 5: SETTLE -----------------
            saga.current_step = "SETTLE"
            s5_t0 = time.perf_counter()

            # Deduct balance & decrement in_flight
            proj.balance -= amount
            proj.in_flight = max(0.0, proj.in_flight - amount)
            proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

            # Consume nullifier to permanently prevent proof replay
            record_consumed_nullifier(
                nullifier_hash=nullifier_hash,
                tx_id=payment_id,
                amount=amount,
                merchant=counterparty,
                user_id=user_id
            )

            # Append immutable hash-chained settlement event
            self._append_event(db, stream_id, "PAYMENT_SETTLED_ZK402", amount, currency, {
                "sagaId": saga.saga_id,
                "paymentId": payment_id,
                "invoiceId": invoice_id,
                "counterparty": counterparty,
                "nullifierHash": nullifier_hash,
                "zkProof": {
                    "protocol": "groth16",
                    "curve": "bn128",
                    "verified": True,
                    "latencyUs": v_data.get("latency_us", 0)
                },
                "status": "SETTLED"
            })

            # Enqueue outbox message
            outbox = TransactionalOutbox(
                event_type="PAYMENT_SETTLED_ZK402",
                payload_json=json.dumps({
                    "sagaId": saga.saga_id,
                    "paymentId": payment_id,
                    "userId": user_id,
                    "counterparty": counterparty,
                    "amount": amount,
                    "currency": currency,
                    "nullifierHash": nullifier_hash,
                    "status": "SETTLED"
                }),
                status="PENDING"
            )
            db.add(outbox)

            saga.status = "SETTLED"
            saga.updated_at = datetime.datetime.now(datetime.timezone.utc)

            self._log_step(db, saga.saga_id, "SETTLE", "FORWARD", "SUCCESS", (time.perf_counter() - s5_t0) * 1000, {
                "netBalanceAfterSettlement": proj.balance,
                "nullifierStatus": "CONSUMED",
                "outboxMessageId": outbox.id
            })

            db.commit()
            return True, saga, self.get_saga_logs(db, saga.saga_id), verification_data

        except Exception as e:
            # ----------------- BACKWARD COMPENSATION SAGA -----------------
            db.rollback()
            comp_saga = db.query(SagaInstance).filter(SagaInstance.payment_id == payment_id).first()
            if comp_saga:
                comp_saga.status = "COMPENSATING"
                comp_saga.error_message = str(e)
                comp_saga.updated_at = datetime.datetime.now(datetime.timezone.utc)
                db.flush()

                c_t0 = time.perf_counter()
                proj = db.query(AccountBalanceProjection).filter(
                    AccountBalanceProjection.account_id == user_id
                ).first()

                if comp_saga.current_step in ["HOLD", "VERIFY_ZK402", "CAPTURE"]:
                    # Release in-flight hold back to wallet
                    if proj:
                        proj.in_flight = max(0.0, proj.in_flight - amount)
                        proj.updated_at = datetime.datetime.now(datetime.timezone.utc)

                    self._append_event(db, stream_id, "ESCROW_RELEASED_COMPENSATION", amount, currency, {
                        "sagaId": comp_saga.saga_id,
                        "paymentId": payment_id,
                        "reason": str(e),
                        "status": "COMPENSATED"
                    })

                    self._log_step(db, comp_saga.saga_id, "COMPENSATE_HOLD", "COMPENSATION", "SUCCESS", (time.perf_counter() - c_t0) * 1000, {
                        "action": "Escrow hold released back to user wallet following failed/replayed ZK proof",
                        "unlockedAmount": amount,
                        "reason": str(e)
                    })

                comp_saga.status = "COMPENSATED"
                comp_saga.current_step = "COMPENSATED"
                comp_saga.updated_at = datetime.datetime.now(datetime.timezone.utc)

                self._log_step(db, comp_saga.saga_id, "SAGA_COMPLETED", "COMPENSATION", "SUCCESS", (time.perf_counter() - t0) * 1000, {
                    "finalState": "COMPENSATED_CLEAN_ROLLBACK",
                    "invariantsMaintained": "Zero Funds Lost; Wallet Balance Intact; Escrow Restored"
                })

                db.commit()
                return False, comp_saga, self.get_saga_logs(db, comp_saga.saga_id), {"error": str(e)}
            else:
                return False, saga, [], {"error": str(e)}

    def get_saga_logs(self, db: Session, saga_id: str) -> List[Dict[str, Any]]:
        logs = db.query(SagaStepLog).filter(SagaStepLog.saga_id == saga_id).order_by(SagaStepLog.id.asc()).all()
        return [l.to_dict() for l in logs]

saga_orchestrator = SagaOrchestrator()
