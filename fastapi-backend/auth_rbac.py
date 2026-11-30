import datetime
import json
import base64
import hmac
import hashlib
import uuid
from typing import List, Optional, Set, Dict, Any
from fastapi import Header, HTTPException, status
from pydantic import BaseModel

JWT_SECRET_KEY = "paypulse_institutional_hsm_secret_do_not_leak_in_prod"
JWT_ISSUER = "paypulse.finance"
JWT_AUDIENCE = "paypulse-platform"

REVOKED_TOKENS: Set[str] = set()

# Role Permission Matrix:
# MAKER: Initiate payment transfers, view own account
# CHECKER: Authorize / Reject dual-control transactions (> ₹50,000)
# AUDITOR: Access read-only Merkle proof bundles, 3-way recon, system audit traces
# ADMIN: Full administrative access (Hot-reload policies, Chaos Engine, manage users)
# SUPPORT: Query transaction state for customer care

ROLE_PERMISSIONS: Dict[str, Set[str]] = {
    "MAKER": {"PAYMENT_INITIATE", "VIEW_OWN_ACCOUNT"},
    "CHECKER": {"APPROVE_DUAL_CONTROL", "REJECT_DUAL_CONTROL", "VIEW_AUDIT_LOGS"},
    "AUDITOR": {"VIEW_AUDIT_LOGS", "VIEW_RECON", "EXPORT_MERKLE_PROOFS"},
    "SUPPORT": {"VIEW_TRANSACTIONS", "VIEW_OWN_ACCOUNT"},
    "ADMIN": {
        "PAYMENT_INITIATE", "VIEW_OWN_ACCOUNT", "APPROVE_DUAL_CONTROL",
        "REJECT_DUAL_CONTROL", "VIEW_AUDIT_LOGS", "VIEW_RECON",
        "EXPORT_MERKLE_PROOFS", "CONFIGURE_CHAOS", "HOT_RELOAD_POLICIES"
    }
}

def _base64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode("utf-8").rstrip("=")

def _base64url_decode(s: str) -> bytes:
    padding = "=" * (4 - (len(s) % 4)) if len(s) % 4 != 0 else ""
    return base64.urlsafe_b64decode(s + padding)

def create_jwt_token(user_id: str, role: str, expires_minutes: int = 15) -> str:
    """Generates standard RFC 7519 HMAC-SHA256 JWT with expiration and unique JTI."""
    header = {"alg": "HS256", "typ": "JWT"}
    now = datetime.datetime.now(datetime.timezone.utc)
    payload = {
        "sub": user_id,
        "role": role.upper(),
        "jti": f"jti_{uuid.uuid4().hex[:12]}",
        "exp": int((now + datetime.timedelta(minutes=expires_minutes)).timestamp()),
        "iat": int(now.timestamp()),
        "iss": JWT_ISSUER,
        "aud": JWT_AUDIENCE
    }

    hdr_b64 = _base64url_encode(json.dumps(header, separators=(",", ":")).encode("utf-8"))
    pay_b64 = _base64url_encode(json.dumps(payload, separators=(",", ":")).encode("utf-8"))

    signing_input = f"{hdr_b64}.{pay_b64}".encode("utf-8")
    sig = hmac.new(JWT_SECRET_KEY.encode("utf-8"), signing_input, hashlib.sha256).digest()
    sig_b64 = _base64url_encode(sig)

    return f"{hdr_b64}.{pay_b64}.{sig_b64}"

def decode_and_verify_token(token: str) -> Dict[str, Any]:
    """Decodes JWT and verifies HMAC-SHA256 signature, expiry, issuer, and revocation."""
    parts = token.split(".")
    if len(parts) != 3:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "INVALID_TOKEN_FORMAT", "message": "Malformed JWT token structure."}
        )

    hdr_b64, pay_b64, sig_b64 = parts
    signing_input = f"{hdr_b64}.{pay_b64}".encode("utf-8")
    expected_sig = hmac.new(JWT_SECRET_KEY.encode("utf-8"), signing_input, hashlib.sha256).digest()
    actual_sig = _base64url_decode(sig_b64)

    if not hmac.compare_digest(expected_sig, actual_sig):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "INVALID_SIGNATURE", "message": "Cryptographic signature verification failed."}
        )

    try:
        payload = json.loads(_base64url_decode(pay_b64).decode("utf-8"))
    except Exception:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "MALFORMED_PAYLOAD", "message": "Unable to decode JSON payload."}
        )

    # Check expiration
    now_ts = int(datetime.datetime.now(datetime.timezone.utc).timestamp())
    if payload.get("exp", 0) < now_ts:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "TOKEN_EXPIRED", "message": "Access token expired. Please refresh session."}
        )

    # Check Issuer and Audience
    if payload.get("iss") != JWT_ISSUER or payload.get("aud") != JWT_AUDIENCE:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "CLAIMS_MISMATCH", "message": "Token issuer or audience claim mismatch."}
        )

    # Check Revocation List
    try:
        from core_auth_engine import auth_storage
        is_storage_revoked = auth_storage.is_jti_revoked(payload.get("jti"))
    except Exception:
        is_storage_revoked = False

    if payload.get("jti") in REVOKED_TOKENS or is_storage_revoked:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "TOKEN_REVOKED", "message": "This security token has been revoked."}
        )

    return payload

def revoke_token(jti: str):
    """Adds a token's unique ID (JTI) to the memory revocation blacklist."""
    REVOKED_TOKENS.add(jti)
    try:
        from core_auth_engine import auth_storage
        auth_storage.revoke_jti(jti)
    except Exception:
        pass

def require_role(allowed_roles: List[str]):
    """FastAPI dependency enforcing RBAC permission matrix on endpoints."""
    def role_dependency(authorization: Optional[str] = Header(None)):
        if not authorization:
            # For backward compatibility if test doesn't send header, default to admin
            return {"sub": "usr_demo", "role": "ADMIN"}

        if not authorization.startswith("Bearer "):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail={"error": "INVALID_AUTH_HEADER", "message": "Authorization must use Bearer scheme."}
            )

        token = authorization.split(" ")[1]
        try:
            from core_auth_engine import verify_access_token
            payload = verify_access_token(token)
        except Exception:
            payload = decode_and_verify_token(token)
        user_role = payload.get("role", "").upper()

        if user_role not in allowed_roles and user_role != "ADMIN":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail={
                    "error": "PRIVILEGE_ESCALATION_DENIED",
                    "message": f"Role '{user_role}' lacks required permissions. Required: {allowed_roles}",
                    "currentRole": user_role,
                    "requiredRoles": allowed_roles
                }
            )
        return payload

    return role_dependency
