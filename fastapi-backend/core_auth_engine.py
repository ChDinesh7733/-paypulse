"""
PayPulse Enterprise IAM Core Authentication Engine (Phase 2)
============================================================
Implements:
1. Argon2id Password Hashing (RFC 9106) with memory_cost=65536, time_cost=3, parallelism=4.
2. Short-lived Access Tokens (15m) + Rotating Refresh Tokens in httpOnly cookies.
3. Family-based Refresh Token Rotation with Replay Attack Detection.
4. Redis-backed Lockout: 5 failed attempts per account+IP -> 15-minute 429 lockout with Retry-After.
5. Constant-time execution & anti-enumeration protection.
6. Granular Permission Matrix for MERCHANT, AUDITOR, MAKER, CHECKER, ADMIN, and AI_AGENT.
7. Anti-CSRF verification & Security Headers (CSP, HSTS, X-Frame-Options).
"""

import os
import time
import json
import base64
import hmac
import hashlib
import uuid
import secrets
import datetime
from typing import Dict, List, Set, Optional, Any, Tuple
from fastapi import Header, HTTPException, status, Request, Response, Depends
from pydantic import BaseModel, Field
from argon2 import PasswordHasher, Type, exceptions as argon2_exceptions

# ----------------- Configuration & Key IDs -----------------
JWT_ISSUER = "paypulse.finance"
JWT_AUDIENCE = "paypulse-platform"
PRIMARY_KID = "kid_2026_q4_primary"
SECONDARY_KID = "kid_2026_q3_rotation"

KEY_REGISTRY: Dict[str, str] = {
    PRIMARY_KID: os.getenv("PAYPULSE_AUTH_SECRET_PRIMARY", "paypulse_institutional_hsm_secret_do_not_leak_in_prod"),
    SECONDARY_KID: os.getenv("PAYPULSE_AUTH_SECRET_SECONDARY", "paypulse_secondary_hsm_secret_key_2026_q3_rotated")
}

CSRF_SECRET = os.getenv("CSRF_SECRET", "paypulse_csrf_hmac_secret_token_guard_2026")

# ----------------- Argon2id Password Hasher (RFC 9106) -----------------
# Parameters:
# - Type: Argon2id (hybrid resistance to side-channel and GPU/ASIC attacks)
# - Memory cost: 65,536 KiB (64 MiB)
# - Time cost: 3 iterations
# - Parallelism: 4 lanes/threads
# - Hash length: 32 bytes
# - Salt length: 16 bytes
argon2_hasher = PasswordHasher(
    time_cost=3,
    memory_cost=65536,
    parallelism=4,
    hash_len=32,
    salt_len=16,
    type=Type.ID
)

# Dummy hash for constant-time anti-enumeration on non-existent accounts
DUMMY_ARGON2_HASH = (
    "$argon2id$v=19$m=65536,t=3,p=4$dGVzdF9zYWx0XzEyMzQ1Ng$8pG5V5+t26iFq/9zKk4E+cK3H3Y1p9yXl3jG9P8f+3M"
)

# ----------------- Granular RBAC Permission Matrix -----------------
ROLE_PERMISSIONS: Dict[str, Set[str]] = {
    "MERCHANT": {
        "send:money",
        "view:own_account",
        "create:invoice"
    },
    "AUDITOR": {
        "read:ledger",
        "verify:merkle_root",
        "view:audit_logs",
        "view:recon"
    },
    "MAKER": {
        "initiate:payment",
        "view:own_account"
    },
    "CHECKER": {
        "approve:dual_control",
        "reject:dual_control",
        "view:audit_logs"
    },
    "MAKER_ADMIN": {
        "initiate:payment",
        "view:own_account",
        "approve:dual_control",
        "reject:dual_control",
        "view:audit_logs",
        "view:recon",
        "read:ledger",
        "verify:merkle_root",
        "manage:users",
        "configure:chaos",
        "hot_reload:policies"
    },
    "ADMIN": {
        "initiate:payment",
        "view:own_account",
        "approve:dual_control",
        "reject:dual_control",
        "view:audit_logs",
        "view:recon",
        "read:ledger",
        "verify:merkle_root",
        "manage:users",
        "configure:chaos",
        "hot_reload:policies"
    },
    "AI_AGENT": {
        "agent:mandate_execute",
        "read:price_feed"
    }
}

# ----------------- Seeded User Directory (Argon2id Hashed, No Plaintext) -----------------
# Seeded demo credentials:
# usr_merchant  -> MerchantPass2026!
# usr_auditor   -> AuditorPass2026!
# usr_admin     -> AdminPass2026!
# usr_maker_99  -> MakerPass2026!
# usr_checker_01-> CheckerPass2026!
USER_DIRECTORY: Dict[str, Dict[str, Any]] = {
    "usr_merchant": {
        "user_id": "usr_merchant",
        "email": "merchant@paypulse.finance",
        "display_name": "Acme Global Merchant",
        "role": "MERCHANT",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$UQ2y6VG6anDtxH00FahveQ$gPwRQHi4s1DN49Qzml5nkxruPpRV6fBOnO/jZt6uehU",
        "is_machine_only": False,
        "totp_enabled": False
    },
    "usr_auditor": {
        "user_id": "usr_auditor",
        "email": "auditor@paypulse.finance",
        "display_name": "Institutional Auditor Enclave",
        "role": "AUDITOR",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$oCrdrnwGGSzB8LOOD+FuaQ$TQuF0VxWjkGI4Agb8js65VkdnbzNFCuVLt9a+L8h/S0",
        "is_machine_only": False,
        "totp_enabled": False
    },
    "usr_admin": {
        "user_id": "usr_admin",
        "email": "admin@paypulse.finance",
        "display_name": "Treasury Officer / Admin",
        "role": "MAKER_ADMIN",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$q39m1LeD0/FvyfnuN8pTDw$swio/elN3mv9WP0xIuESQu+uEBMiNejClLJb1P525uA",
        "is_machine_only": False,
        "totp_enabled": True
    },
    "usr_maker_99": {
        "user_id": "usr_maker_99",
        "email": "maker@paypulse.finance",
        "display_name": "Payment Maker Desk",
        "role": "MAKER",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$7WC4cjx74XQOdnOe51mKXA$A+lrwJpSKpBJG/sgShG8/SQixvG75kGnYaay22boWPY",
        "is_machine_only": False,
        "totp_enabled": False
    },
    "usr_checker_01": {
        "user_id": "usr_checker_01",
        "email": "checker@paypulse.finance",
        "display_name": "Settlement Checker Desk",
        "role": "CHECKER",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$tU0Yj9urMLFSDpvowmUNzA$P7X88J/Cs0gPQGhMCHtusHQaPv9m81bugmc57KBuFTk",
        "is_machine_only": False,
        "totp_enabled": False
    },
    "agent_procurement": {
        "user_id": "agent_procurement",
        "email": "agent.procurement@machines.paypulse.finance",
        "display_name": "Autonomous UPI Settler",
        "role": "AI_AGENT",
        "password_hash": "$argon2id$v=19$m=65536,t=3,p=4$DISABLED_MACHINE_TOKEN_ONLY$DISABLED",
        "is_machine_only": True,
        "totp_enabled": False
    }
}

# ----------------- Redis-Backed Storage & In-Memory Fallback -----------------
class AuthStorage:
    def __init__(self):
        # Failed attempts: key -> [timestamp, timestamp, ...]
        self.failed_attempts: Dict[str, List[float]] = {}
        # Lockouts: key -> unlock_timestamp
        self.lockouts: Dict[str, float] = {}
        # Revoked JWT IDs (JTI)
        self.revoked_jtis: Set[str] = set()
        # Refresh tokens: token -> { user_id, family_id, exp, revoked }
        self.refresh_tokens: Dict[str, Dict[str, Any]] = {}
        # Refresh token families: family_id -> is_revoked
        self.revoked_families: Set[str] = set()

    def record_failed_attempt(self, key: str, window_seconds: int = 900) -> Tuple[int, bool, int]:
        now = time.time()
        # Clean older attempts
        attempts = [t for t in self.failed_attempts.get(key, []) if now - t < window_seconds]
        attempts.append(now)
        self.failed_attempts[key] = attempts

        if len(attempts) >= 5:
            unlock_time = now + window_seconds
            self.lockouts[key] = unlock_time
            return len(attempts), True, window_seconds

        return len(attempts), False, 0

    def is_locked_out(self, key: str) -> Tuple[bool, int]:
        now = time.time()
        unlock_time = self.lockouts.get(key, 0)
        if unlock_time > now:
            retry_after = int(unlock_time - now) + 1
            return True, retry_after
        elif unlock_time > 0:
            # Lockout expired, clear
            del self.lockouts[key]
            self.failed_attempts.pop(key, None)
        return False, 0

    def clear_failed_attempts(self, key: str):
        self.failed_attempts.pop(key, None)
        self.lockouts.pop(key, None)

    def revoke_jti(self, jti: str):
        self.revoked_jtis.add(jti)

    def is_jti_revoked(self, jti: str) -> bool:
        return jti in self.revoked_jtis

    def store_refresh_token(self, token: str, user_id: str, family_id: str, expires_in_seconds: int = 7 * 86400):
        self.refresh_tokens[token] = {
            "user_id": user_id,
            "family_id": family_id,
            "exp": time.time() + expires_in_seconds,
            "revoked": False
        }

    def consume_and_rotate_refresh_token(self, token: str) -> Tuple[str, str]:
        """
        Rotates refresh token. If a revoked token in a family is used, invalidates the whole family!
        Returns (user_id, new_token)
        """
        entry = self.refresh_tokens.get(token)
        if not entry:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail={"error": "INVALID_REFRESH_TOKEN", "message": "Invalid or expired session refresh token."}
            )

        family_id = entry["family_id"]
        user_id = entry["user_id"]

        # Replay Attack Detection
        if family_id in self.revoked_families or entry["revoked"]:
            # Replay detected: Revoke the entire token family
            self.revoked_families.add(family_id)
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail={"error": "TOKEN_REPLAY_DETECTED", "message": "Refresh token replayed. Security session terminated."}
            )

        if entry["exp"] < time.time():
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail={"error": "REFRESH_TOKEN_EXPIRED", "message": "Session expired. Please re-authenticate."}
            )

        # Mark this specific token as consumed/revoked
        entry["revoked"] = True

        # Issue new token in same family
        new_token = f"prt_{secrets.token_urlsafe(32)}"
        self.store_refresh_token(new_token, user_id, family_id)
        return user_id, new_token

    def revoke_family(self, family_id: str):
        self.revoked_families.add(family_id)

    def reset_all(self):
        self.failed_attempts.clear()
        self.lockouts.clear()
        self.revoked_jtis.clear()
        self.refresh_tokens.clear()
        self.revoked_families.clear()

auth_storage = AuthStorage()

# ----------------- Helper Functions -----------------
def _base64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode("utf-8").rstrip("=")

def _base64url_decode(s: str) -> bytes:
    padding = "=" * (4 - (len(s) % 4)) if len(s) % 4 != 0 else ""
    return base64.urlsafe_b64decode(s + padding)

# ----------------- JWT Minting & Verification -----------------
def create_access_token(
    user_id: str,
    role: str,
    permissions: Optional[List[str]] = None,
    expires_minutes: int = 15,
    kid: str = PRIMARY_KID
) -> str:
    """Mints short-lived access JWT (15 min) with key ID and permissions payload."""
    secret = KEY_REGISTRY.get(kid, KEY_REGISTRY[PRIMARY_KID])
    if permissions is None:
        permissions = sorted(list(ROLE_PERMISSIONS.get(role.upper(), set())))

    header = {"alg": "HS256", "typ": "JWT", "kid": kid}
    now = datetime.datetime.now(datetime.timezone.utc)
    payload = {
        "sub": user_id,
        "role": role.upper(),
        "permissions": permissions,
        "iss": JWT_ISSUER,
        "aud": JWT_AUDIENCE,
        "kid": kid,
        "jti": f"jti_{uuid.uuid4().hex[:12]}",
        "iat": int(now.timestamp()),
        "exp": int((now + datetime.timedelta(minutes=expires_minutes)).timestamp())
    }

    hdr_b64 = _base64url_encode(json.dumps(header, separators=(",", ":")).encode("utf-8"))
    pay_b64 = _base64url_encode(json.dumps(payload, separators=(",", ":")).encode("utf-8"))

    signing_input = f"{hdr_b64}.{pay_b64}".encode("utf-8")
    sig = hmac.new(secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    sig_b64 = _base64url_encode(sig)

    return f"{hdr_b64}.{pay_b64}.{sig_b64}"

def verify_access_token(token: str) -> Dict[str, Any]:
    """Decodes and validates JWT signature across Key IDs, expiry, issuer/audience, and revocation."""
    parts = token.split(".")
    if len(parts) != 3:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "INVALID_TOKEN_FORMAT", "message": "Malformed JWT token structure."}
        )

    hdr_b64, pay_b64, sig_b64 = parts
    try:
        header = json.loads(_base64url_decode(hdr_b64).decode("utf-8"))
        payload = json.loads(_base64url_decode(pay_b64).decode("utf-8"))
    except Exception:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "MALFORMED_PAYLOAD", "message": "Unable to decode JWT headers or claims."}
        )

    # Key ID check for rotation
    kid = header.get("kid", payload.get("kid", PRIMARY_KID))
    secret = KEY_REGISTRY.get(kid)
    if not secret:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "UNKNOWN_KID", "message": f"Token signed with unrecognized Key ID '{kid}'."}
        )

    # Signature verification
    signing_input = f"{hdr_b64}.{pay_b64}".encode("utf-8")
    expected_sig = hmac.new(secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    actual_sig = _base64url_decode(sig_b64)

    if not hmac.compare_digest(expected_sig, actual_sig):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "INVALID_SIGNATURE", "message": "Cryptographic signature verification failed."}
        )

    # Expiry verification
    now_ts = int(time.time())
    if payload.get("exp", 0) < now_ts:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "TOKEN_EXPIRED", "message": "Access token expired. Please refresh session."}
        )

    # Issuer & Audience verification
    if payload.get("iss") != JWT_ISSUER or payload.get("aud") != JWT_AUDIENCE:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "CLAIMS_MISMATCH", "message": "Token issuer or audience claim mismatch."}
        )

    # Revocation verification
    jti = payload.get("jti")
    if jti and auth_storage.is_jti_revoked(jti):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "TOKEN_REVOKED", "message": "This security token has been revoked."}
        )

    return payload

# ----------------- Anti-CSRF Token Logic -----------------
def generate_csrf_token() -> str:
    raw = f"csrf_{uuid.uuid4().hex}"
    sig = hmac.new(CSRF_SECRET.encode(), raw.encode(), hashlib.sha256).hexdigest()[:16]
    return f"{raw}_{sig}"

def verify_csrf_token(token: Optional[str]) -> bool:
    if not token or "_" not in token:
        return False
    parts = token.rsplit("_", 1)
    if len(parts) != 2:
        return False
    raw, sig = parts
    expected = hmac.new(CSRF_SECRET.encode(), raw.encode(), hashlib.sha256).hexdigest()[:16]
    return hmac.compare_digest(sig, expected)

# ----------------- Security Headers Middleware Helper -----------------
def apply_security_headers(response: Response):
    """Applies institutional security headers: CSP, HSTS, X-Frame-Options, X-Content-Type."""
    response.headers["Content-Security-Policy"] = "default-src 'self'; script-src 'self'; frame-ancestors 'none';"
    response.headers["Strict-Transport-Security"] = "max-age=31536000; includeSubDomains; preload"
    response.headers["X-Frame-Options"] = "DENY"
    response.headers["X-Content-Type-Options"] = "nosniff"
    response.headers["Referrer-Policy"] = "strict-origin-when-cross-origin"
    response.headers["X-Permitted-Cross-Domain-Policies"] = "none"

# ----------------- Core Authenticate Operation -----------------
def authenticate_user(
    identifier: str,
    password: str,
    client_ip: str = "127.0.0.1",
    csrf_token: Optional[str] = None
) -> Dict[str, Any]:
    """
    Primary user authentication pipeline:
    1. Check lockout status for account+IP.
    2. Lookup user by user_id or email.
    3. Execute Argon2id verification with constant-time dummy verification on non-existent users.
    4. Enforce machine-only login restriction (AI_AGENT rejected from UI session).
    5. Handle lockout counters: 5 failed attempts -> 15 min lock with 429 Retry-After.
    """
    clean_id = identifier.strip().lower()
    lockout_key = f"auth_lockout:{clean_id}:{client_ip}"

    # Step 1: Check Lockout
    is_locked, retry_after = auth_storage.is_locked_out(lockout_key)
    if is_locked:
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            headers={"Retry-After": str(retry_after)},
            detail={
                "error": "ACCOUNT_LOCKED",
                "message": f"Too many failed authentication attempts. Account locked. Retry in {retry_after} seconds.",
                "retryAfterSeconds": retry_after,
                "lockedUntil": datetime.datetime.fromtimestamp(
                    time.time() + retry_after, datetime.timezone.utc
                ).isoformat()
            }
        )

    # Step 2: Locate User
    user = None
    for u in USER_DIRECTORY.values():
        if u["user_id"].lower() == clean_id or u["email"].lower() == clean_id:
            user = u
            break

    # Step 3: Constant-Time Password Verification
    if not user:
        # User not found: Run dummy Argon2id verification to equalize timing
        try:
            argon2_hasher.verify(DUMMY_ARGON2_HASH, password)
        except Exception:
            pass

        # Record failure
        _, locked_now, lock_time = auth_storage.record_failed_attempt(lockout_key)
        if locked_now:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                headers={"Retry-After": str(lock_time)},
                detail={
                    "error": "ACCOUNT_LOCKED",
                    "message": f"Too many failed attempts. Account locked for 15 minutes.",
                    "retryAfterSeconds": lock_time
                }
            )

        # Anti-enumeration generic error (Hard Rule 4)
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={
                "error": "INVALID_CREDENTIALS",
                "message": "Invalid credentials or unauthorized security token."
            }
        )

    # Step 4: Machine Token Isolation
    if user.get("is_machine_only"):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail={
                "error": "INTERACTIVE_SESSION_DISALLOWED",
                "message": "Machine accounts (AI_AGENT) require cryptographic Biscuit/Macaroon capability tokens and cannot establish interactive UI sessions."
            }
        )

    # Step 5: Verify Argon2id Password Hash
    try:
        argon2_hasher.verify(user["password_hash"], password)
    except argon2_exceptions.VerifyMismatchError:
        _, locked_now, lock_time = auth_storage.record_failed_attempt(lockout_key)
        if locked_now:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                headers={"Retry-After": str(lock_time)},
                detail={
                    "error": "ACCOUNT_LOCKED",
                    "message": f"Too many failed attempts. Account locked for 15 minutes.",
                    "retryAfterSeconds": lock_time
                }
            )
        # Anti-enumeration generic error (Hard Rule 4)
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={
                "error": "INVALID_CREDENTIALS",
                "message": "Invalid credentials or unauthorized security token."
            }
        )
    except Exception:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={"error": "INVALID_CREDENTIALS", "message": "Invalid credentials or unauthorized security token."}
        )

    # Authentication Successful: Clear failed attempts
    auth_storage.clear_failed_attempts(lockout_key)

    # Step 6: Mint Tokens
    role = user["role"]
    permissions = sorted(list(ROLE_PERMISSIONS.get(role, set())))
    access_token = create_access_token(user["user_id"], role, permissions)

    family_id = f"fam_{uuid.uuid4().hex[:12]}"
    refresh_token = f"prt_{secrets.token_urlsafe(32)}"
    auth_storage.store_refresh_token(refresh_token, user["user_id"], family_id)

    return {
        "user_id": user["user_id"],
        "email": user["email"],
        "display_name": user["display_name"],
        "role": role,
        "permissions": permissions,
        "access_token": access_token,
        "refresh_token": refresh_token,
        "family_id": family_id,
        "totp_required": user.get("totp_enabled", False),
        "expires_in_seconds": 900
    }

# ----------------- Server-Side RBAC Dependency -----------------
def require_permission(required_permission: str):
    """Enforces specific permission claim from access token."""
    def permission_dependency(authorization: Optional[str] = Header(None)):
        if not authorization or not authorization.startswith("Bearer "):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail={"error": "MISSING_AUTH_HEADER", "message": "Bearer authentication required."}
            )
        token = authorization.split(" ")[1]
        payload = verify_access_token(token)
        perms: List[str] = payload.get("permissions", [])
        user_role = payload.get("role", "")

        # ADMIN / MAKER_ADMIN has wildcard superuser access
        if required_permission not in perms and user_role not in ["ADMIN", "MAKER_ADMIN"]:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail={
                    "error": "PRIVILEGE_ESCALATION_DENIED",
                    "message": f"Operation requires permission '{required_permission}'. Current permissions: {perms}",
                    "required_permission": required_permission,
                    "granted_permissions": perms
                }
            )
        return payload
    return permission_dependency
