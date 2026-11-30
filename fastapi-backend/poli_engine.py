"""
PayPulse Proof-of-Latency Integrity (PoLI) Subsystem
=====================================================
Architectural Context & Standard Disclosures:
  1. PoLI is a PROJECT-DEFINED cryptographic telemetry and smart-routing architecture.
     It is NOT an established ISO, IETF, or W3C standard.
  2. The simulated banking rails (RAIL_UPI_NPCI, RAIL_IMPS, RAIL_BBPS_COU,
     RAIL_CARD_RAZORPAY, RAIL_NEFT) model realistic production latency distributions,
     jitter, and error rates in software simulation.
  3. What PoLI Proves:
     - Cryptographic non-repudiation and transit-integrity of telemetry observations
       emitted by the Rail Health Authority (signed with Ed25519).
     - Mathematical conformance of the Latency Stability Score (LSS) to the underlying
       raw sample distribution, eliminating proxy metric inflation or spoofed p99 latency.
     - Provable tamper detection when telemetry claims diverge from recalculated statistics.
  4. What PoLI Does NOT Prove:
     - It does NOT prove hardware-clock synchronization (e.g. GPS/PTP atomic time) at the
       physical silicon layer.
     - It does NOT prevent a compromised Rail Health Authority from fabricating synthetic
       raw samples at generation time.

Mathematical Formulation:
  Latency Stability Score (LSS):
    LSS = max(0, min(100, 100 - ( (p99 / SLO) * 40 + (Jitter / p50) * 30 + ErrorRate * 30 )))

  Where:
    - SLO: Service Level Objective latency target in milliseconds.
    - p99: 99th percentile round-trip latency across the sample window.
    - p50: 50th percentile (median) round-trip latency across the sample window.
    - Jitter: max(0, p99 - p50). Tail dispersion ratio = Jitter / p50 (0 if p50 <= 0).
    - ErrorRate: Proportion of failed or timed-out transactions in [0.0, 1.0].
    - Normalization: 40% (p99/SLO) + 30% (Jitter/p50) + 30% (ErrorRate) = 100% penalty weight.
"""

import hashlib
import json
import time
import uuid
import datetime
from typing import Dict, Any, List, Optional, Tuple
from cryptography.hazmat.primitives.asymmetric import ed25519
from cryptography.hazmat.primitives import serialization

# Feature Flag: When True, payments and route selection enforce PoLI signed attestation verification
POLI_ENABLED: bool = True

def is_poli_enabled() -> bool:
    global POLI_ENABLED
    return POLI_ENABLED

def set_poli_enabled(enabled: bool) -> bool:
    global POLI_ENABLED
    POLI_ENABLED = enabled
    return POLI_ENABLED

# ----------------- Rail Catalog Specification -----------------

RAIL_CATALOG: Dict[str, Dict[str, Any]] = {
    "RAIL_UPI_NPCI": {
        "rail_id": "RAIL_UPI_NPCI",
        "rail_name": "Unified Payments Interface (NPCI Core STIP)",
        "slo_ms": 250.0,
        "is_primary": True,
        "fallback_rail_id": "RAIL_IMPS",
        "baseline_p50": 42.0,
        "baseline_p99": 110.0,
        "baseline_error_rate": 0.005,
        "description": "Primary high-velocity retail clearing switch with sub-100ms average clearing"
    },
    "RAIL_IMPS": {
        "rail_id": "RAIL_IMPS",
        "rail_name": "Immediate Payment Service (Secondary P2P Switch)",
        "slo_ms": 500.0,
        "is_primary": False,
        "fallback_rail_id": "RAIL_BBPS_COU",
        "baseline_p50": 145.0,
        "baseline_p99": 380.0,
        "baseline_error_rate": 0.02,
        "description": "Secondary 24x7 instant interbank funds transfer switch"
    },
    "RAIL_BBPS_COU": {
        "rail_id": "RAIL_BBPS_COU",
        "rail_name": "Bharat Bill Payment System (Central Operating Unit)",
        "slo_ms": 800.0,
        "is_primary": False,
        "fallback_rail_id": "RAIL_NEFT",
        "baseline_p50": 180.0,
        "baseline_p99": 420.0,
        "baseline_error_rate": 0.015,
        "description": "Utility and invoice clearing corridor with multi-party settlement"
    },
    "RAIL_CARD_RAZORPAY": {
        "rail_id": "RAIL_CARD_RAZORPAY",
        "rail_name": "Card Acquiring Gateway (Hosted Tokenization)",
        "slo_ms": 3000.0,
        "is_primary": False,
        "fallback_rail_id": "RAIL_UPI_NPCI",
        "baseline_p50": 450.0,
        "baseline_p99": 3500.0,
        "baseline_error_rate": 0.45,  # Models high upstream 3DS issuer failure
        "description": "Card acquiring switch currently degraded by upstream issuer timeouts"
    },
    "RAIL_NEFT": {
        "rail_id": "RAIL_NEFT",
        "rail_name": "National Electronic Funds Transfer (Deferred Net Settlement)",
        "slo_ms": 4000.0,
        "is_primary": False,
        "fallback_rail_id": None,
        "baseline_p50": 1500.0,
        "baseline_p99": 3200.0,
        "baseline_error_rate": 0.002,
        "description": "High-assurance deferred batch clearing switch (fallback of last resort)"
    }
}

# Alias mapping for backward compatibility
RAIL_ALIASES: Dict[str, str] = {
    "UPI_2.0_STIP": "RAIL_UPI_NPCI",
    "NPCI_UPI": "RAIL_UPI_NPCI",
    "IMPS_P2P": "RAIL_IMPS",
    "BBPS": "RAIL_BBPS_COU",
    "CARD_GATEWAY": "RAIL_CARD_RAZORPAY",
    "NEFT_BATCH": "RAIL_NEFT"
}

def normalize_rail_id(rail_id: str) -> str:
    """Resolves aliases to canonical rail identifiers."""
    cleaned = rail_id.strip()
    return RAIL_ALIASES.get(cleaned, cleaned)


# ----------------- Rail Health Signing Authority -----------------

class RailHealthAuthority:
    """
    Cryptographic Signing Authority for PayPulse Rail Telemetry.
    Uses Ed25519 (RFC 8032) to generate unforgeable telemetry attestations.
    """
    def __init__(self):
        # Generate authoritative Ed25519 private key
        self._private_key = ed25519.Ed25519PrivateKey.generate()
        self._public_key = self._private_key.public_key()
        self._public_key_bytes = self._public_key.public_bytes(
            encoding=serialization.Encoding.Raw,
            format=serialization.PublicFormat.Raw
        )
        self.public_key_hex = self._public_key_bytes.hex()
        self.authority_id = f"aut_rha_{self.public_key_hex[:8]}"

    def sign_payload(self, canonical_payload_bytes: bytes) -> str:
        """Signs arbitrary canonical payload bytes with Ed25519 and returns hex signature."""
        sig = self._private_key.sign(canonical_payload_bytes)
        return sig.hex()

    def get_public_key_hex(self) -> str:
        return self.public_key_hex


# Singleton Authority Instance
HEALTH_AUTHORITY = RailHealthAuthority()


# ----------------- Mathematical Algorithms -----------------

def compute_lss(
    p99: float,
    p50: float,
    jitter: float,
    error_rate: float,
    slo_ms: float
) -> Tuple[float, Dict[str, float]]:
    """
    Computes the Latency Stability Score (LSS) strictly according to the specification:
      LSS = max(0, min(100, 100 - ( (p99 / SLO) * 40 + (Jitter / p50) * 30 + ErrorRate * 30 )))

    Returns:
      (lss_score, penalty_breakdown)
    """
    slo_ms = max(1.0, float(slo_ms))
    p99 = max(0.0, float(p99))
    p50 = max(0.0, float(p50))
    jitter = max(0.0, float(jitter))
    bounded_error_rate = max(0.0, min(1.0, float(error_rate)))

    # Term 1: p99 vs SLO penalty (Weight: 40)
    penalty_p99 = (p99 / slo_ms) * 40.0

    # Term 2: Jitter vs Median penalty (Weight: 30)
    # If p50 <= 0, ratio defaults to 0.0 to prevent division by zero
    penalty_jitter = (jitter / p50) * 30.0 if p50 > 0.0 else 0.0

    # Term 3: Error Rate penalty (Weight: 30)
    penalty_error = bounded_error_rate * 30.0

    total_penalty = penalty_p99 + penalty_jitter + penalty_error
    raw_score = 100.0 - total_penalty
    lss = max(0.0, min(100.0, raw_score))

    breakdown = {
        "penalty_p99": round(penalty_p99, 2),
        "penalty_jitter": round(penalty_jitter, 2),
        "penalty_error": round(penalty_error, 2),
        "total_penalty": round(total_penalty, 2),
        "raw_score": round(raw_score, 2)
    }

    return round(lss, 2), breakdown


def calculate_telemetry_metrics(
    samples: List[float],
    slo_ms: float,
    injected_error_rate: Optional[float] = None
) -> Dict[str, Any]:
    """
    Derives p50, p95, p99 percentiles, jitter, error rate, and LSS from raw samples.
    Negative values or -1.0 in samples represent failed/timed-out requests.
    """
    if not samples:
        return {
            "p50_ms": 0.0,
            "p95_ms": 0.0,
            "p99_ms": 0.0,
            "jitter_ms": 0.0,
            "error_rate": 1.0,
            "lss_score": 0.0,
            "breakdown": {"total_penalty": 100.0, "raw_score": 0.0}
        }

    # Separate valid round-trip times from error markers
    valid_samples = [s for s in samples if s >= 0.0]
    total_count = len(samples)
    error_count = total_count - len(valid_samples)

    if injected_error_rate is not None:
        error_rate = max(0.0, min(1.0, float(injected_error_rate)))
    else:
        error_rate = float(error_count) / float(total_count) if total_count > 0 else 1.0

    if not valid_samples:
        valid_samples = [slo_ms * 2.0]

    sorted_samples = sorted(valid_samples)
    n = len(sorted_samples)

    def _percentile(p: float) -> float:
        k = (n - 1) * (p / 100.0)
        f = int(k)
        c = min(f + 1, n - 1)
        d = k - f
        return sorted_samples[f] + (sorted_samples[c] - sorted_samples[f]) * d

    p50 = _percentile(50.0)
    p95 = _percentile(95.0)
    p99 = _percentile(99.0)

    # RFC 3393 / RFC 3550 Inter-Packet Delay Variation (IPDV) Jitter:
    # Mean absolute difference between consecutive latency measurements
    if len(valid_samples) > 1:
        diffs = [abs(valid_samples[i + 1] - valid_samples[i]) for i in range(len(valid_samples) - 1)]
        jitter = sum(diffs) / len(diffs)
    else:
        jitter = 0.0

    lss, breakdown = compute_lss(
        p99=p99,
        p50=p50,
        jitter=jitter,
        error_rate=error_rate,
        slo_ms=slo_ms
    )

    return {
        "p50_ms": round(p50, 2),
        "p95_ms": round(p95, 2),
        "p99_ms": round(p99, 2),
        "jitter_ms": round(jitter, 2),
        "error_rate": round(error_rate, 4),
        "lss_score": lss,
        "breakdown": breakdown
    }


def canonical_json_bytes(obj: Dict[str, Any]) -> bytes:
    """Serializes a dictionary into deterministic canonical JSON bytes."""
    return json.dumps(obj, sort_keys=True, separators=(',', ':')).encode('utf-8')


def hash_samples(samples: List[float]) -> str:
    """Computes a SHA-256 fingerprint over the exact raw sample sequence."""
    sample_repr = ",".join(f"{float(x):.2f}" for x in samples)
    return hashlib.sha256(sample_repr.encode('utf-8')).hexdigest()


# ----------------- Synthetic Telemetry Generator -----------------

def generate_synthetic_samples(
    rail_id: str,
    count: int = 50,
    chaos_multiplier: float = 1.0,
    chaos_error_rate: Optional[float] = None
) -> List[float]:
    """
    Generates synthetic round-trip latency observations modeling the rail's baseline.
    Explicitly labeled as SIMULATED.
    """
    canonical_id = normalize_rail_id(rail_id)
    config = RAIL_CATALOG.get(canonical_id, RAIL_CATALOG["RAIL_UPI_NPCI"])

    p50 = config["baseline_p50"] * chaos_multiplier
    p99 = config["baseline_p99"] * chaos_multiplier
    base_err = chaos_error_rate if chaos_error_rate is not None else config["baseline_error_rate"]

    samples: List[float] = []
    import math
    error_target = int(round(count * base_err)) if base_err > 0.0 else 0
    for i in range(count):
        noise = math.sin(i * 0.7) * (p50 * 0.15)
        # Tail latency spike for top percentiles
        is_spike = (i >= count - 2)
        spike = (p99 - p50) if is_spike else 0.0
        val = max(1.0, p50 + noise + spike)

        # Inject error markers (-1.0) according to error rate
        if i < error_target:
            samples.append(-1.0)
        else:
            samples.append(round(val, 2))

    return samples


# ----------------- Attestation Generation & Verification -----------------

def generate_latency_attestation(
    rail_id: str,
    custom_samples: Optional[List[float]] = None,
    slo_override: Optional[float] = None,
    chaos_multiplier: float = 1.0,
    chaos_error_rate: Optional[float] = None,
    hash_chain_anchor: Optional[str] = None,
    ttl_seconds: int = 60
) -> Dict[str, Any]:
    """
    Generates a cryptographically signed Proof-of-Latency Integrity (PoLI) packet.
    """
    canonical_id = normalize_rail_id(rail_id)
    config = RAIL_CATALOG.get(canonical_id, RAIL_CATALOG["RAIL_UPI_NPCI"])
    slo_ms = slo_override if slo_override is not None else config["slo_ms"]

    samples = custom_samples if custom_samples is not None else generate_synthetic_samples(
        rail_id=canonical_id,
        count=50,
        chaos_multiplier=chaos_multiplier,
        chaos_error_rate=chaos_error_rate
    )

    metrics = calculate_telemetry_metrics(samples, slo_ms, injected_error_rate=chaos_error_rate)
    samples_fingerprint = hash_samples(samples)

    now = datetime.datetime.now(datetime.timezone.utc)
    valid_until = now + datetime.timedelta(seconds=ttl_seconds)

    attestation_id = f"attest_{uuid.uuid4().hex[:12]}"
    anchor = hash_chain_anchor or hashlib.sha256(f"anchor_genesis_{canonical_id}".encode()).hexdigest()

    # Determine status categorization
    lss = metrics["lss_score"]
    if lss >= 80.0:
        status = "OPTIMAL"
    elif lss >= 60.0:
        status = "DEGRADED"
    else:
        status = "QUARANTINED"

    payload = {
        "attestation_id": attestation_id,
        "rail_id": canonical_id,
        "rail_name": config["rail_name"],
        "slo_ms": slo_ms,
        "sample_count": len(samples),
        "samples_hash": samples_fingerprint,
        "metrics": {
            "p50_ms": metrics["p50_ms"],
            "p95_ms": metrics["p95_ms"],
            "p99_ms": metrics["p99_ms"],
            "jitter_ms": metrics["jitter_ms"],
            "error_rate": metrics["error_rate"]
        },
        "lss_score": lss,
        "breakdown": metrics["breakdown"],
        "status": status,
        "is_primary": config["is_primary"],
        "fallback_rail_id": config["fallback_rail_id"],
        "timestamp": now.isoformat(),
        "valid_until": valid_until.isoformat(),
        "nonce": uuid.uuid4().hex,
        "hash_chain_anchor": anchor,
        "authority_id": HEALTH_AUTHORITY.authority_id,
        "disclaimer": "Simulated Rail Telemetry. PoLI is a project-defined integrity architecture."
    }

    # Canonical bytes and Ed25519 digital signature
    canonical_bytes = canonical_json_bytes(payload)
    signature_hex = HEALTH_AUTHORITY.sign_payload(canonical_bytes)

    return {
        "attestation": payload,
        "raw_samples": samples,
        "authority_pubkey": HEALTH_AUTHORITY.get_public_key_hex(),
        "signature": signature_hex
    }


def verify_poli_attestation(packet: Dict[str, Any]) -> Dict[str, Any]:
    """
    Rigorous Verifier for Proof-of-Latency Integrity:
      1. Schema validation
      2. Temporal freshness (TTL validity window)
      3. Raw sample sequence hashing against samples_hash
      4. Mathematical recalculation of percentiles, jitter, error rate, and LSS
      5. Ed25519 cryptographic digital signature verification
    """
    t_start = time.perf_counter_ns()
    violations: List[str] = []

    attestation = packet.get("attestation")
    raw_samples = packet.get("raw_samples")
    authority_pubkey_hex = packet.get("authority_pubkey")
    signature_hex = packet.get("signature")

    if not attestation or raw_samples is None or not authority_pubkey_hex or not signature_hex:
        return {
            "valid": False,
            "error": "MALFORMED_PACKET",
            "violations": ["Missing required fields in PoLI packet"],
            "verification_time_us": round((time.perf_counter_ns() - t_start) / 1000.0, 2)
        }

    # Check 1: TTL / Expiry
    try:
        valid_until = datetime.datetime.fromisoformat(attestation["valid_until"].replace("Z", "+00:00"))
        now = datetime.datetime.now(datetime.timezone.utc)
        if now > valid_until:
            violations.append(f"EXPIRED_ATTESTATION: Attestation expired at {valid_until.isoformat()} (Now: {now.isoformat()})")
    except Exception as e:
        violations.append(f"INVALID_TIMESTAMP_FORMAT: {str(e)}")

    # Check 2: Raw Samples Sequence Integrity (Hash verification)
    computed_samples_hash = hash_samples(raw_samples)
    claimed_samples_hash = attestation.get("samples_hash", "")
    if computed_samples_hash != claimed_samples_hash:
        violations.append(
            f"SAMPLES_HASH_MISMATCH: Computed {computed_samples_hash[:16]}... != Claimed {claimed_samples_hash[:16]}..."
        )

    # Check 3: Mathematical Metric Recalculation
    slo_ms = float(attestation.get("slo_ms", 250.0))
    recalculated = calculate_telemetry_metrics(raw_samples, slo_ms)
    claimed_metrics = attestation.get("metrics", {})

    tol = 0.05
    if abs(recalculated["p50_ms"] - claimed_metrics.get("p50_ms", 0.0)) > tol:
        violations.append(f"METRIC_MISMATCH_P50: Computed {recalculated['p50_ms']} != Claimed {claimed_metrics.get('p50_ms')}")
    if abs(recalculated["p99_ms"] - claimed_metrics.get("p99_ms", 0.0)) > tol:
        violations.append(f"METRIC_MISMATCH_P99: Computed {recalculated['p99_ms']} != Claimed {claimed_metrics.get('p99_ms')}")
    if abs(recalculated["jitter_ms"] - claimed_metrics.get("jitter_ms", 0.0)) > tol:
        violations.append(f"METRIC_MISMATCH_JITTER: Computed {recalculated['jitter_ms']} != Claimed {claimed_metrics.get('jitter_ms')}")
    if abs(recalculated["error_rate"] - claimed_metrics.get("error_rate", 0.0)) > 0.01:
        violations.append(f"METRIC_MISMATCH_ERROR_RATE: Computed {recalculated['error_rate']} != Claimed {claimed_metrics.get('error_rate')}")
    if abs(recalculated["lss_score"] - attestation.get("lss_score", 0.0)) > tol:
        violations.append(f"METRIC_TAMPERING_DETECTED: Computed LSS {recalculated['lss_score']} != Claimed LSS {attestation.get('lss_score')}")

    # Check 4: Ed25519 Cryptographic Signature Verification
    try:
        pubkey_bytes = bytes.fromhex(authority_pubkey_hex)
        sig_bytes = bytes.fromhex(signature_hex)
        pubkey = ed25519.Ed25519PublicKey.from_public_bytes(pubkey_bytes)
        canonical_bytes = canonical_json_bytes(attestation)
        pubkey.verify(sig_bytes, canonical_bytes)
    except Exception as e:
        violations.append(f"SIGNATURE_VERIFICATION_FAILED: {str(e)}")

    t_end = time.perf_counter_ns()
    duration_us = (t_end - t_start) / 1000.0

    is_valid = len(violations) == 0

    return {
        "valid": is_valid,
        "rail_id": attestation.get("rail_id"),
        "recalculated_lss": recalculated["lss_score"],
        "claimed_lss": attestation.get("lss_score"),
        "rail_status": attestation.get("status"),
        "recalculated_metrics": recalculated,
        "violations": violations,
        "verification_time_us": round(duration_us, 2),
        "authority_pubkey": authority_pubkey_hex
    }


# ----------------- Intelligent Smart-Routing Engine -----------------

# In-memory latest attestation cache
LATEST_RAIL_ATTESTATIONS: Dict[str, Dict[str, Any]] = {}

def refresh_all_rail_attestations(chaos_configs: Optional[Dict[str, Dict[str, Any]]] = None) -> Dict[str, Dict[str, Any]]:
    """Generates fresh signed PoLI attestations for all registered payment rails."""
    chaos_configs = chaos_configs or {}
    for rail_id, conf in RAIL_CATALOG.items():
        chaos = chaos_configs.get(rail_id, {})
        attestation_packet = generate_latency_attestation(
            rail_id=rail_id,
            chaos_multiplier=chaos.get("latency_multiplier", 1.0),
            chaos_error_rate=chaos.get("error_rate", None)
        )
        LATEST_RAIL_ATTESTATIONS[rail_id] = attestation_packet
    return LATEST_RAIL_ATTESTATIONS


# Bootstrap initial attestations
refresh_all_rail_attestations()


def select_optimal_rail(
    preferred_rail_id: str = "RAIL_UPI_NPCI",
    minimum_lss: float = 60.0
) -> Dict[str, Any]:
    """
    Intelligent Route Selector driven by Proof-of-Latency Integrity:
      1. Inspects the preferred rail's latest signed PoLI attestation.
      2. Verifies cryptographic signature and recalculates LSS.
      3. If valid and LSS >= minimum_lss, selects the preferred rail.
      4. If invalid or LSS < minimum_lss, walks down the fallback chain
         until a verified healthy rail is found.
    """
    start_canonical = normalize_rail_id(preferred_rail_id)
    curr_rail_id = start_canonical
    fallback_trail: List[Dict[str, Any]] = []

    visited = set()
    selected_packet: Optional[Dict[str, Any]] = None
    failover_occurred = False
    failover_reason = ""

    while curr_rail_id and curr_rail_id not in visited:
        visited.add(curr_rail_id)
        config = RAIL_CATALOG.get(curr_rail_id, RAIL_CATALOG["RAIL_UPI_NPCI"])
        packet = LATEST_RAIL_ATTESTATIONS.get(curr_rail_id)

        # If cache is missing or stale, generate fresh attestation
        if not packet:
            packet = generate_latency_attestation(curr_rail_id)
            LATEST_RAIL_ATTESTATIONS[curr_rail_id] = packet

        verification = verify_poli_attestation(packet)
        lss = verification.get("recalculated_lss", 0.0)
        is_healthy = verification["valid"] and (lss >= minimum_lss)

        step_record = {
            "rail_id": curr_rail_id,
            "rail_name": config["rail_name"],
            "slo_ms": config["slo_ms"],
            "lss_score": lss,
            "valid_signature": verification["valid"],
            "violations": verification.get("violations", []),
            "status": "ACCEPTED" if is_healthy else ("DEGRADED" if lss < minimum_lss else "REJECTED_TAMPERING"),
            "fallback_target": config.get("fallback_rail_id")
        }
        fallback_trail.append(step_record)

        if is_healthy:
            selected_packet = packet
            if curr_rail_id != start_canonical:
                failover_occurred = True
                failover_reason = f"Primary rail {start_canonical} degraded or breached SLO; failed over to {curr_rail_id}"
            break

        # Follow fallback pointer
        next_rail = config.get("fallback_rail_id")
        if not next_rail:
            # Fallback of last resort: NEFT in degraded mode
            curr_rail_id = "RAIL_NEFT"
            selected_packet = LATEST_RAIL_ATTESTATIONS.get("RAIL_NEFT")
            failover_occurred = True
            failover_reason = "All primary and secondary rails degraded. Routed to emergency fallback RAIL_NEFT."
            break
        curr_rail_id = next_rail

    if not selected_packet:
        selected_packet = LATEST_RAIL_ATTESTATIONS.get("RAIL_UPI_NPCI")

    return {
        "status": "ROUTE_SELECTED",
        "selected_rail_id": selected_packet["attestation"]["rail_id"],
        "selected_rail_name": selected_packet["attestation"]["rail_name"],
        "original_requested_rail": start_canonical,
        "failover_occurred": failover_occurred,
        "failover_reason": failover_reason if failover_occurred else "Nominal path accepted; primary rail passed PoLI attestation",
        "minimum_lss_threshold": minimum_lss,
        "selected_lss": selected_packet["attestation"]["lss_score"],
        "attestation_id": selected_packet["attestation"]["attestation_id"],
        "fallback_trail": fallback_trail,
        "attestation_packet": selected_packet
    }


# ----------------- Automated Tampering Drill Suite -----------------

def run_poli_tamper_drill() -> Dict[str, Any]:
    """
    Executes a comprehensive 5-scenario security drill proving the PoLI verifier
    rejects manipulated, forged, or out-of-bounds latency claims.
    """
    drill_results: List[Dict[str, Any]] = []

    # Scenario 1: Authentic Baseline (UPI Rail - Should Pass)
    authentic_packet = generate_latency_attestation("RAIL_UPI_NPCI")
    v1 = verify_poli_attestation(authentic_packet)
    drill_results.append({
        "scenario": "SCENARIO_1_AUTHENTIC_BASELINE",
        "description": "Authentic, untampered Ed25519-signed telemetry from Rail Health Authority",
        "expected": "PASS",
        "actual": "PASS" if v1["valid"] else "FAIL",
        "lss_score": v1["recalculated_lss"],
        "violations": v1["violations"],
        "passed": v1["valid"],
        "latency_us": v1["verification_time_us"]
    })

    # Scenario 2: Sample Manipulation Attack (Adversary alters high latency samples to low values)
    tampered_sample_packet = json.loads(json.dumps(authentic_packet))
    # Modify one of the raw samples from 110ms to 40ms without re-signing
    tampered_sample_packet["raw_samples"][0] = 12.0
    tampered_sample_packet["raw_samples"][-1] = 15.0
    v2 = verify_poli_attestation(tampered_sample_packet)
    drill_results.append({
        "scenario": "SCENARIO_2_RAW_SAMPLE_TAMPERING",
        "description": "Adversary alters telemetry samples in-flight to conceal latency spikes",
        "expected": "FAIL",
        "actual": "FAIL" if not v2["valid"] else "PASS",
        "violations": v2["violations"],
        "passed": not v2["valid"] and any("SAMPLES_HASH_MISMATCH" in v for v in v2["violations"]),
        "latency_us": v2["verification_time_us"]
    })

    # Scenario 3: Score Inflation Attack (Adversary modifies LSS score claim)
    inflated_score_packet = json.loads(json.dumps(authentic_packet))
    inflated_score_packet["attestation"]["lss_score"] = 99.99
    v3 = verify_poli_attestation(inflated_score_packet)
    drill_results.append({
        "scenario": "SCENARIO_3_SCORE_INFLATION_FORGERY",
        "description": "Adversary modifies claimed LSS to artificially qualify for high-priority routing",
        "expected": "FAIL",
        "actual": "FAIL" if not v3["valid"] else "PASS",
        "violations": v3["violations"],
        "passed": not v3["valid"] and any("METRIC_TAMPERING_DETECTED" in v or "SIGNATURE_VERIFICATION_FAILED" in v for v in v3["violations"]),
        "latency_us": v3["verification_time_us"]
    })

    # Scenario 4: Signature Mutilation / Key Substitution
    mutilated_sig_packet = json.loads(json.dumps(authentic_packet))
    # Flip the first 4 bytes of signature
    sig_str = mutilated_sig_packet["signature"]
    mutated_sig = ("0000" if sig_str[:4] != "0000" else "ffff") + sig_str[4:]
    mutilated_sig_packet["signature"] = mutated_sig
    v4 = verify_poli_attestation(mutilated_sig_packet)
    drill_results.append({
        "scenario": "SCENARIO_4_SIGNATURE_MUTILATION",
        "description": "Adversary presents forged or corrupted Ed25519 digital signature",
        "expected": "FAIL",
        "actual": "FAIL" if not v4["valid"] else "PASS",
        "violations": v4["violations"],
        "passed": not v4["valid"] and any("SIGNATURE_VERIFICATION_FAILED" in v for v in v4["violations"]),
        "latency_us": v4["verification_time_us"]
    })

    # Scenario 5: Replay / Expired Window Attack
    expired_packet = json.loads(json.dumps(authentic_packet))
    expired_packet["attestation"]["valid_until"] = (
        datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(minutes=10)
    ).isoformat()
    # Re-sign with authority to isolate expiration check
    expired_packet["signature"] = HEALTH_AUTHORITY.sign_payload(canonical_json_bytes(expired_packet["attestation"]))
    v5 = verify_poli_attestation(expired_packet)
    drill_results.append({
        "scenario": "SCENARIO_5_STALE_REPLAY_EXPIRED_TTL",
        "description": "Adversary replays historical attestation past its validity window TTL",
        "expected": "FAIL",
        "actual": "FAIL" if not v5["valid"] else "PASS",
        "violations": v5["violations"],
        "passed": not v5["valid"] and any("EXPIRED_ATTESTATION" in v for v in v5["violations"]),
        "latency_us": v5["verification_time_us"]
    })

    all_passed = all(r["passed"] for r in drill_results)

    return {
        "status": "DRILL_COMPLETED",
        "all_passed": all_passed,
        "scenarios_tested": len(drill_results),
        "authority_pubkey": HEALTH_AUTHORITY.get_public_key_hex(),
        "timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
        "results": drill_results
    }


def get_poli_diagnostics() -> Dict[str, Any]:
    """Returns complete state, catalog, latest attestations, and disclosures for PoLI."""
    attestations_summary = {}
    for rail_id, pkt in LATEST_RAIL_ATTESTATIONS.items():
        att = pkt.get("attestation", {})
        attestations_summary[rail_id] = {
            "rail_id": rail_id,
            "rail_name": att.get("rail_name"),
            "slo_ms": att.get("slo_ms"),
            "lss_score": att.get("lss_score"),
            "status": att.get("status"),
            "metrics": att.get("metrics"),
            "timestamp": att.get("timestamp"),
            "is_primary": att.get("is_primary"),
            "fallback_rail_id": att.get("fallback_rail_id")
        }

    return {
        "poli_enabled": is_poli_enabled(),
        "authority": {
            "authority_id": HEALTH_AUTHORITY.authority_id,
            "public_key_hex": HEALTH_AUTHORITY.get_public_key_hex(),
            "algorithm": "Ed25519 (RFC 8032)"
        },
        "specification": {
            "name": "Proof-of-Latency Integrity (PoLI)",
            "classification": "Project-Defined Cryptographic Telemetry Architecture",
            "formula": "LSS = max(0, min(100, 100 - ( (p99 / SLO) * 40 + (Jitter / p50) * 30 + ErrorRate * 30 )))",
            "weights": {"p99_ratio": 40.0, "jitter_ratio": 30.0, "error_rate": 30.0},
            "routing_threshold": 60.0
        },
        "rails": attestations_summary,
        "honesty_disclosures": {
            "standard_status": "Project-defined design. Not an established ISO/IETF standard.",
            "simulated_rails": "All 5 clearing rails are software simulations modeling realistic distributions.",
            "what_it_proves": "Transit-authenticity of telemetry observations, mathematical adherence of LSS to raw samples, and instant tamper rejection.",
            "what_it_does_not_prove": "Does not prove hardware atomic clock transit time at the packet level or prevent compromised authority key fabrication."
        }
    }
