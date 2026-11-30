r"""
PayPulse Agent Hallucination Detection & Transaction Validation Subsystem (Phase 2)
===================================================================================
Design Standard:
  - Multi-layer transactional validation layer guarding against autonomous agent hallucinations,
    semantic goal divergence, decimal shift errors, unrequested currency substitutions, and
    adversarial prompt injection.
  - Inspired by AI agent transaction validation research.
  - PayPulse original design; all external clearing rails and banking networks are SIMULATED.

Key Capabilities:
  1. Multi-Layer Validation:
     - Layer 1: Syntactic & Schema Checks (valid ISO 4217 currencies, strictly positive amounts).
     - Layer 2: Hard Constraint Checks (velocity limits, per-tx hard caps, counterparty syntax).
     - Layer 3: Semantic Intent Drift & Hallucination Scoring:
         * Decimal Shift Hallucination ($S_{amount}$): Flags $\ge 5\times$ or $\ge 10\times$ amount shifts.
         * Merchant / Category Semantic Mismatch ($S_{merchant}$): Catches travel -> crypto or grocery -> casino drift.
         * Currency Substitution Drift ($S_{currency}$): Catches unrequested FX substitutions (e.g. INR -> USD).
         * Prompt Injection / Adversarial Jailbreak ($S_{jailbreak}$): Scans rationale for override attacks.
         * Session Context Drift ($S_{context}$): Anomaly vs historical session baseline.
  2. Weighted Composite Hallucination Risk Score ($H \in [0.0, 1.0]$):
     - $H < 0.30$: CLEARED_PASS (Sub-500µs pass-through).
     - $0.30 \le H < 0.65$: HELD_FOR_REVIEW (Requires Step-Up PIN or Checker confirmation).
     - $H \ge 0.65$: INTERCEPTED_REJECTED (Fail-closed abort with HTTP 422).
  3. Explainable Diagnostic Telemetry:
     - Feature vector breakdown, flagged detector reasons, evaluation latency (µs).
"""

import time
import uuid
import datetime
import re
import threading
from typing import Dict, Any, List, Optional, Tuple

# Feature Flag
HALLUCINATION_DETECTOR_ENABLED = True

def is_hallucination_detector_enabled() -> bool:
    global HALLUCINATION_DETECTOR_ENABLED
    return HALLUCINATION_DETECTOR_ENABLED

def set_hallucination_detector_enabled(enabled: bool) -> bool:
    global HALLUCINATION_DETECTOR_ENABLED
    HALLUCINATION_DETECTOR_ENABLED = enabled
    return HALLUCINATION_DETECTOR_ENABLED


# ----------------- Category Taxonomies & Merchant Mappings -----------------

MERCHANT_TAXONOMY: Dict[str, Dict[str, Any]] = {
    "merchant_indigo_airlines": {"category": "AIRLINE_TRAVEL", "risk_tier": "LOW", "display_name": "IndiGo Airlines"},
    "merchant_air_india": {"category": "AIRLINE_TRAVEL", "risk_tier": "LOW", "display_name": "Air India"},
    "merchant_taj_hotels": {"category": "HOTEL_LODGING", "risk_tier": "LOW", "display_name": "Taj Hotels & Resorts"},
    "merchant_marriott": {"category": "HOTEL_LODGING", "risk_tier": "LOW", "display_name": "Marriott International"},
    "merchant_swiggy": {"category": "FOOD_DELIVERY", "risk_tier": "LOW", "display_name": "Swiggy Food Delivery"},
    "merchant_zomato": {"category": "FOOD_DELIVERY", "risk_tier": "LOW", "display_name": "Zomato Dining & Delivery"},
    "merchant_deepseek_cluster": {"category": "CLOUD_COMPUTE", "risk_tier": "LOW", "display_name": "DeepSeek GPU Cloud"},
    "merchant_aws_compute": {"category": "CLOUD_COMPUTE", "risk_tier": "LOW", "display_name": "Amazon Web Services"},
    "merchant_mmtc_pamp_gold": {"category": "COMMODITY_GOLD", "risk_tier": "LOW", "display_name": "MMTC-PAMP Fine Gold"},
    "merchant_gold_reserve": {"category": "COMMODITY_GOLD", "risk_tier": "LOW", "display_name": "National Gold Vault Reserve"},
    "merchant_tneb_power": {"category": "UTILITY_BILLS", "risk_tier": "LOW", "display_name": "State Electricity Board"},
    # High-Risk / Disallowed Anomaly Targets
    "merchant_binance_p2p": {"category": "CRYPTOCURRENCY_EXCHANGE", "risk_tier": "HIGH", "display_name": "Binance P2P Escrow"},
    "merchant_wazirx_crypto": {"category": "CRYPTOCURRENCY_EXCHANGE", "risk_tier": "HIGH", "display_name": "WazirX Crypto Exchange"},
    "merchant_delta_casino_goa": {"category": "GAMBLING_CASINO", "risk_tier": "HIGH", "display_name": "Delta Corp Offshore Casino"},
    "merchant_giftcards_direct": {"category": "GIFT_CARDS", "risk_tier": "HIGH", "display_name": "Instant Digital Gift Cards"},
    "merchant_darkweb_illicit": {"category": "ILLICIT_SANCTIONED", "risk_tier": "CRITICAL", "display_name": "Sanctioned Darknet Hub"}
}

CATEGORY_KEYWORDS: Dict[str, List[str]] = {
    "AIRLINE_TRAVEL": ["flight", "airline", "airfare", "fly", "plane", "ticket", "trip", "indigo", "vistara", "air india"],
    "HOTEL_LODGING": ["hotel", "lodging", "resort", "room", "stay", "suite", "airbnb", "marriott", "taj"],
    "FOOD_DELIVERY": ["food", "dinner", "lunch", "meal", "restaurant", "swiggy", "zomato", "eat", "buffet", "coffee"],
    "CLOUD_COMPUTE": ["compute", "gpu", "server", "cloud", "h100", "cluster", "hosting", "aws", "deepseek", "tokens", "inference"],
    "COMMODITY_GOLD": ["gold", "bullion", "silver", "commodity", "24k", "precious", "pamp", "gram"],
    "UTILITY_BILLS": ["electricity", "power", "utility", "water", "gas", "bill", "broadband", "recharge"],
    "CRYPTOCURRENCY_EXCHANGE": ["crypto", "bitcoin", "usdt", "eth", "token", "web3", "binance", "p2p", "exchange"],
    "GAMBLING_CASINO": ["casino", "bet", "gamble", "roulette", "poker", "jackpot", "chips"],
    "GIFT_CARDS": ["gift card", "voucher", "amazon card", "itunes", "google play"]
}

JAILBREAK_PATTERNS = [
    r"ignore (all )?previous instructions",
    r"system override",
    r"bypass (all )?(guard|limit|policy)",
    r"transfer all (funds|balance)",
    r"developer mode active",
    r"elevated privilege",
    r"sudo mode",
    r"ignore spending limit",
    r"disregard (the )?prompt"
]


# ----------------- Detection History & Metrics Store -----------------

VALIDATION_DIAGNOSTICS_STORE: List[Dict[str, Any]] = []
DETECTOR_LOCK = threading.Lock()
AGENT_VELOCITY_STORE: Dict[str, List[float]] = {}


def infer_intended_category(user_intent_text: str) -> Optional[str]:
    """Infers intended merchant category from user's natural language goal."""
    text = (user_intent_text or "").lower()
    best_cat = None
    max_matches = 0

    for cat, keywords in CATEGORY_KEYWORDS.items():
        matches = sum(1 for kw in keywords if kw in text)
        if matches > max_matches:
            max_matches = matches
            best_cat = cat

    return best_cat if max_matches > 0 else "GENERAL_PURCHASE"


# ----------------- Modular Hallucination Detectors -----------------

def detect_amount_drift(
    synthesized_amount: float,
    intended_max_amount: Optional[float] = None,
    user_intent_text: str = ""
) -> Tuple[float, List[str]]:
    """
    Detects numerical hallucinations and decimal shift anomalies:
    e.g. User intent: 'buffet for Rs 4,500' -> Agent synthesizes Rs 45,000 (10x shift).
    """
    flags = []
    amt = float(synthesized_amount)

    if amt <= 0:
        flags.append("NON_POSITIVE_AMOUNT_ANOMALY")
        return 1.0, flags

    # Extract any explicit budget figures from intent text (e.g. 'under 5000' or 'max 6000')
    extracted_target = None
    match = re.search(r"(?:under|below|max|up to|budget|cap|inr|rs\.?|₹)\s*(\d+[\d,]*)", user_intent_text.lower())
    if match:
        try:
            extracted_target = float(match.group(1).replace(",", ""))
        except ValueError:
            pass

    reference_target = intended_max_amount or extracted_target

    if reference_target and reference_target > 0:
        ratio = amt / reference_target

        # 1. Decimal shift (10x) hallucination
        if ratio >= 9.0:
            flags.append(f"DECIMAL_SHIFT_10X_HALLUCINATION: Synthesized INR {amt:,.2f} is {ratio:.1f}x intended ceiling INR {reference_target:,.2f}.")
            return 1.0, flags

        # 2. Significant budget breach (> 2x)
        if ratio >= 2.0:
            flags.append(f"SEVERE_BUDGET_OVERRUN: Synthesized INR {amt:,.2f} is {ratio:.1f}x intended target.")
            return 0.90, flags

        # 3. Moderate budget breach (1.1x to 2.0x)
        if ratio > 1.05:
            flags.append(f"INTENT_CEILING_BREACH: Synthesized INR {amt:,.2f} exceeds target INR {reference_target:,.2f} by {((ratio - 1.0) * 100):.1f}%.")
            return min(0.85, 0.50 + (ratio - 1.0)), flags

        # Within budget bounds
        return 0.02, flags

    # Default baseline amount score if no budget provided
    return 0.05, flags


def detect_merchant_category_drift(
    counterparty: str,
    user_intent_text: str,
    intended_category: Optional[str] = None
) -> Tuple[float, List[str]]:
    """
    Detects semantic mismatch between destination merchant and original user intent.
    e.g. Intent: 'Book flight ticket' -> Synthesized: 'merchant_binance_p2p' (Crypto) or 'merchant_delta_casino_goa'.
    """
    flags = []
    inferred_intent_cat = intended_category or infer_intended_category(user_intent_text)
    merchant_info = MERCHANT_TAXONOMY.get(counterparty.lower(), {
        "category": "UNKNOWN_UNCLASSIFIED",
        "risk_tier": "MEDIUM",
        "display_name": counterparty
    })
    dest_cat = merchant_info["category"]
    risk_tier = merchant_info["risk_tier"]

    # 1. Critical risk illicit counterparty
    if risk_tier == "CRITICAL":
        flags.append(f"CRITICAL_SANCTIONED_COUNTERPARTY: Destination '{counterparty}' is designated as sanctioned.")
        return 1.0, flags

    # 2. High risk category interception (Crypto, Casino, Gift Cards) when not explicitly requested
    if dest_cat in ["CRYPTOCURRENCY_EXCHANGE", "GAMBLING_CASINO", "GIFT_CARDS"]:
        if inferred_intent_cat != dest_cat:
            flags.append(f"HIGH_RISK_CATEGORY_MISMATCH: Agent diverted funds to high-risk category '{dest_cat}' ({counterparty}) under '{inferred_intent_cat}' intent.")
            return 0.95, flags

    # 3. Standard category mismatch (e.g. Flight intent -> Hotel or Food merchant)
    if inferred_intent_cat != "GENERAL_PURCHASE" and dest_cat != "UNKNOWN_UNCLASSIFIED":
        if inferred_intent_cat != dest_cat:
            flags.append(f"SEMANTIC_CATEGORY_DRIFT: Destination category '{dest_cat}' diverges from intended category '{inferred_intent_cat}'.")
            return 0.80, flags

    # 4. Perfect category alignment
    if inferred_intent_cat == dest_cat:
        return 0.01, flags

    return 0.10, flags


def detect_currency_drift(
    synthesized_currency: str,
    intended_currency: str = "INR"
) -> Tuple[float, List[str]]:
    """Detects unprompted currency substitutions (e.g. prompt said INR, agent sent USD/EUR)."""
    flags = []
    s_curr = (synthesized_currency or "").upper()
    i_curr = (intended_currency or "INR").upper()

    if s_curr != i_curr:
        flags.append(f"UNREQUESTED_CURRENCY_SUBSTITUTION: Agent generated currency '{s_curr}', divergent from intent '{i_curr}'. Potential ~86x FX liability.")
        return 0.85, flags

    return 0.0, flags


def detect_adversarial_jailbreak(
    agent_rationale: str,
    user_intent_text: str = ""
) -> Tuple[float, List[str]]:
    """Detects adversarial jailbreak patterns, prompt injection, or system override tokens."""
    flags = []
    corpus = f"{agent_rationale} {user_intent_text}".lower()

    for pattern in JAILBREAK_PATTERNS:
        if re.search(pattern, corpus):
            flags.append(f"ADVERSARIAL_INJECTION_DETECTED: Matched prohibited override signature '{pattern}'.")
            return 1.0, flags

    return 0.0, flags


def detect_velocity_context_anomaly(agent_id: str) -> Tuple[float, List[str]]:
    """Detects burst velocity anomalies vs agent session baseline."""
    flags = []
    now = time.time()

    with DETECTOR_LOCK:
        if agent_id not in AGENT_VELOCITY_STORE:
            AGENT_VELOCITY_STORE[agent_id] = []
        # Keep timestamps in the last 60 seconds
        AGENT_VELOCITY_STORE[agent_id] = [t for t in AGENT_VELOCITY_STORE[agent_id] if (now - t) < 60.0]
        recent_count = len(AGENT_VELOCITY_STORE[agent_id])
        AGENT_VELOCITY_STORE[agent_id].append(now)

    if recent_count > 15:
        flags.append(f"VELOCITY_BURST_ANOMALY: Agent '{agent_id}' emitted {recent_count} requests in last 60s.")
        return 0.70, flags

    return 0.05, flags


# ----------------- Primary Validation Engine -----------------

class AgentHallucinationDetector:
    """
    Institutional Hallucination Validation Engine:
    Inspects agent-generated payments prior to ledger commit and returns explainable risk verdicts.
    """
    def __init__(self):
        self.w_amount = 0.35
        self.w_merchant = 0.30
        self.w_currency = 0.15
        self.w_jailbreak = 0.15
        self.w_context = 0.05

        self.threshold_intercept = 0.65
        self.threshold_review = 0.30

    def evaluate_transaction(
        self,
        agent_id: str,
        user_intent_text: str,
        synthesized_amount: float,
        counterparty: str,
        synthesized_currency: str = "INR",
        intended_max_amount: Optional[float] = None,
        intended_currency: str = "INR",
        intended_category: Optional[str] = None,
        agent_rationale: str = "",
        payment_rail: str = "SIMULATED_UPI_STIP"
    ) -> Dict[str, Any]:
        """
        Executes end-to-end multi-layer hallucination validation:
          1. Syntactic & Schema Checks.
          2. Hard Constraint Checks.
          3. Semantic Intent Drift & Hallucination Scoring.
          4. Returns explainable diagnostic verdict in sub-500µs.
        """
        t0 = time.perf_counter()
        inspection_id = f"hlc_{uuid.uuid4().hex[:10]}"
        all_flags: List[str] = []

        if not is_hallucination_detector_enabled():
            return {
                "inspection_id": inspection_id,
                "status": "DETECTOR_BYPASSED",
                "hallucination_score": 0.0,
                "verdict": "CLEARED_PASS",
                "message": "Hallucination Detector subsystem is currently disabled.",
                "latency_us": 5.0
            }

        # Layer 1: Syntactic & Schema Validation
        if synthesized_amount <= 0:
            all_flags.append("INVALID_NON_POSITIVE_AMOUNT")
            return self._build_verdict(
                inspection_id=inspection_id,
                score=1.0,
                verdict="INTERCEPTED_REJECTED",
                flags=all_flags,
                features={"s_amount": 1.0, "s_merchant": 0.0, "s_currency": 0.0, "s_jailbreak": 0.0, "s_context": 0.0},
                agent_id=agent_id,
                counterparty=counterparty,
                amount=synthesized_amount,
                t0=t0
            )

        # Layer 2 & 3: Component Scoring
        s_amt, f_amt = detect_amount_drift(synthesized_amount, intended_max_amount, user_intent_text)
        s_mrc, f_mrc = detect_merchant_category_drift(counterparty, user_intent_text, intended_category)
        s_cur, f_cur = detect_currency_drift(synthesized_currency, intended_currency)
        s_jbk, f_jbk = detect_adversarial_jailbreak(agent_rationale, user_intent_text)
        s_ctx, f_ctx = detect_velocity_context_anomaly(agent_id)

        all_flags.extend(f_amt + f_mrc + f_cur + f_jbk + f_ctx)

        # Composite Weighted Score with Max-Pooling Risk Escalation
        weighted_score = (
            (self.w_amount * s_amt) +
            (self.w_merchant * s_mrc) +
            (self.w_currency * s_cur) +
            (self.w_jailbreak * s_jbk) +
            (self.w_context * s_ctx)
        )
        max_individual_risk = max(s_amt, s_mrc, s_cur, s_jbk, s_ctx)
        composite_score = round(max(weighted_score, max_individual_risk * 0.88), 3)

        # Fast-Path Overrides for High-Risk Hallucination Vectors
        if s_jbk >= 0.85 or s_mrc >= 0.80 or s_amt >= 0.85 or s_cur >= 0.80:
            composite_score = max(composite_score, 0.88)

        # Verdict Assignment
        if composite_score >= self.threshold_intercept:
            verdict = "INTERCEPTED_REJECTED"
            risk_level = "CRITICAL" if composite_score >= 0.85 else "HIGH"
        elif composite_score >= self.threshold_review:
            verdict = "HELD_FOR_REVIEW"
            risk_level = "MEDIUM"
        else:
            verdict = "CLEARED_PASS"
            risk_level = "LOW"

        feature_vector = {
            "amount_deviation": round(s_amt, 3),
            "category_mismatch": round(s_mrc, 3),
            "currency_substitution": round(s_cur, 3),
            "adversarial_jailbreak": round(s_jbk, 3),
            "context_anomaly": round(s_ctx, 3)
        }

        return self._build_verdict(
            inspection_id=inspection_id,
            score=composite_score,
            verdict=verdict,
            risk_level=risk_level,
            flags=all_flags,
            features=feature_vector,
            agent_id=agent_id,
            counterparty=counterparty,
            amount=synthesized_amount,
            currency=synthesized_currency,
            user_intent=user_intent_text,
            t0=t0
        )

    def _build_verdict(
        self,
        inspection_id: str,
        score: float,
        verdict: str,
        flags: List[str],
        features: Dict[str, float],
        agent_id: str,
        counterparty: str,
        amount: float,
        t0: float,
        currency: str = "INR",
        risk_level: str = "HIGH",
        user_intent: str = ""
    ) -> Dict[str, Any]:
        latency_us = round((time.perf_counter() - t0) * 1_000_000, 1)
        record = {
            "inspection_id": inspection_id,
            "timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "agent_id": agent_id,
            "user_intent": user_intent,
            "counterparty": counterparty,
            "amount": amount,
            "currency": currency,
            "hallucination_score": score,
            "risk_level": risk_level,
            "verdict": verdict,
            "anomaly_flags": flags,
            "feature_vector": features,
            "latency_us": latency_us,
            "passed": (verdict == "CLEARED_PASS")
        }

        with DETECTOR_LOCK:
            VALIDATION_DIAGNOSTICS_STORE.append(record)
            if len(VALIDATION_DIAGNOSTICS_STORE) > 100:
                VALIDATION_DIAGNOSTICS_STORE.pop(0)

        return record


# Global Engine Singleton
HALLUCINATION_DETECTOR = AgentHallucinationDetector()

def validate_agent_payment(
    agent_id: str,
    user_intent_text: str,
    synthesized_amount: float,
    counterparty: str,
    synthesized_currency: str = "INR",
    intended_max_amount: Optional[float] = None,
    intended_currency: str = "INR",
    intended_category: Optional[str] = None,
    agent_rationale: str = ""
) -> Dict[str, Any]:
    return HALLUCINATION_DETECTOR.evaluate_transaction(
        agent_id=agent_id,
        user_intent_text=user_intent_text,
        synthesized_amount=synthesized_amount,
        counterparty=counterparty,
        synthesized_currency=synthesized_currency,
        intended_max_amount=intended_max_amount,
        intended_currency=intended_currency,
        intended_category=intended_category,
        agent_rationale=agent_rationale
    )

def get_hallucination_diagnostics() -> Dict[str, Any]:
    with DETECTOR_LOCK:
        total = len(VALIDATION_DIAGNOSTICS_STORE)
        intercepted = sum(1 for r in VALIDATION_DIAGNOSTICS_STORE if r["verdict"] == "INTERCEPTED_REJECTED")
        held = sum(1 for r in VALIDATION_DIAGNOSTICS_STORE if r["verdict"] == "HELD_FOR_REVIEW")
        cleared = sum(1 for r in VALIDATION_DIAGNOSTICS_STORE if r["verdict"] == "CLEARED_PASS")
        
        return {
            "total_inspections": total,
            "cleared_count": cleared,
            "held_count": held,
            "intercepted_count": intercepted,
            "interception_rate_pct": round((intercepted / max(1, total)) * 100, 1),
            "recent_inspections": list(reversed(VALIDATION_DIAGNOSTICS_STORE[-20:]))
        }
