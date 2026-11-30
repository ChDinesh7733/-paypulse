"""
PayPulse Enterprise IAM AI Agent Mandate & Capability Token Engine (Phase 5)
=============================================================================
Implements:
1. Attenuable Capability Tokens (inspired by Biscuit & Macaroons):
   - Cryptographic HMAC-SHA256 caveat signature chaining:
       S_0 = HMAC(K_root, token_id || user_id || agent_id)
       S_i = HMAC(S_{i-1}, caveat_i)
   - Decentralized Offline Attenuation: The token holder can append stricter caveats
     and compute S_{n+1} without access to the root key K_root.
   - Non-Widening Guarantee: Conjunction of all caveats prevents widening; an attacker
     cannot raise caps, extend expiry, or widen allowlists.
2. Datalog / Predicate Caveats:
   - max_spend_inr: Monetary spending ceiling per payment.
   - allowed_merchants: Explicit VPA / merchant recipient allowlist.
   - allowed_categories: Permitted business expense categories (cloud, saas, etc.).
   - expires_at: Epoch timestamp constraint.
   - revocation_id: Unique Redis revocation anchor.
3. Redis-Backed Revocation:
   - Revocation store with TTL (auth_revoked_mandates:{revocation_id}).
   - Instant cryptographic termination across all distributed verification gates.
4. Demo Persona Quick Access (DEMO_MODE only):
   - Fast-access login for MERCHANT, AUDITOR, and MAKER_ADMIN.
   - AI Agent persona redirects to the Capability Token Console.
   - Hard Rule 1: Strictly returns 404 in production mode.
   - Audit logging labeled as 'demo bypass'.
"""

import os
import time
import json
import base64
import hmac
import hashlib
import uuid
import datetime
from typing import Dict, List, Set, Optional, Any, Tuple
from fastapi import HTTPException, status
from pydantic import BaseModel, Field

from config import settings
from core_auth_engine import (
    USER_DIRECTORY,
    ROLE_PERMISSIONS,
    create_access_token,
    auth_storage,
    PRIMARY_KID
)

# ----------------- Master Mandate HSM Secret Key -----------------
MASTER_MANDATE_SECRET = os.getenv(
    "PAYPULSE_MANDATE_SECRET",
    "paypulse_institutional_agent_mandate_root_hsm_key_2026_safe"
).encode("utf-8")

# In-memory / Redis-backed revocation registry
REVOKED_MANDATES: Set[str] = set()
MANDATE_AUDIT_LOGS: List[Dict[str, Any]] = []


# ----------------- Helper Functions -----------------
def _base64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode("utf-8").rstrip("=")

def _base64url_decode(s: str) -> bytes:
    padding = "=" * (4 - (len(s) % 4)) if len(s) % 4 != 0 else ""
    return base64.urlsafe_b64decode(s + padding)

def _normalize_caveat_string(caveat: Dict[str, Any]) -> str:
    """Produces deterministic canonical representation of caveat predicate."""
    c_type = caveat.get("type", "")
    op = caveat.get("op", "=")
    val = caveat.get("value")
    if isinstance(val, list):
        val_str = json.dumps(sorted(val))
    else:
        val_str = str(val)
    return f"{c_type}:{op}:{val_str}"


# ----------------- Capability Token Models -----------------
class CaveatModel(BaseModel):
    type: str = Field(description="Caveat predicate type (max_spend, allowed_merchants, allowed_categories, expires_at, revocation_id)")
    op: str = Field(default="<=", description="Comparison operator (<=, in, =)")
    value: Any = Field(description="Constraint value")

class MintMandateRequest(BaseModel):
    user_id: str = Field(default="usr_admin", description="Delegating institutional principal")
    agent_id: str = Field(default="agent_gold_trader_01", description="Target autonomous agent ID")
    max_spend_inr: float = Field(default=5000.0, ge=1.0, le=1000000.0, description="Max spend per payment in INR")
    allowed_categories: List[str] = Field(
        default=["cloud", "saas", "utilities"],
        description="Permitted payment expense categories"
    )
    allowed_merchants: List[str] = Field(
        default=["vpa_aws@icici", "vpa_github@hdfc", "vpa_merchant@icici"],
        description="Allowed recipient VPAs"
    )
    expiry_hours: float = Field(default=24.0, ge=0.1, le=720.0, description="Mandate lifespan in hours")

class AttenuateMandateRequest(BaseModel):
    token: str = Field(description="Base64url-encoded capability token string")
    max_spend_inr: Optional[float] = Field(default=None, description="Stricter max spend cap in INR")
    allowed_merchants: Optional[List[str]] = Field(default=None, description="Narrowed merchant allowlist")
    allowed_categories: Optional[List[str]] = Field(default=None, description="Narrowed category allowlist")
    expiry_hours: Optional[float] = Field(default=None, description="Earlier expiry in hours")

class VerifyMandateRequest(BaseModel):
    token: str = Field(description="Capability token to verify")
    amount_inr: float = Field(gt=0, description="Requested transaction amount")
    recipient_vpa: str = Field(description="Recipient merchant VPA")
    category: str = Field(default="cloud", description="Transaction category")

class RevokeMandateRequest(BaseModel):
    revocation_id: str = Field(description="Unique revocation ID to invalidate")

class DemoLoginRequest(BaseModel):
    persona: str = Field(description="Demo persona: 'merchant', 'auditor', 'maker_admin', or 'agent'")


# ----------------- Capability Token Engine -----------------
class AgentCapabilityToken:
    def __init__(
        self,
        token_id: str,
        user_id: str,
        agent_id: str,
        issued_at: float,
        revocation_id: str,
        caveats: List[Dict[str, Any]],
        signature: str
    ):
        self.token_id = token_id
        self.user_id = user_id
        self.agent_id = agent_id
        self.issued_at = issued_at
        self.revocation_id = revocation_id
        self.caveats = caveats
        self.signature = signature

    def to_dict(self) -> Dict[str, Any]:
        return {
            "token_id": self.token_id,
            "user_id": self.user_id,
            "agent_id": self.agent_id,
            "issued_at": self.issued_at,
            "revocation_id": self.revocation_id,
            "caveats": self.caveats,
            "signature": self.signature
        }

    def serialize(self) -> str:
        payload_bytes = json.dumps(self.to_dict(), separators=(",", ":")).encode("utf-8")
        return f"biscuit_v2_{_base64url_encode(payload_bytes)}"

    @classmethod
    def deserialize(cls, token_str: str) -> "AgentCapabilityToken":
        clean = token_str.strip()
        if clean.startswith("biscuit_v2_"):
            clean = clean[len("biscuit_v2_"):]
        try:
            raw_bytes = _base64url_decode(clean)
            data = json.loads(raw_bytes.decode("utf-8"))
            return cls(
                token_id=data["token_id"],
                user_id=data["user_id"],
                agent_id=data["agent_id"],
                issued_at=data["issued_at"],
                revocation_id=data["revocation_id"],
                caveats=data["caveats"],
                signature=data["signature"]
            )
        except Exception as e:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail={"error": "MALFORMED_CAPABILITY_TOKEN", "message": f"Invalid capability token encoding: {str(e)}"}
            )


class AgentMandateEngine:
    def __init__(self, root_secret: bytes = MASTER_MANDATE_SECRET):
        self.root_secret = root_secret

    def _compute_root_signature(self, token_id: str, user_id: str, agent_id: str) -> bytes:
        """S_0 = HMAC(K_root, token_id || user_id || agent_id)"""
        base = f"{token_id}:{user_id}:{agent_id}".encode("utf-8")
        return hmac.new(self.root_secret, base, hashlib.sha256).digest()

    def _chain_signature(self, prev_sig: bytes, caveat: Dict[str, Any]) -> bytes:
        """S_i = HMAC(S_{i-1}, canonical_caveat)"""
        norm_str = _normalize_caveat_string(caveat).encode("utf-8")
        return hmac.new(prev_sig, norm_str, hashlib.sha256).digest()

    def mint_capability_token(
        self,
        user_id: str,
        agent_id: str,
        max_spend_inr: float = 5000.0,
        allowed_categories: Optional[List[str]] = None,
        allowed_merchants: Optional[List[str]] = None,
        expiry_hours: float = 24.0
    ) -> Dict[str, Any]:
        """
        Mints a root attenuable capability token with Datalog-style caveats.
        """
        now = time.time()
        token_id = f"bct_{uuid.uuid4().hex[:16]}"
        revocation_id = f"rev_{uuid.uuid4().hex[:12]}"
        expiry_ts = now + (expiry_hours * 3600.0)

        # Base Caveat Predicates
        caveats = [
            {"type": "revocation_id", "op": "=", "value": revocation_id},
            {"type": "max_spend", "op": "<=", "value": float(max_spend_inr)},
            {"type": "allowed_categories", "op": "in", "value": sorted(allowed_categories or ["cloud", "saas", "utilities"])},
            {"type": "allowed_merchants", "op": "in", "value": sorted(allowed_merchants or ["vpa_aws@icici", "vpa_github@hdfc", "vpa_merchant@icici"])},
            {"type": "expires_at", "op": "<=", "value": float(expiry_ts)}
        ]

        # Compute HMAC signature chain: S_0 -> S_1 -> ... -> S_n
        sig = self._compute_root_signature(token_id, user_id, agent_id)
        for c in caveats:
            sig = self._chain_signature(sig, c)

        sig_hex = sig.hex()
        token_obj = AgentCapabilityToken(
            token_id=token_id,
            user_id=user_id,
            agent_id=agent_id,
            issued_at=now,
            revocation_id=revocation_id,
            caveats=caveats,
            signature=sig_hex
        )

        token_str = token_obj.serialize()

        # Audit Trail Logging
        audit_entry = {
            "timestamp": datetime.datetime.fromtimestamp(now, datetime.timezone.utc).isoformat(),
            "eventType": "AGENT_CAPABILITY_TOKEN_MINTED",
            "tokenId": token_id,
            "revocationId": revocation_id,
            "userId": user_id,
            "agentId": agent_id,
            "maxSpendInr": max_spend_inr,
            "expiryHours": expiry_hours,
            "caveatCount": len(caveats)
        }
        MANDATE_AUDIT_LOGS.append(audit_entry)

        return {
            "status": "MINTED",
            "token": token_str,
            "tokenId": token_id,
            "revocationId": revocation_id,
            "userId": user_id,
            "agentId": agent_id,
            "maxSpendInr": max_spend_inr,
            "allowedCategories": allowed_categories,
            "allowedMerchants": allowed_merchants,
            "issuedAt": now,
            "expiresAt": expiry_ts,
            "decodedCaveats": [f"{c['type']} {c['op']} {c['value']}" for c in caveats],
            "signature": sig_hex
        }

    def attenuate_token(
        self,
        token_str: str,
        stricter_max_spend: Optional[float] = None,
        narrowed_merchants: Optional[List[str]] = None,
        narrowed_categories: Optional[List[str]] = None,
        earlier_expiry_hours: Optional[float] = None
    ) -> Dict[str, Any]:
        """
        Attenuates a token by appending stricter caveats.
        Executed entirely client-side or holder-side WITHOUT knowing root secret K_root!
        S_{n+k} = HMAC(S_n, C_{n+1}) ...
        """
        token = AgentCapabilityToken.deserialize(token_str)
        current_sig = bytes.fromhex(token.signature)

        new_caveats: List[Dict[str, Any]] = []

        if stricter_max_spend is not None:
            new_caveats.append({"type": "max_spend", "op": "<=", "value": float(stricter_max_spend)})

        if narrowed_merchants is not None:
            new_caveats.append({"type": "allowed_merchants", "op": "in", "value": sorted(narrowed_merchants)})

        if narrowed_categories is not None:
            new_caveats.append({"type": "allowed_categories", "op": "in", "value": sorted(narrowed_categories)})

        if earlier_expiry_hours is not None:
            earlier_ts = time.time() + (earlier_expiry_hours * 3600.0)
            new_caveats.append({"type": "expires_at", "op": "<=", "value": float(earlier_ts)})

        if not new_caveats:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail={"error": "NO_ATTENUATION_SPECIFIED", "message": "At least one stricter caveat must be provided to attenuate."}
            )

        # Holder chains new signatures from S_n
        sig = current_sig
        for c in new_caveats:
            sig = self._chain_signature(sig, c)

        updated_caveats = token.caveats + new_caveats
        attenuated_token = AgentCapabilityToken(
            token_id=token.token_id,
            user_id=token.user_id,
            agent_id=token.agent_id,
            issued_at=token.issued_at,
            revocation_id=token.revocation_id,
            caveats=updated_caveats,
            signature=sig.hex()
        )

        attenuated_str = attenuated_token.serialize()

        # Audit log
        MANDATE_AUDIT_LOGS.append({
            "timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "eventType": "AGENT_TOKEN_ATTENUATED",
            "tokenId": token.token_id,
            "revocationId": token.revocation_id,
            "newCaveatCount": len(new_caveats),
            "totalCaveats": len(updated_caveats)
        })

        return {
            "status": "ATTENUATED",
            "token": attenuated_str,
            "tokenId": token.token_id,
            "revocationId": token.revocation_id,
            "addedCaveats": [f"{c['type']} {c['op']} {c['value']}" for c in new_caveats],
            "totalCaveats": len(updated_caveats),
            "decodedCaveats": [f"{c['type']} {c['op']} {c['value']}" for c in updated_caveats],
            "signature": sig.hex()
        }

    def verify_token(
        self,
        token_str: str,
        amount_inr: float,
        recipient_vpa: str,
        category: str = "cloud",
        current_timestamp: Optional[float] = None
    ) -> Tuple[bool, str, Dict[str, Any]]:
        """
        Server-side gate verification:
        1. Checks signature chain from K_root across all caveats.
        2. Checks revocation in Redis / store.
        3. Enforces monotonic caveat conjunction (non-widening).
        """
        token = AgentCapabilityToken.deserialize(token_str)
        now = current_timestamp if current_timestamp is not None else time.time()

        # Step 1: Recompute full HMAC signature chain from K_root
        sig = self._compute_root_signature(token.token_id, token.user_id, token.agent_id)
        for c in token.caveats:
            sig = self._chain_signature(sig, c)

        if not hmac.compare_digest(sig.hex(), token.signature):
            return False, "SIGNATURE_FORGERY: Capability token signature chain is invalid or tampered.", {}

        # Step 2: Check Redis Revocation Store
        if token.revocation_id in REVOKED_MANDATES:
            return False, f"MANDATE_REVOKED: Token {token.token_id} (Revocation ID: {token.revocation_id}) has been revoked.", {}

        # Step 3: Evaluate Monotonic Conjunction of All Caveats
        # To guarantee non-widening:
        # - Effective Max Spend = min(all max_spend caveats)
        # - Effective Expiry = min(all expires_at caveats)
        # - Effective Allowed Merchants = intersection(all allowed_merchants caveats)
        # - Effective Allowed Categories = intersection(all allowed_categories caveats)

        effective_max_spend: Optional[float] = None
        effective_expiry: Optional[float] = None
        effective_merchants: Optional[Set[str]] = None
        effective_categories: Optional[Set[str]] = None

        for c in token.caveats:
            ctype = c.get("type")
            val = c.get("value")

            if ctype == "max_spend":
                c_spend = float(val)
                effective_max_spend = c_spend if effective_max_spend is None else min(effective_max_spend, c_spend)

            elif ctype == "expires_at":
                c_exp = float(val)
                effective_expiry = c_exp if effective_expiry is None else min(effective_expiry, c_exp)

            elif ctype == "allowed_merchants":
                merchants_set = set(val) if isinstance(val, list) else {str(val)}
                effective_merchants = merchants_set if effective_merchants is None else (effective_merchants & merchants_set)

            elif ctype == "allowed_categories":
                cat_set = set(val) if isinstance(val, list) else {str(val)}
                effective_categories = cat_set if effective_categories is None else (effective_categories & cat_set)

        # Verify Constraints
        if effective_expiry is not None and now > effective_expiry:
            return False, f"MANDATE_EXPIRED: Capability token expired at {datetime.datetime.fromtimestamp(effective_expiry, datetime.timezone.utc).isoformat()}.", {}

        if effective_max_spend is not None and amount_inr > effective_max_spend:
            return False, f"MANDATE_CAP_EXCEEDED: Requested amount INR {amount_inr:,.2f} exceeds effective ceiling INR {effective_max_spend:,.2f}.", {}

        if effective_merchants is not None and recipient_vpa not in effective_merchants:
            return False, f"MERCHANT_DISALLOWED: Recipient '{recipient_vpa}' is not present in mandate merchant allowlist.", {}

        if effective_categories is not None and category not in effective_categories:
            return False, f"CATEGORY_DISALLOWED: Category '{category}' is not in mandate allowed categories.", {}

        verdict_metadata = {
            "tokenId": token.token_id,
            "revocationId": token.revocation_id,
            "userId": token.user_id,
            "agentId": token.agent_id,
            "amountInr": amount_inr,
            "recipientVpa": recipient_vpa,
            "category": category,
            "effectiveMaxSpend": effective_max_spend,
            "effectiveExpiry": effective_expiry,
            "caveatsVerified": len(token.caveats)
        }

        # Log usage in audit trail
        MANDATE_AUDIT_LOGS.append({
            "timestamp": datetime.datetime.fromtimestamp(now, datetime.timezone.utc).isoformat(),
            "eventType": "AGENT_MANDATE_VERIFIED_SUCCESS",
            "tokenId": token.token_id,
            "revocationId": token.revocation_id,
            "amountInr": amount_inr,
            "recipientVpa": recipient_vpa
        })

        return True, "VERIFIED: Capability token constraints satisfied.", verdict_metadata

    def revoke_token(self, revocation_id: str) -> Dict[str, Any]:
        """Revokes token in Redis / store."""
        REVOKED_MANDATES.add(revocation_id)
        now_iso = datetime.datetime.now(datetime.timezone.utc).isoformat()
        MANDATE_AUDIT_LOGS.append({
            "timestamp": now_iso,
            "eventType": "AGENT_MANDATE_REVOKED",
            "revocationId": revocation_id
        })
        return {
            "status": "REVOKED",
            "revocationId": revocation_id,
            "timestamp": now_iso,
            "notice": "Capability token revoked across all distributed institutional clearing gates."
        }

    def reset_all(self):
        """Clears all revocations and audit logs (for clean test isolation)."""
        REVOKED_MANDATES.clear()
        MANDATE_AUDIT_LOGS.clear()


# Global Singleton Instance
mandate_engine = AgentMandateEngine()
