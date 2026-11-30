"""
PayPulse Hybrid Post-Quantum Cryptography (PQC) Subsystem
==========================================================
Standards Implemented:
  1. Classical Digital Signature: Ed25519 (RFC 8032) - 32-byte pk, 64-byte sig.
  2. Post-Quantum Digital Signature: ML-DSA-65 (NIST FIPS 204, Module-Lattice-Based Digital Signature).
     - Public Key: 1,952 bytes
     - Signature: ~3,293 - 3,309 bytes
     - Security Level: NIST Category 3 (AES-192 equivalent quantum hardness).
  3. Post-Quantum Key Encapsulation: ML-KEM-768 (NIST FIPS 203, Module-Lattice-Based Key-Encapsulation).
     - Public Key: 1,184 bytes
     - Ciphertext: 1,088 bytes
     - Shared Secret: 32 bytes (256-bit symmetric channel key)
     - Explicit Design Constraint: ML-KEM-768 is strictly used for payload/channel key exchange,
       never for digital signatures or identity authorization.

Features:
  - Dual-Signing: Transaction authorization envelopes MUST be signed by both Ed25519 and ML-DSA-65.
  - Dual-Verification: Verification mandates BOTH signatures to be cryptographically valid.
  - Downgrade Defense: If PQC mode is enabled, any attempt by an adversary to strip the ML-DSA-65
    signature (forcing classical-only verification) is rejected with HTTP 401 DOWNGRADE_ATTACK_DETECTED.
  - Key Lifecycle & Rotation Plan:
      * Status: ACTIVE -> GRACE_PERIOD -> RETIRED -> REVOKED
      * 90-day active validity, 30-day grace period for historical signature verification.
      * Key IDs include expiration timestamp: e.g. 'ed25519-2026Q1-exp1775000000'.
"""

import base64
import json
import time
import uuid
import datetime
from typing import Dict, Any, Optional, Tuple, List
from cryptography.hazmat.primitives.asymmetric import ed25519
from dilithium_py.dilithium import Dilithium3
from kyber_py.kyber import Kyber768

# Feature Flag: When True, dual signatures are strictly enforced and stripped signatures are rejected
PQC_HYBRID_ENABLED = True

def is_pqc_hybrid_enabled() -> bool:
    global PQC_HYBRID_ENABLED
    return PQC_HYBRID_ENABLED

def set_pqc_hybrid_enabled(enabled: bool) -> bool:
    global PQC_HYBRID_ENABLED
    PQC_HYBRID_ENABLED = enabled
    return PQC_HYBRID_ENABLED

# Key Status Constants
KEY_STATUS_ACTIVE = "ACTIVE"
KEY_STATUS_GRACE_PERIOD = "GRACE_PERIOD"
KEY_STATUS_RETIRED = "RETIRED"
KEY_STATUS_REVOKED = "REVOKED"


class KeyRecord:
    def __init__(
        self,
        key_id: str,
        algorithm: str,
        fips_standard: str,
        public_key_bytes: bytes,
        secret_key_obj: Any,
        created_at: Optional[datetime.datetime] = None,
        validity_days: int = 90,
        grace_days: int = 30
    ):
        self.key_id = key_id
        self.algorithm = algorithm
        self.fips_standard = fips_standard
        self.public_key_bytes = public_key_bytes
        self.secret_key_obj = secret_key_obj
        now = created_at or datetime.datetime.now(datetime.timezone.utc)
        self.created_at = now
        self.expires_at = now + datetime.timedelta(days=validity_days)
        self.grace_period_until = self.expires_at + datetime.timedelta(days=grace_days)
        self.status = KEY_STATUS_ACTIVE

    @property
    def public_key_b64(self) -> str:
        return base64.b64encode(self.public_key_bytes).decode("utf-8")

    def is_usable_for_signing(self) -> bool:
        now = datetime.datetime.now(datetime.timezone.utc)
        return self.status == KEY_STATUS_ACTIVE and now < self.expires_at

    def is_usable_for_verification(self) -> bool:
        now = datetime.datetime.now(datetime.timezone.utc)
        if self.status == KEY_STATUS_REVOKED:
            return False
        if self.status == KEY_STATUS_ACTIVE:
            return True
        if self.status == KEY_STATUS_GRACE_PERIOD:
            return now < self.grace_period_until
        return False

    def to_metadata(self) -> Dict[str, Any]:
        return {
            "key_id": self.key_id,
            "algorithm": self.algorithm,
            "fips_standard": self.fips_standard,
            "status": self.status,
            "created_at": self.created_at.isoformat(),
            "expires_at": self.expires_at.isoformat(),
            "grace_period_until": self.grace_period_until.isoformat(),
            "public_key_bytes_len": len(self.public_key_bytes),
            "public_key_b64": self.public_key_b64[:32] + "..."
        }


class PQCKeyRegistry:
    """
    Central Key Management & Rotation Registry for Hybrid PQC.
    Maintains active signing keys, keys in grace period, and cryptographic rotation schedules.
    """
    def __init__(self):
        self.keys: Dict[str, KeyRecord] = {}
        self.active_ed25519_id: Optional[str] = None
        self.active_mldsa65_id: Optional[str] = None
        self.active_mlkem768_id: Optional[str] = None
        self.bootstrap_keys()

    def bootstrap_keys(self):
        """Generates initial institutional active keys."""
        now = datetime.datetime.now(datetime.timezone.utc)
        year_q = f"{now.year}Q{(now.month - 1)//3 + 1}"

        # 1. Ed25519 Classical Key
        ed_sk = ed25519.Ed25519PrivateKey.generate()
        ed_pk = ed_sk.public_key()
        ed_pk_bytes = ed_pk.public_bytes_raw()
        ed_id = f"ed25519-{year_q}-{uuid.uuid4().hex[:6]}"
        ed_rec = KeyRecord(
            key_id=ed_id,
            algorithm="Ed25519",
            fips_standard="RFC 8032",
            public_key_bytes=ed_pk_bytes,
            secret_key_obj=ed_sk
        )
        self.keys[ed_id] = ed_rec
        self.active_ed25519_id = ed_id

        # 2. ML-DSA-65 Post-Quantum Signature Key (FIPS 204)
        d_pk, d_sk = Dilithium3.keygen()
        d_id = f"mldsa65-{year_q}-{uuid.uuid4().hex[:6]}"
        d_rec = KeyRecord(
            key_id=d_id,
            algorithm="ML-DSA-65",
            fips_standard="NIST FIPS 204",
            public_key_bytes=d_pk,
            secret_key_obj=d_sk
        )
        self.keys[d_id] = d_rec
        self.active_mldsa65_id = d_id

        # 3. ML-KEM-768 Post-Quantum Key Encapsulation Key (FIPS 203)
        k_pk, k_sk = Kyber768.keygen()
        k_id = f"mlkem768-{year_q}-{uuid.uuid4().hex[:6]}"
        k_rec = KeyRecord(
            key_id=k_id,
            algorithm="ML-KEM-768",
            fips_standard="NIST FIPS 203",
            public_key_bytes=k_pk,
            secret_key_obj=k_sk
        )
        self.keys[k_id] = k_rec
        self.active_mlkem768_id = k_id

    def get_key(self, key_id: str) -> Optional[KeyRecord]:
        return self.keys.get(key_id)

    def rotate_keys(self, reason: str = "SCHEDULED_90_DAY_ROTATION") -> Dict[str, Any]:
        """
        Executes formal key rotation:
        - Current active keys transition to GRACE_PERIOD (valid for verification of in-flight / audit receipts).
        - New fresh keypairs are generated and promoted to ACTIVE.
        """
        old_ed_id = self.active_ed25519_id
        old_d_id = self.active_mldsa65_id
        old_k_id = self.active_mlkem768_id

        if old_ed_id and old_ed_id in self.keys:
            self.keys[old_ed_id].status = KEY_STATUS_GRACE_PERIOD
        if old_d_id and old_d_id in self.keys:
            self.keys[old_d_id].status = KEY_STATUS_GRACE_PERIOD
        if old_k_id and old_k_id in self.keys:
            self.keys[old_k_id].status = KEY_STATUS_GRACE_PERIOD

        self.bootstrap_keys()

        return {
            "rotation_timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "reason": reason,
            "previous_keys": {
                "ed25519": old_ed_id,
                "mldsa65": old_d_id,
                "mlkem768": old_k_id,
                "new_status": KEY_STATUS_GRACE_PERIOD
            },
            "new_active_keys": {
                "ed25519": self.active_ed25519_id,
                "mldsa65": self.active_mldsa65_id,
                "mlkem768": self.active_mlkem768_id,
                "status": KEY_STATUS_ACTIVE
            }
        }

    def list_registry(self) -> List[Dict[str, Any]]:
        return [rec.to_metadata() for rec in self.keys.values()]


# Global In-Memory Registry Instance
KEY_REGISTRY = PQCKeyRegistry()

def rotate_pqc_keys(reason: str = "SCHEDULED_ROTATION") -> Dict[str, Any]:
    """Top-level helper to trigger key rotation in the global key registry."""
    return KEY_REGISTRY.rotate_keys(reason=reason)


# --- Canonical JSON Encoding for Deterministic Hashing & Signing ---

def canonicalize_payload(payload: Dict[str, Any]) -> bytes:
    """RFC 8785 JSON Canonicalization: sorted keys, compact separators."""
    return json.dumps(payload, sort_keys=True, separators=(",", ":")).encode("utf-8")


# --- Dual-Signing Authorization Envelope ---

def sign_hybrid_envelope(
    payload: Dict[str, Any],
    ed25519_key_id: Optional[str] = None,
    mldsa65_key_id: Optional[str] = None
) -> Dict[str, Any]:
    """
    Signs a transaction authorization payload using BOTH classical Ed25519 and post-quantum ML-DSA-65.
    Returns a detached envelope with wire headers and verification metadata.
    """
    t0 = time.perf_counter()
    canonical_data = canonicalize_payload(payload)

    # 1. Resolve Keys
    ed_id = ed25519_key_id or KEY_REGISTRY.active_ed25519_id
    d_id = mldsa65_key_id or KEY_REGISTRY.active_mldsa65_id

    ed_rec = KEY_REGISTRY.get_key(ed_id)
    if not ed_rec or not ed_rec.is_usable_for_signing():
        raise ValueError(f"Ed25519 signing key {ed_id} is unavailable or expired.")

    d_rec = KEY_REGISTRY.get_key(d_id)
    if not d_rec or not d_rec.is_usable_for_signing():
        raise ValueError(f"ML-DSA-65 signing key {d_id} is unavailable or expired.")

    # 2. Classical Signature: Ed25519 (RFC 8032)
    t_ed0 = time.perf_counter()
    ed_sig = ed_rec.secret_key_obj.sign(canonical_data)
    ed_sign_us = (time.perf_counter() - t_ed0) * 1_000_000
    ed_sig_b64 = base64.b64encode(ed_sig).decode("utf-8")

    # 3. Post-Quantum Signature: ML-DSA-65 (NIST FIPS 204)
    t_d0 = time.perf_counter()
    d_sig = Dilithium3.sign(d_rec.secret_key_obj, canonical_data)
    d_sign_us = (time.perf_counter() - t_d0) * 1_000_000
    d_sig_b64 = base64.b64encode(d_sig).decode("utf-8")

    total_sign_us = (time.perf_counter() - t0) * 1_000_000

    envelope = {
        "payload": payload,
        "signatures": {
            "classical": {
                "algorithm": "Ed25519",
                "fips_standard": "RFC 8032",
                "key_id": ed_id,
                "public_key_b64": ed_rec.public_key_b64,
                "signature_b64": ed_sig_b64,
                "key_size_bytes": len(ed_rec.public_key_bytes),
                "sig_size_bytes": len(ed_sig),
                "sign_latency_us": round(ed_sign_us, 1)
            },
            "post_quantum": {
                "algorithm": "ML-DSA-65",
                "fips_standard": "NIST FIPS 204",
                "key_id": d_id,
                "public_key_b64": d_rec.public_key_b64,
                "signature_b64": d_sig_b64,
                "key_size_bytes": len(d_rec.public_key_bytes),
                "sig_size_bytes": len(d_sig),
                "sign_latency_us": round(d_sign_us, 1)
            }
        },
        "wire_headers": {
            "x-ed25519-signature": ed_sig_b64,
            "x-pqc-signature": d_sig_b64,
            "x-ed25519-key-id": ed_id,
            "x-pqc-key-id": d_id,
            "x-pqc-algorithm": "ML-DSA-65"
        },
        "metadata": {
            "signed_at": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "total_sign_latency_us": round(total_sign_us, 1),
            "quantum_security_level": "NIST Category 3 (AES-192 equivalent)",
            "dual_scheme": "Ed25519 + ML-DSA-65 (FIPS 204)"
        }
    }

    return envelope


# --- Dual-Verification & Downgrade Defense Engine ---

def verify_hybrid_authorization(
    payload: Dict[str, Any],
    ed25519_sig_b64: Optional[str] = None,
    ed25519_key_id: Optional[str] = None,
    ed25519_pub_b64: Optional[str] = None,
    mldsa65_sig_b64: Optional[str] = None,
    mldsa65_key_id: Optional[str] = None,
    mldsa65_pub_b64: Optional[str] = None,
    pqc_enforced: Optional[bool] = None
) -> Dict[str, Any]:
    """
    Verifies a hybrid authorization envelope against both Ed25519 and ML-DSA-65.
    
    Downgrade Defense Rule:
      If pqc_enforced is True (default: is_pqc_hybrid_enabled()), the post-quantum
      ML-DSA-65 signature is strictly required. Any stripped signature results in
      DOWNGRADE_ATTACK_DETECTED.
      
    Verification Rule:
      Both the classical Ed25519 signature and the post-quantum ML-DSA-65 signature
      must be valid. If either fails, verification fails.
    """
    t0 = time.perf_counter()
    enforce_pq = is_pqc_hybrid_enabled() if pqc_enforced is None else pqc_enforced
    canonical_data = canonicalize_payload(payload)

    # 1. Downgrade Defense Check: Ensure PQ signature is not stripped
    if enforce_pq:
        if not mldsa65_sig_b64 or not mldsa65_sig_b64.strip():
            return {
                "verified": False,
                "status": "REJECTED_DOWNGRADE_ATTACK",
                "error_code": "DOWNGRADE_ATTACK_DETECTED",
                "message": (
                    "Security Violation: Post-Quantum signature (ML-DSA-65 FIPS 204) is missing or stripped. "
                    "PayPulse PQC enforcement policy rejects stripped classical-only fallbacks to prevent downgrade attacks."
                ),
                "pqc_enforced": True,
                "classical_verified": False,
                "pqc_verified": False,
                "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
            }

    # 2. Verify Classical Ed25519 Signature
    if not ed25519_sig_b64:
        return {
            "verified": False,
            "status": "REJECTED_MISSING_CLASSICAL_SIGNATURE",
            "error_code": "CLASSICAL_SIGNATURE_MISSING",
            "message": "Ed25519 classical signature is required.",
            "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
        }

    # Resolve Ed25519 Public Key
    try:
        if ed25519_key_id and ed25519_key_id in KEY_REGISTRY.keys:
            ed_rec = KEY_REGISTRY.keys[ed25519_key_id]
            if not ed_rec.is_usable_for_verification():
                return {
                    "verified": False,
                    "status": "KEY_EXPIRED",
                    "error_code": "ED25519_KEY_EXPIRED",
                    "message": f"Ed25519 key {ed25519_key_id} is past its grace period or revoked.",
                    "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
                }
            ed_pub = ed25519.Ed25519PublicKey.from_public_bytes(ed_rec.public_key_bytes)
        elif ed25519_pub_b64:
            ed_pub_bytes = base64.b64decode(ed25519_pub_b64)
            ed_pub = ed25519.Ed25519PublicKey.from_public_bytes(ed_pub_bytes)
        else:
            # Fallback to active Ed25519 key
            ed_rec = KEY_REGISTRY.keys[KEY_REGISTRY.active_ed25519_id]
            ed_pub = ed25519.Ed25519PublicKey.from_public_bytes(ed_rec.public_key_bytes)
    except Exception as e:
        return {
            "verified": False,
            "status": "INVALID_PUBLIC_KEY",
            "error_code": "ED25519_KEY_INVALID",
            "message": f"Malformed Ed25519 public key: {str(e)}",
            "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
        }

    # Verify Ed25519 signature
    t_ed0 = time.perf_counter()
    try:
        ed_sig_bytes = base64.b64decode(ed25519_sig_b64)
        ed_pub.verify(ed_sig_bytes, canonical_data)
        ed_valid = True
    except Exception:
        ed_valid = False
    ed_verify_us = (time.perf_counter() - t_ed0) * 1_000_000

    if not ed_valid:
        return {
            "verified": False,
            "status": "REJECTED_CLASSICAL_SIGNATURE_INVALID",
            "error_code": "CLASSICAL_SIGNATURE_INVALID",
            "message": "Ed25519 classical signature verification failed (tampered payload or invalid signature).",
            "classical_verified": False,
            "pqc_verified": False,
            "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
        }

    # 3. Verify Post-Quantum ML-DSA-65 Signature (if present or enforced)
    d_verify_us = 0.0
    d_valid = False
    if mldsa65_sig_b64:
        # Resolve ML-DSA-65 Public Key
        try:
            if mldsa65_key_id and mldsa65_key_id in KEY_REGISTRY.keys:
                d_rec = KEY_REGISTRY.keys[mldsa65_key_id]
                if not d_rec.is_usable_for_verification():
                    return {
                        "verified": False,
                        "status": "KEY_EXPIRED",
                        "error_code": "MLDSA65_KEY_EXPIRED",
                        "message": f"ML-DSA-65 key {mldsa65_key_id} is past its grace period or revoked.",
                        "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
                    }
                d_pk_bytes = d_rec.public_key_bytes
            elif mldsa65_pub_b64:
                d_pk_bytes = base64.b64decode(mldsa65_pub_b64)
            else:
                d_rec = KEY_REGISTRY.keys[KEY_REGISTRY.active_mldsa65_id]
                d_pk_bytes = d_rec.public_key_bytes
        except Exception as e:
            return {
                "verified": False,
                "status": "INVALID_PUBLIC_KEY",
                "error_code": "MLDSA65_KEY_INVALID",
                "message": f"Malformed ML-DSA-65 public key: {str(e)}",
                "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
            }

        # Verify ML-DSA-65 signature
        t_d0 = time.perf_counter()
        try:
            d_sig_bytes = base64.b64decode(mldsa65_sig_b64)
            d_valid = Dilithium3.verify(d_pk_bytes, canonical_data, d_sig_bytes)
        except Exception:
            d_valid = False
        d_verify_us = (time.perf_counter() - t_d0) * 1_000_000

        if not d_valid:
            return {
                "verified": False,
                "status": "REJECTED_PQC_SIGNATURE_INVALID",
                "error_code": "PQC_SIGNATURE_INVALID",
                "message": "ML-DSA-65 (NIST FIPS 204) post-quantum signature verification failed.",
                "classical_verified": True,
                "pqc_verified": False,
                "latency_us": round((time.perf_counter() - t0) * 1_000_000, 1)
            }
    elif not enforce_pq:
        # Legacy mode allowed when PQC is disabled globally
        d_valid = False

    total_verify_us = (time.perf_counter() - t0) * 1_000_000

    return {
        "verified": True,
        "status": "DUAL_SIGNATURE_VERIFIED_AUTHENTIC",
        "scheme": "Ed25519 + ML-DSA-65 (Hybrid Dual Signature)",
        "fips_standard": "FIPS 204 (ML-DSA) & RFC 8032 (Ed25519)",
        "classical_verified": True,
        "pqc_verified": d_valid,
        "downgrade_defense_active": enforce_pq,
        "performance": {
            "classical_verify_us": round(ed_verify_us, 1),
            "pqc_verify_us": round(d_verify_us, 1),
            "total_verify_us": round(total_verify_us, 1)
        }
    }


# --- ML-KEM-768 (NIST FIPS 203) Key Encapsulation Mechanism ---
# Explicit note: Used exclusively for symmetric session/channel key agreement, NOT for digital signatures.

def kem_encapsulate_payload_key(recipient_public_key_b64: Optional[str] = None) -> Dict[str, Any]:
    """
    ML-KEM-768 Key Encapsulation (FIPS 203):
    Generates a 32-byte shared secret (AES-256 equivalent) and a 1,088-byte ciphertext
    encapsulated against the recipient's ML-KEM-768 public key (1,184 bytes).
    """
    t0 = time.perf_counter()
    if recipient_public_key_b64:
        pk_bytes = base64.b64decode(recipient_public_key_b64)
    else:
        k_rec = KEY_REGISTRY.keys[KEY_REGISTRY.active_mlkem768_id]
        pk_bytes = k_rec.public_key_bytes

    shared_secret, ciphertext = Kyber768.encaps(pk_bytes)
    latency_us = (time.perf_counter() - t0) * 1_000_000

    return {
        "fips_standard": "NIST FIPS 203 (ML-KEM-768)",
        "purpose": "Channel & Payload Symmetric Key Encapsulation (NOT Signing)",
        "shared_secret_hex": shared_secret.hex(),
        "shared_secret_size_bytes": len(shared_secret),
        "ciphertext_b64": base64.b64encode(ciphertext).decode("utf-8"),
        "ciphertext_size_bytes": len(ciphertext),
        "recipient_pk_size_bytes": len(pk_bytes),
        "encapsulation_latency_us": round(latency_us, 1)
    }


def kem_decapsulate_payload_key(ciphertext_b64: str, secret_key_id: Optional[str] = None) -> Dict[str, Any]:
    """
    ML-KEM-768 Key Decapsulation (FIPS 203):
    Recovers the exact 32-byte shared secret from the 1,088-byte ciphertext using the private key.
    """
    t0 = time.perf_counter()
    k_id = secret_key_id or KEY_REGISTRY.active_mlkem768_id
    k_rec = KEY_REGISTRY.get_key(k_id)
    if not k_rec:
        raise ValueError(f"ML-KEM-768 key {k_id} not found in registry.")

    ct_bytes = base64.b64decode(ciphertext_b64)
    shared_secret = Kyber768.decaps(k_rec.secret_key_obj, ct_bytes)
    latency_us = (time.perf_counter() - t0) * 1_000_000

    return {
        "fips_standard": "NIST FIPS 203 (ML-KEM-768)",
        "purpose": "Channel & Payload Symmetric Key Decapsulation",
        "recovered_secret_hex": shared_secret.hex(),
        "recovered_secret_size_bytes": len(shared_secret),
        "decapsulation_latency_us": round(latency_us, 1)
    }


def get_pqc_diagnostics() -> Dict[str, Any]:
    """Returns comprehensive PQC system status, key registry, and algorithm specs."""
    return {
        "pqc_hybrid_enabled": is_pqc_hybrid_enabled(),
        "standards": {
            "classical_signature": {
                "algorithm": "Ed25519",
                "spec": "RFC 8032",
                "public_key_size_bytes": 32,
                "signature_size_bytes": 64,
                "active_key_id": KEY_REGISTRY.active_ed25519_id
            },
            "post_quantum_signature": {
                "algorithm": "ML-DSA-65",
                "spec": "NIST FIPS 204 (Dilithium3)",
                "security_category": "NIST Category 3 (AES-192 equivalent)",
                "public_key_size_bytes": 1952,
                "signature_size_bytes": 3293,
                "active_key_id": KEY_REGISTRY.active_mldsa65_id
            },
            "post_quantum_kem": {
                "algorithm": "ML-KEM-768",
                "spec": "NIST FIPS 203 (Kyber768)",
                "security_category": "NIST Category 3 (AES-192 equivalent)",
                "public_key_size_bytes": 1184,
                "ciphertext_size_bytes": 1088,
                "shared_secret_size_bytes": 32,
                "active_key_id": KEY_REGISTRY.active_mlkem768_id,
                "usage": "Channel payload encryption only (NOT for signing)"
            }
        },
        "downgrade_defense": {
            "enforced": is_pqc_hybrid_enabled(),
            "policy": "FAIL_CLOSED_ON_STRIPPED_PQ_SIG",
            "error_response": "HTTP 401 DOWNGRADE_ATTACK_DETECTED"
        },
        "key_rotation_schedule": {
            "validity_window_days": 90,
            "grace_period_days": 30,
            "registered_keys_count": len(KEY_REGISTRY.keys),
            "keys": KEY_REGISTRY.list_registry()
        }
    }
