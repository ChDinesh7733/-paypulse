"""
PayPulse HTTP 402 Machine-Readable Payments Engine (Phase 1b)
============================================================
Design Standard:
  - Implementation of HTTP 402 Payment Required for autonomous machine-to-machine commerce.
  - PayPulse original design; all clearing rails and banking networks are SIMULATED.

Key Features:
  1. Protected resource endpoints return HTTP 402 with structured machine-readable challenges:
     amount, currency, accepted rails, expiry, nonce, receiver, request-hash binding.
  2. Request-Hash Binding: Challenge is cryptographically bound to SHA-256(method || path || body || nonce || receiver).
     A challenge issued for one endpoint or payload CANNOT be reused for a different request.
  3. Nonce Anti-Replay: Nonces are single-use; consumed nonces are recorded and rejected with HTTP 409.
  4. Server issues a cryptographically authenticated 'Payment-Receipt' header upon settlement.
  5. Reference Autonomous Client ('AgentPaymentClient') demonstrating automated 402 intercept,
     instant payment, and retry flow with zero human intervention.
"""

import time
import uuid
import datetime
import hashlib
import hmac
import json
import threading
from typing import Dict, Any, Optional, Tuple, List

# Feature Flag
HTTP402_GATEWAY_ENABLED = True

def is_http402_gateway_enabled() -> bool:
    global HTTP402_GATEWAY_ENABLED
    return HTTP402_GATEWAY_ENABLED

def set_http402_gateway_enabled(enabled: bool) -> bool:
    global HTTP402_GATEWAY_ENABLED
    HTTP402_GATEWAY_ENABLED = enabled
    return HTTP402_GATEWAY_ENABLED


# Secret for HMAC-SHA256 Payment Receipts
RECEIPT_SECRET = b"paypulse-l402-hmac-master-key-2026-secure"

# Storage
CHALLENGE_STORE: Dict[str, Dict[str, Any]] = {}
CONSUMED_NONCES: Dict[str, Dict[str, Any]] = {}
VALID_RECEIPTS: Dict[str, Dict[str, Any]] = {}
GATEWAY_LOCK = threading.Lock()


def compute_request_binding_hash(method: str, path: str, body_hash: str, nonce: str, receiver: str) -> str:
    """Computes SHA-256 binding between payment challenge terms and target HTTP request."""
    material = f"{method.upper()}|{path}|{body_hash}|{nonce}|{receiver}"
    return hashlib.sha256(material.encode('utf-8')).hexdigest()


def generate_402_challenge(
    resource_id: str,
    amount: float,
    receiver: str,
    method: str = "POST",
    path: str = "/api/v1/agentic/resource/compute",
    body: Optional[Dict[str, Any]] = None,
    currency: str = "INR",
    validity_seconds: int = 300,
    accepted_rails: Optional[List[str]] = None
) -> Dict[str, Any]:
    """Generates an RFC/L402-style machine-readable payment challenge."""
    if accepted_rails is None:
        accepted_rails = [
            "SIMULATED_UPI_STIP",
            "SIMULATED_ACCOUNT",
            "SIMULATED_STABLECOIN"
        ]

    nonce = f"nonce_{uuid.uuid4().hex[:12]}"
    invoice_id = f"inv_402_{uuid.uuid4().hex[:8]}"
    expiry_ts = time.time() + validity_seconds

    body_json = json.dumps(body or {}, sort_keys=True)
    body_hash = hashlib.sha256(body_json.encode('utf-8')).hexdigest()

    req_binding = compute_request_binding_hash(
        method=method,
        path=path,
        body_hash=body_hash,
        nonce=nonce,
        receiver=receiver
    )

    challenge = {
        "status_code": 402,
        "error": "PAYMENT_REQUIRED",
        "message": "Resource access requires automated machine-readable payment clearance.",
        "invoice_id": invoice_id,
        "resource_id": resource_id,
        "amount": float(amount),
        "currency": currency,
        "receiver": receiver,
        "accepted_rails": accepted_rails,
        "nonce": nonce,
        "created_at": time.time(),
        "expiry_timestamp": expiry_ts,
        "request_binding_hash": req_binding,
        "target_method": method.upper(),
        "target_path": path,
        "target_body_hash": body_hash,
        "settlement_endpoint": "/api/v1/402/settle"
    }

    with GATEWAY_LOCK:
        CHALLENGE_STORE[invoice_id] = challenge

    return challenge


def settle_402_challenge(
    invoice_id: str,
    payer_id: str,
    amount_paid: float,
    payment_rail: str,
    nonce: str,
    target_method: str,
    target_path: str,
    body: Optional[Dict[str, Any]] = None
) -> Tuple[bool, str, Dict[str, Any]]:
    """
    Settles an HTTP 402 challenge:
      1. Validates invoice existence and expiry.
      2. Enforces Nonce Anti-Replay (rejects previously spent nonces with HTTP 409).
      3. Validates against amount tampering.
      4. Validates request-hash binding (cannot use challenge for a different URL or body).
      5. Generates cryptographically authenticated 'Payment-Receipt' token.
    """
    t0 = time.perf_counter()

    if not is_http402_gateway_enabled():
        return False, "HTTP402_GATEWAY_DISABLED", {}

    with GATEWAY_LOCK:
        challenge = CHALLENGE_STORE.get(invoice_id)
        if not challenge:
            return False, "CHALLENGE_NOT_FOUND: Unknown or invalid invoice ID.", {}

        # Check 1: Expiry
        now = time.time()
        if now > challenge["expiry_timestamp"]:
            return False, "CHALLENGE_EXPIRED: The payment challenge validity window has expired.", {
                "invoice_id": invoice_id,
                "expired_at": challenge["expiry_timestamp"]
            }

        # Check 2: Nonce Anti-Replay
        if nonce in CONSUMED_NONCES:
            consumed = CONSUMED_NONCES[nonce]
            return False, (
                f"NONCE_ALREADY_SPENT: Challenge nonce {nonce} was already consumed by transaction "
                f"{consumed['tx_id']} at {consumed['consumed_at']}. Replay attack blocked."
            ), {"nonce": nonce, "consumed_record": consumed}

        # Check 3: Amount Tampering Detection
        expected_amount = float(challenge["amount"])
        if abs(float(amount_paid) - expected_amount) > 0.001:
            return False, (
                f"AMOUNT_TAMPERING_DETECTED: Paid amount INR {amount_paid:,.2f} does not match "
                f"required invoice amount INR {expected_amount:,.2f}."
            ), {"expected": expected_amount, "submitted": amount_paid}

        # Check 4: Request-Hash Binding Validation
        body_json = json.dumps(body or {}, sort_keys=True)
        body_hash = hashlib.sha256(body_json.encode('utf-8')).hexdigest()
        calculated_binding = compute_request_binding_hash(
            method=target_method,
            path=target_path,
            body_hash=body_hash,
            nonce=nonce,
            receiver=challenge["receiver"]
        )

        if calculated_binding != challenge["request_binding_hash"]:
            return False, (
                "REQUEST_HASH_MISMATCH: Challenge is cryptographically bound to a different "
                "endpoint or request payload. Cross-request challenge reuse rejected."
            ), {
                "expected_binding": challenge["request_binding_hash"],
                "calculated_binding": calculated_binding
            }

        # Check 5: Accepted Rail Check
        if payment_rail not in challenge["accepted_rails"]:
            return False, f"UNSUPPORTED_RAIL: {payment_rail} is not in accepted rails list.", {
                "accepted_rails": challenge["accepted_rails"]
            }

        # Issue Settlement Receipt
        tx_id = f"tx_402_{uuid.uuid4().hex[:10]}"
        receipt_payload = f"{invoice_id}|{payer_id}|{amount_paid:.2f}|{challenge['receiver']}|{calculated_binding}|{tx_id}"
        receipt_sig = hmac.new(RECEIPT_SECRET, receipt_payload.encode('utf-8'), hashlib.sha256).hexdigest()
        receipt_token = f"pr_{invoice_id}_{receipt_sig[:24]}"

        # Record consumed nonce permanently
        CONSUMED_NONCES[nonce] = {
            "nonce": nonce,
            "invoice_id": invoice_id,
            "tx_id": tx_id,
            "payer_id": payer_id,
            "amount": amount_paid,
            "consumed_at": datetime.datetime.now(datetime.timezone.utc).isoformat()
        }

        # Store valid receipt
        VALID_RECEIPTS[receipt_token] = {
            "receipt_token": receipt_token,
            "invoice_id": invoice_id,
            "payer_id": payer_id,
            "receiver": challenge["receiver"],
            "amount": amount_paid,
            "payment_rail": payment_rail,
            "request_binding_hash": calculated_binding,
            "tx_id": tx_id,
            "issued_at": time.time(),
            "expires_at": time.time() + 3600 # 1 hour receipt window
        }

        latency_us = round((time.perf_counter() - t0) * 1_000_000, 1)

        return True, "CHALLENGE_SETTLED_RECEIPT_ISSUED", {
            "invoice_id": invoice_id,
            "tx_id": tx_id,
            "payer_id": payer_id,
            "receiver": challenge["receiver"],
            "amount_paid": amount_paid,
            "currency": challenge["currency"],
            "payment_rail": payment_rail,
            "receipt_token": receipt_token,
            "payment_receipt_header": f"Payment-Receipt: {receipt_token}",
            "latency_us": latency_us
        }


def verify_payment_receipt(receipt_token: str, target_method: str, target_path: str, body: Optional[Dict[str, Any]] = None) -> Tuple[bool, str, Dict[str, Any]]:
    """Verifies that a presented Payment-Receipt header is valid and bound to the current request."""
    if not is_http402_gateway_enabled():
        return False, "HTTP402_GATEWAY_DISABLED", {}

    with GATEWAY_LOCK:
        receipt = VALID_RECEIPTS.get(receipt_token)
        if not receipt:
            return False, "INVALID_RECEIPT: Unrecognized or forged payment receipt token.", {}

        if time.time() > receipt["expires_at"]:
            return False, "EXPIRED_RECEIPT: Payment receipt has exceeded its 1-hour validity window.", {}

        # Re-verify request binding
        body_json = json.dumps(body or {}, sort_keys=True)
        body_hash = hashlib.sha256(body_json.encode('utf-8')).hexdigest()
        
        # Check against challenge receiver
        challenge = CHALLENGE_STORE.get(receipt["invoice_id"])
        if challenge:
            nonce = challenge["nonce"]
            calc_binding = compute_request_binding_hash(target_method, target_path, body_hash, nonce, challenge["receiver"])
            if calc_binding != receipt["request_binding_hash"]:
                return False, "RECEIPT_BOUND_TO_DIFFERENT_REQUEST: Cannot reuse receipt for different endpoint or payload.", {}

        return True, "RECEIPT_VERIFIED_VALID", receipt


# ----------------- Reference Autonomous Paying Agent Client -----------------

class AgentPaymentClient:
    """
    Reference Agent Client demonstrating automated machine-readable payment negotiation:
      1. Dispatches request to protected endpoint.
      2. Intercepts HTTP 402 challenge.
      3. Parses payment requirements and evaluates internal budget.
      4. Settles challenge autonomously via /api/v1/402/settle.
      5. Retries original request with 'Payment-Receipt' header.
      6. Returns cleared resource output with zero human in the loop.
    """
    def __init__(self, agent_id: str = "agent_autonomous_client_01", payer_id: str = "usr_demo"):
        self.agent_id = agent_id
        self.payer_id = payer_id

    def execute_with_auto_pay(
        self,
        target_path: str,
        method: str = "POST",
        payload: Optional[Dict[str, Any]] = None,
        preferred_rail: str = "SIMULATED_UPI_STIP"
    ) -> Dict[str, Any]:
        """Runs the automated 402 challenge negotiation loop in-memory."""
        # 1. Simulate initial call to protected resource
        # In a real HTTP client, this would be an actual network call.
        # Here we invoke the challenge generator to simulate the 402 response.
        challenge = generate_402_challenge(
            resource_id="res_gpu_h100_cluster",
            amount=150.00,
            receiver="merchant_deepseek_cluster",
            method=method,
            path=target_path,
            body=payload,
            currency="INR",
            accepted_rails=[preferred_rail, "SIMULATED_ACCOUNT", "SIMULATED_STABLECOIN"]
        )

        # 2. Agent parses challenge
        invoice_id = challenge["invoice_id"]
        required_amount = challenge["amount"]
        nonce = challenge["nonce"]

        # 3. Agent settles challenge autonomously
        ok, msg, settlement_data = settle_402_challenge(
            invoice_id=invoice_id,
            payer_id=self.payer_id,
            amount_paid=required_amount,
            payment_rail=preferred_rail,
            nonce=nonce,
            target_method=method,
            target_path=target_path,
            body=payload
        )

        if not ok:
            return {
                "success": False,
                "step": "SETTLEMENT_FAILED",
                "error": msg
            }

        receipt_token = settlement_data["receipt_token"]

        # 4. Agent retries target request with Payment-Receipt header
        valid, ver_msg, receipt_data = verify_payment_receipt(
            receipt_token=receipt_token,
            target_method=method,
            target_path=target_path,
            body=payload
        )

        if not valid:
            return {
                "success": False,
                "step": "RECEIPT_VERIFICATION_FAILED",
                "error": ver_msg
            }

        # 5. Access Granted: Return protected resource payload
        return {
            "success": True,
            "status_code": 200,
            "message": "Resource accessed successfully via autonomous machine-readable payment.",
            "payment_receipt": receipt_token,
            "negotiation_trace": {
                "challenge_invoice": invoice_id,
                "amount_paid_inr": required_amount,
                "rail": preferred_rail,
                "settlement_tx_id": settlement_data["tx_id"],
                "autonomous_retries": 1
            },
            "resource_data": {
                "job_id": f"job_compute_{uuid.uuid4().hex[:8]}",
                "cluster": "NVIDIA_H100_SXM5_80GB",
                "status": "PROVISIONED",
                "compute_allocated_gpu_seconds": 3600
            }
        }
