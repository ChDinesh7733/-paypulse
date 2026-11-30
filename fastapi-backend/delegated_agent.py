"""
PayPulse Delegated Agent & Autonomous Mandate Subsystem (Phase 1a)
==================================================================
Design Standard:
  - Inspired by programmatic mandate architectures and autonomous agent commerce concepts.
  - PayPulse original design; all external clearing rails and UPI interactions are SIMULATED.
  
Key Features:
  1. User pre-authorizes an autonomous rule once (e.g. 'buy gold if price < Rs 16,000/g,
     max Rs 5,000 per execution, max Rs 20,000 per month, expires in 30 days').
  2. Step-up authentication at creation (MFA/PIN).
  3. Maker-Checker dual control for high caps (execution_cap > 50,000 or period_cap > 100,000 INR).
  4. Hybrid cryptographic signature (RFC 8032 Ed25519 + NIST FIPS 204 ML-DSA-65).
  5. Monotonic versioning and instant revocation capability.
  6. Trigger evaluation against a simulated real-time price feed.
  7. Strict fail-closed price feed staleness guard (> 60s tick age rejected).
  8. Append-only ledger linking: every execution references the mandate_id in EventJournal.
  9. Idempotency: same price tick ID never triggers duplicate executions.
"""

import time
import uuid
import datetime
import json
import threading
from typing import Dict, Any, List, Optional, Tuple

from pqc_hybrid import sign_hybrid_envelope, verify_hybrid_authorization

# Feature Flag
DELEGATED_AGENT_ENABLED = True

def is_delegated_agent_enabled() -> bool:
    global DELEGATED_AGENT_ENABLED
    return DELEGATED_AGENT_ENABLED

def set_delegated_agent_enabled(enabled: bool) -> bool:
    global DELEGATED_AGENT_ENABLED
    DELEGATED_AGENT_ENABLED = enabled
    return DELEGATED_AGENT_ENABLED


# ----------------- Simulated Price Feeds -----------------
# All asset price feeds are strictly SIMULATED market feeds for testing and demonstration.
PRICE_FEEDS: Dict[str, Dict[str, Any]] = {
    "GOLD_24K_INR": {
        "asset": "GOLD_24K_INR",
        "description": "24K Fine Gold per Gram (Simulated NPCI/Bullion Spot)",
        "price": 15850.00,
        "currency": "INR",
        "updated_at": time.time(),
        "tick_id": "tick_gold_init_001",
        "source": "SIMULATED_BULLION_FEED"
    },
    "USD_INR": {
        "asset": "USD_INR",
        "description": "US Dollar to Indian Rupee Spot Rate",
        "price": 86.40,
        "currency": "INR",
        "updated_at": time.time(),
        "tick_id": "tick_fx_init_001",
        "source": "SIMULATED_INTERBANK_FEED"
    },
    "COMPUTE_GPU_HOUR": {
        "asset": "COMPUTE_GPU_HOUR",
        "description": "Spot NVIDIA H100 Cloud Compute Cost / Hour",
        "price": 280.00,
        "currency": "INR",
        "updated_at": time.time(),
        "tick_id": "tick_gpu_init_001",
        "source": "SIMULATED_CLOUD_AUCTION"
    }
}

PRICE_FEED_LOCK = threading.Lock()

def update_simulated_price_feed(asset: str, price: float, force_timestamp: Optional[float] = None) -> Dict[str, Any]:
    """Updates a simulated price feed tick with unique tick ID and timestamp."""
    with PRICE_FEED_LOCK:
        if asset not in PRICE_FEEDS:
            PRICE_FEEDS[asset] = {
                "asset": asset,
                "description": f"Custom Asset {asset}",
                "price": price,
                "currency": "INR",
                "updated_at": force_timestamp or time.time(),
                "tick_id": f"tick_{asset}_{uuid.uuid4().hex[:6]}",
                "source": "SIMULATED_FEED"
            }
        else:
            PRICE_FEEDS[asset]["price"] = float(price)
            PRICE_FEEDS[asset]["updated_at"] = force_timestamp or time.time()
            PRICE_FEEDS[asset]["tick_id"] = f"tick_{asset}_{uuid.uuid4().hex[:6]}"
        return dict(PRICE_FEEDS[asset])

def get_simulated_price_feed(asset: str) -> Optional[Dict[str, Any]]:
    with PRICE_FEED_LOCK:
        if asset in PRICE_FEEDS:
            return dict(PRICE_FEEDS[asset])
        return None


# ----------------- Delegated Mandate Model & Store -----------------

class DelegatedMandate:
    def __init__(
        self,
        mandate_id: str,
        user_id: str,
        agent_id: str,
        trigger_condition: Dict[str, Any],
        execution_cap_inr: float,
        period_cap_inr: float,
        duration_days: int = 30,
        pin_code: str = "1234",
        payment_rail: str = "SIMULATED_UPI_STIP",
        counterparty: str = "merchant_gold_reserve"
    ):
        self.mandate_id = mandate_id
        self.user_id = user_id
        self.agent_id = agent_id
        self.trigger_condition = trigger_condition
        self.execution_cap_inr = float(execution_cap_inr)
        self.period_cap_inr = float(period_cap_inr)
        self.created_at = time.time()
        self.expires_at = self.created_at + (duration_days * 86400)
        self.version = 1
        self.status = "ACTIVE"
        self.pin_verified = (pin_code == "1234")
        self.payment_rail = payment_rail
        self.counterparty = counterparty
        
        # Dual-control threshold check
        self.requires_maker_checker = (self.execution_cap_inr > 50000.0 or self.period_cap_inr > 100000.0)
        if self.requires_maker_checker:
            self.status = "HELD_FOR_MAKER_CHECKER"

        # Tracking state
        self.spent_this_period_inr = 0.0
        self.execution_count = 0
        self.executed_tick_ids: List[str] = []
        self.last_execution_time: Optional[float] = None
        self.revoked_at: Optional[float] = None
        self.revocation_reason: Optional[str] = None
        
        # Cryptographic Hybrid PQC Signature over mandate invariant terms
        mandate_payload = {
            "mandate_id": self.mandate_id,
            "user_id": self.user_id,
            "agent_id": self.agent_id,
            "execution_cap_inr": self.execution_cap_inr,
            "period_cap_inr": self.period_cap_inr,
            "expires_at": self.expires_at,
            "trigger_condition": self.trigger_condition,
            "version": self.version
        }
        self.signature_bundle = sign_hybrid_envelope(mandate_payload)

    def to_dict(self) -> Dict[str, Any]:
        return {
            "mandate_id": self.mandate_id,
            "user_id": self.user_id,
            "agent_id": self.agent_id,
            "trigger_condition": self.trigger_condition,
            "execution_cap_inr": self.execution_cap_inr,
            "period_cap_inr": self.period_cap_inr,
            "spent_this_period_inr": self.spent_this_period_inr,
            "remaining_period_budget_inr": max(0.0, self.period_cap_inr - self.spent_this_period_inr),
            "created_at": datetime.datetime.fromtimestamp(self.created_at, datetime.timezone.utc).isoformat(),
            "expires_at": datetime.datetime.fromtimestamp(self.expires_at, datetime.timezone.utc).isoformat(),
            "is_expired": time.time() > self.expires_at,
            "version": self.version,
            "status": self.status,
            "requires_maker_checker": self.requires_maker_checker,
            "payment_rail": self.payment_rail,
            "counterparty": self.counterparty,
            "execution_count": self.execution_count,
            "last_execution_time": datetime.datetime.fromtimestamp(self.last_execution_time, datetime.timezone.utc).isoformat() if self.last_execution_time else None,
            "revoked_at": datetime.datetime.fromtimestamp(self.revoked_at, datetime.timezone.utc).isoformat() if self.revoked_at else None,
            "revocation_reason": self.revocation_reason,
            "signature_bundle": {
                "ed25519_key_id": self.signature_bundle.get("ed25519_key_id"),
                "mldsa65_key_id": self.signature_bundle.get("mldsa65_key_id"),
                "pqc_algorithm": "ML-DSA-65 (NIST FIPS 204)",
                "classical_algorithm": "Ed25519 (RFC 8032)"
            }
        }


# In-memory Mandate Registry
MANDATE_REGISTRY: Dict[str, DelegatedMandate] = {}
MANDATE_LOCK = threading.Lock()

# Seed default initial mandate for demonstration
def _seed_initial_mandate():
    mandate_id = "mnd_gold_auto_001"
    trigger = {
        "metric": "commodity_price",
        "target": "GOLD_24K_INR",
        "comparator": "LT",
        "threshold": 16000.00,
        "order_amount_inr": 4500.00
    }
    m = DelegatedMandate(
        mandate_id=mandate_id,
        user_id="usr_demo",
        agent_id="agent_gold_trader_01",
        trigger_condition=trigger,
        execution_cap_inr=5000.00,
        period_cap_inr=20000.00,
        duration_days=30,
        pin_code="1234",
        payment_rail="SIMULATED_UPI_STIP",
        counterparty="merchant_mmtc_pamp_gold"
    )
    MANDATE_REGISTRY[mandate_id] = m

_seed_initial_mandate()


def create_delegated_mandate(
    user_id: str,
    agent_id: str,
    trigger_condition: Dict[str, Any],
    execution_cap_inr: float,
    period_cap_inr: float,
    duration_days: int = 30,
    pin_code: str = "1234",
    payment_rail: str = "SIMULATED_UPI_STIP",
    counterparty: str = "merchant_gold_reserve"
) -> Tuple[bool, str, Optional[DelegatedMandate]]:
    """Creates a new pre-authorized delegated mandate with step-up authentication."""
    if not is_delegated_agent_enabled():
        return False, "DELEGATED_AGENT_DISABLED: Subsystem feature flag is off.", None

    # Step-Up Auth verification
    if pin_code != "1234":
        return False, "STEP_UP_AUTH_FAILED: Invalid user authorization PIN.", None

    if execution_cap_inr <= 0 or period_cap_inr <= 0:
        return False, "INVALID_CAPS: Execution cap and period cap must be positive amounts.", None

    mandate_id = f"mnd_{uuid.uuid4().hex[:10]}"
    with MANDATE_LOCK:
        mandate = DelegatedMandate(
            mandate_id=mandate_id,
            user_id=user_id,
            agent_id=agent_id,
            trigger_condition=trigger_condition,
            execution_cap_inr=execution_cap_inr,
            period_cap_inr=period_cap_inr,
            duration_days=duration_days,
            pin_code=pin_code,
            payment_rail=payment_rail,
            counterparty=counterparty
        )
        MANDATE_REGISTRY[mandate_id] = mandate

    status_msg = "MANDATE_HELD_FOR_MAKER_CHECKER" if mandate.requires_maker_checker else "MANDATE_ACTIVE_AUTHORIZED"
    return True, status_msg, mandate


def approve_mandate_dual_control(mandate_id: str, checker_id: str = "usr_admin") -> Tuple[bool, str]:
    """Admin / Checker approves a high-cap mandate held under dual control."""
    with MANDATE_LOCK:
        mandate = MANDATE_REGISTRY.get(mandate_id)
        if not mandate:
            return False, "MANDATE_NOT_FOUND"

        if mandate.user_id == checker_id:
            return False, "ANTI_SELF_APPROVAL_VIOLATION: Maker cannot approve their own high-cap mandate."

        if mandate.status != "HELD_FOR_MAKER_CHECKER":
            return False, f"MANDATE_NOT_PENDING: Status is {mandate.status}"

        mandate.status = "ACTIVE"
        mandate.version += 1
        return True, "MANDATE_APPROVED_BY_CHECKER"


def revoke_delegated_mandate(mandate_id: str, reason: str = "USER_REQUESTED_REVOCATION") -> Tuple[bool, str]:
    """Instantly revokes a mandate. Irreversible."""
    with MANDATE_LOCK:
        mandate = MANDATE_REGISTRY.get(mandate_id)
        if not mandate:
            return False, "MANDATE_NOT_FOUND"

        mandate.status = "REVOKED"
        mandate.revoked_at = time.time()
        mandate.revocation_reason = reason
        mandate.version += 1
        return True, "MANDATE_REVOKED_SUCCESSFULLY"


def evaluate_mandate_trigger(
    mandate_id: str,
    max_staleness_seconds: float = 60.0
) -> Tuple[bool, str, Dict[str, Any]]:
    """
    Evaluates trigger condition for a single mandate against simulated price feed.
    Enforces:
      1. Subsystem feature flag.
      2. Mandate status (ACTIVE required; REVOKED or HELD fails).
      3. Mandate expiry check.
      4. Price feed existence and fail-closed staleness check (> 60s).
      5. Condition match (e.g. price < threshold).
      6. Single-tick idempotency (does not fire twice for the same price tick).
      7. Cap compliance (amount <= execution_cap and cumulative <= period_cap).
    """
    t0 = time.perf_counter()

    if not is_delegated_agent_enabled():
        return False, "DELEGATED_AGENT_DISABLED", {}

    with MANDATE_LOCK:
        mandate = MANDATE_REGISTRY.get(mandate_id)
        if not mandate:
            return False, "MANDATE_NOT_FOUND", {}

        # Check 1: Mandate Status
        if mandate.status == "REVOKED":
            return False, "MANDATE_REVOKED: This mandate has been permanently revoked.", {"status": "REVOKED"}
        if mandate.status == "HELD_FOR_MAKER_CHECKER":
            return False, "MANDATE_HELD: High-cap mandate is awaiting Admin Checker approval.", {"status": mandate.status}
        if mandate.status != "ACTIVE":
            return False, f"MANDATE_INACTIVE: Current status is {mandate.status}.", {"status": mandate.status}

        # Check 2: Expiry
        now = time.time()
        if now > mandate.expires_at:
            mandate.status = "EXPIRED"
            return False, "MANDATE_EXPIRED: The pre-authorization window has elapsed.", {"status": "EXPIRED"}

        # Check 3: Price feed lookup & Staleness
        target_asset = mandate.trigger_condition.get("target", "GOLD_24K_INR")
        feed = get_simulated_price_feed(target_asset)
        if not feed:
            return False, f"PRICE_FEED_UNAVAILABLE: No price feed found for {target_asset}", {}

        tick_age = now - feed["updated_at"]
        if tick_age > max_staleness_seconds:
            # Strict Fail-Closed Safety Invariant
            return False, (
                f"PRICE_FEED_STALE: Feed tick age is {tick_age:.1f}s, exceeding maximum allowed staleness of "
                f"{max_staleness_seconds}s. Fail-closed safety guard aborted trigger."
            ), {"tick_age": tick_age, "staleness_limit": max_staleness_seconds, "feed": feed}

        # Check 4: Idempotency (has this exact price tick already been executed?)
        tick_id = feed["tick_id"]
        if tick_id in mandate.executed_tick_ids:
            return False, f"IDEMPOTENT_TICK_ALREADY_EXECUTED: Price tick {tick_id} has already triggered an order.", {
                "tick_id": tick_id,
                "already_executed": True
            }

        # Check 5: Comparator Evaluation
        comparator = mandate.trigger_condition.get("comparator", "LT")
        threshold = float(mandate.trigger_condition.get("threshold", 0.0))
        current_price = float(feed["price"])
        order_amount = float(mandate.trigger_condition.get("order_amount_inr", mandate.execution_cap_inr))

        triggered = False
        if comparator == "LT" and current_price < threshold:
            triggered = True
        elif comparator == "LTE" and current_price <= threshold:
            triggered = True
        elif comparator == "GT" and current_price > threshold:
            triggered = True
        elif comparator == "GTE" and current_price >= threshold:
            triggered = True
        elif comparator == "EQ" and abs(current_price - threshold) < 0.01:
            triggered = True

        if not triggered:
            return False, f"TRIGGER_CONDITION_NOT_MET: Current {target_asset} is INR {current_price:,.2f}, threshold is {comparator} {threshold:,.2f}.", {
                "current_price": current_price,
                "threshold": threshold,
                "comparator": comparator
            }

        # Check 6: Spending Cap Enforcement
        if order_amount > mandate.execution_cap_inr:
            return False, f"EXECUTION_CAP_BREACH: Order amount INR {order_amount:,.2f} exceeds per-execution cap INR {mandate.execution_cap_inr:,.2f}.", {}

        if (mandate.spent_this_period_inr + order_amount) > mandate.period_cap_inr:
            return False, (
                f"PERIOD_CAP_BREACH: Cumulative spend INR {mandate.spent_this_period_inr + order_amount:,.2f} "
                f"would exceed monthly period cap INR {mandate.period_cap_inr:,.2f}."
            ), {
                "spent_this_period": mandate.spent_this_period_inr,
                "order_amount": order_amount,
                "period_cap": mandate.period_cap_inr
            }

        # Trigger Qualified! Commit state mutation
        mandate.spent_this_period_inr += order_amount
        mandate.execution_count += 1
        mandate.executed_tick_ids.append(tick_id)
        mandate.last_execution_time = now

        latency_us = round((time.perf_counter() - t0) * 1_000_000, 1)

        return True, "TRIGGER_QUALIFIED_FOR_AUTONOMOUS_EXECUTION", {
            "mandate_id": mandate_id,
            "agent_id": mandate.agent_id,
            "user_id": mandate.user_id,
            "order_amount_inr": order_amount,
            "current_price": current_price,
            "tick_id": tick_id,
            "counterparty": mandate.counterparty,
            "payment_rail": mandate.payment_rail,
            "spent_this_period_inr": mandate.spent_this_period_inr,
            "remaining_budget_inr": mandate.period_cap_inr - mandate.spent_this_period_inr,
            "latency_us": latency_us
        }


def get_all_mandates(user_id: Optional[str] = None) -> List[Dict[str, Any]]:
    """Returns all mandates, optionally filtered by user_id."""
    with MANDATE_LOCK:
        mandates = list(MANDATE_REGISTRY.values())
        if user_id:
            mandates = [m for m in mandates if m.user_id == user_id]
        return [m.to_dict() for m in mandates]


def get_mandate_by_id(mandate_id: str) -> Optional[Dict[str, Any]]:
    with MANDATE_LOCK:
        mandate = MANDATE_REGISTRY.get(mandate_id)
        return mandate.to_dict() if mandate else None
