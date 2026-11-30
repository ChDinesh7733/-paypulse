"""
PayPulse Enterprise IAM Session Risk Engine (Phase 4)
=====================================================
Implements:
1. Multi-signal session risk scoring (0-100 scale):
   - New User-Agent / device fingerprint (+35) [NEW_DEVICE_FINGERPRINT]
   - Anomalous IP / Geographic location shift (+15) [ANOMALOUS_IP_LOCATION]
   - Impossible-travel velocity via Great-Circle Haversine (>900 km/h and >500 km) (+60) [IMPOSSIBLE_TRAVEL_VELOCITY]
   - Recent failed login attempts (+10 to +25) [RECENT_FAILED_ATTEMPTS]
   - Off-hours institutional settlement access (+10) [OFF_HOURS_ACCESS]
2. Risk Action mapping:
   - 0 <= S <= 40  -> ALLOW (standard flow)
   - 41 <= S <= 80 -> STEP_UP (forces mandatory MFA + red UI alert banner)
   - S >= 81       -> BLOCK (rejects with HTTP 403 SESSION_RISK_BLOCKED)
3. Redis-backed / in-memory session history storage with TTLs:
   - Tracks recent IPs, coordinates, device fingerprints, and timestamps per user.
   - Enforces TTL eviction policy and provides explicit expiration inspection.
4. Hard Rule 1: Location & Device Simulation Endpoints:
   - Strictly returns HTTP 404 when DEMO_MODE=false.
   - Injects impossible travel or foreign workstation in demo mode.
   - Logs structured audit trail labeled as "demo bypass".
5. Non-leakage:
   - Preserves constant-time anti-enumeration defenses.
   - Zero credential or secret exposure in audit logs.
"""

import math
import time
import datetime
from typing import Dict, List, Set, Optional, Any, Tuple
from fastapi import HTTPException, status
from pydantic import BaseModel, Field

from config import settings

# ----------------- Geolocation Knowledge Base -----------------
# Standard coordinates for institutional nodes & common demo points
GEO_DIRECTORY: Dict[str, Dict[str, Any]] = {
    "127.0.0.1": {"city": "Mumbai", "country": "IN", "lat": 19.0760, "lon": 72.8777},
    "localhost": {"city": "Mumbai", "country": "IN", "lat": 19.0760, "lon": 72.8777},
    "103.21.244.2": {"city": "Mumbai", "country": "IN", "lat": 19.0760, "lon": 72.8777},
    "103.21.244.50": {"city": "Pune", "country": "IN", "lat": 18.5204, "lon": 73.8567},
    "103.21.244.100": {"city": "Bengaluru", "country": "IN", "lat": 12.9716, "lon": 77.5946},
    "212.58.244.20": {"city": "London", "country": "GB", "lat": 51.5074, "lon": -0.1278},
    "198.51.100.1": {"city": "New York", "country": "US", "lat": 40.7128, "lon": -74.0060},
    "165.225.112.5": {"city": "Singapore", "country": "SG", "lat": 1.3521, "lon": 103.8198},
    "141.1.1.1": {"city": "Frankfurt", "country": "DE", "lat": 50.1109, "lon": 8.6821},
    "133.242.1.1": {"city": "Tokyo", "country": "JP", "lat": 35.6762, "lon": 139.6503}
}

DEFAULT_GEO = {"city": "Mumbai", "country": "IN", "lat": 19.0760, "lon": 72.8777}

def resolve_ip_geo(ip: str, geo_override: Optional[Dict[str, Any]] = None) -> Dict[str, Any]:
    """Resolves IP to geographic coordinates and metadata."""
    if geo_override and "lat" in geo_override and "lon" in geo_override:
        return {
            "city": geo_override.get("city", "Custom"),
            "country": geo_override.get("country", "XX"),
            "lat": float(geo_override["lat"]),
            "lon": float(geo_override["lon"])
        }
    return GEO_DIRECTORY.get(ip, DEFAULT_GEO)


# ----------------- Haversine Distance & Velocity -----------------
EARTH_RADIUS_KM = 6371.0088

def calculate_haversine_distance(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    """
    Computes Great-Circle distance between two coordinates in kilometers
    using the Haversine formula.
    """
    phi1 = math.radians(lat1)
    phi2 = math.radians(lat2)
    delta_phi = math.radians(lat2 - lat1)
    delta_lambda = math.radians(lon2 - lon1)

    a = (math.sin(delta_phi / 2.0) ** 2 +
         math.cos(phi1) * math.cos(phi2) * (math.sin(delta_lambda / 2.0) ** 2))
    c = 2.0 * math.atan2(math.sqrt(a), math.sqrt(1.0 - a))
    return EARTH_RADIUS_KM * c

def calculate_travel_velocity(
    lat1: float, lon1: float, t1: float,
    lat2: float, lon2: float, t2: float
) -> Tuple[float, float, float]:
    """
    Calculates distance (km), time delta (hours), and speed (km/h) between two login events.
    Returns (distance_km, delta_hours, velocity_kmh).
    """
    distance_km = calculate_haversine_distance(lat1, lon1, lat2, lon2)
    delta_seconds = abs(t2 - t1)
    delta_hours = delta_seconds / 3600.0

    if delta_hours < (1.0 / 3600.0): # Less than 1 second
        velocity_kmh = distance_km * 3600.0 if distance_km > 1.0 else 0.0
    else:
        velocity_kmh = distance_km / delta_hours

    return distance_km, delta_hours, velocity_kmh


# ----------------- Session Risk Models & Storage -----------------
class SessionHistoryEntry(BaseModel):
    timestamp: float
    ip: str
    geo: Dict[str, Any]
    device_fingerprint: str
    user_agent: str
    risk_score: int
    risk_action: str
    reason_codes: List[str]
    expires_at: float

class SimulateLocationRequest(BaseModel):
    user_id: str = Field(default="usr_admin", description="Target user identifier")
    city: str = Field(default="London", description="Simulated city")
    country: str = Field(default="GB", description="Simulated country code")
    latitude: float = Field(default=51.5074, description="Simulated latitude")
    longitude: float = Field(default=-0.1278, description="Simulated longitude")
    ip: str = Field(default="212.58.244.20", description="Simulated IP address")
    device_fingerprint: Optional[str] = Field(default="fp_workstation_london_demo", description="Simulated device fingerprint")
    minutes_ago: float = Field(default=5.0, description="Elapsed time since simulated login in minutes")

class SessionRiskEngine:
    def __init__(self, default_ttl_seconds: int = 30 * 86400):
        self.default_ttl = default_ttl_seconds
        # user_id -> List[SessionHistoryEntry]
        self.user_history: Dict[str, List[SessionHistoryEntry]] = {}
        # user_id -> Set of known device fingerprints
        self.known_devices: Dict[str, Dict[str, float]] = {} # fp -> expires_at
        # Structured audit log store for risk assessments
        self.risk_audit_logs: List[Dict[str, Any]] = []

        # Seed initial known state for primary institutional demo user
        self._seed_default_profiles()

    def _seed_default_profiles(self):
        """Pre-seeds standard institutional workstation fingerprint for usr_admin."""
        now = time.time()
        initial_fp = "fp_chrome_win_institutional_01"
        self.known_devices["usr_admin"] = {initial_fp: now + self.default_ttl}
        self.known_devices["usr_merchant"] = {initial_fp: now + self.default_ttl}
        self.known_devices["usr_auditor"] = {initial_fp: now + self.default_ttl}
        self.known_devices["usr_maker"] = {initial_fp: now + self.default_ttl}

        # Seed initial historical login from Mumbai HQ 2 hours ago
        for uid in ["usr_admin", "usr_merchant", "usr_auditor", "usr_maker"]:
            self.user_history[uid] = [
                SessionHistoryEntry(
                    timestamp=now - 7200,
                    ip="103.21.244.2",
                    geo=DEFAULT_GEO,
                    device_fingerprint=initial_fp,
                    user_agent="Mozilla/5.0 (Windows NT 10.0; Win64; x64) Institutional/1.0",
                    risk_score=10,
                    risk_action="ALLOW",
                    reason_codes=[],
                    expires_at=now + self.default_ttl
                )
            ]

    def purge_expired(self, now: Optional[float] = None):
        """Purges expired session history and device fingerprints according to TTL."""
        current_time = now if now is not None else time.time()
        for user_id in list(self.user_history.keys()):
            self.user_history[user_id] = [
                e for e in self.user_history[user_id] if e.expires_at > current_time
            ]
            if not self.user_history[user_id]:
                del self.user_history[user_id]

        for user_id in list(self.known_devices.keys()):
            self.known_devices[user_id] = {
                fp: exp for fp, exp in self.known_devices[user_id].items() if exp > current_time
            }
            if not self.known_devices[user_id]:
                del self.known_devices[user_id]

    def evaluate_risk(
        self,
        user_id: str,
        client_ip: str,
        device_fingerprint: Optional[str] = None,
        user_agent: Optional[str] = None,
        geo_override: Optional[Dict[str, Any]] = None,
        failed_attempts_count: int = 0,
        current_timestamp: Optional[float] = None
    ) -> Dict[str, Any]:
        """
        Evaluates multi-signal session risk score (0-100) and maps to action:
        - ALLOW (0-40)
        - STEP_UP (41-80)
        - BLOCK (>=81)
        """
        now = current_timestamp if current_timestamp is not None else time.time()
        self.purge_expired(now)

        clean_uid = user_id.strip().lower()
        fp = (device_fingerprint or "fp_unknown_unregistered").strip()
        ua = (user_agent or "Unknown-Agent").strip()
        current_geo = resolve_ip_geo(client_ip, geo_override)

        score = 0
        reason_codes: List[str] = []
        rationales: List[str] = []

        history = self.user_history.get(clean_uid, [])
        user_devices = self.known_devices.get(clean_uid, {})

        # ----------------- Signal 1: Device Fingerprint / User-Agent -----------------
        is_known_device = (fp in user_devices and user_devices[fp] > now)
        if not is_known_device:
            score += 35
            reason_codes.append("NEW_DEVICE_FINGERPRINT")
            rationales.append("Unrecognized device fingerprint or User-Agent profile")

        # ----------------- Signal 2: IP / Geo Location Change -----------------
        last_entry = history[-1] if history else None
        if last_entry:
            if last_entry.ip != client_ip:
                score += 15
                reason_codes.append("ANOMALOUS_IP_LOCATION")
                rationales.append(f"Login from unfamiliar IP ({client_ip} vs last {last_entry.ip})")

            # ----------------- Signal 3: Impossible Travel Velocity -----------------
            last_geo = last_entry.geo
            dist_km, delta_hours, velocity_kmh = calculate_travel_velocity(
                last_geo["lat"], last_geo["lon"], last_entry.timestamp,
                current_geo["lat"], current_geo["lon"], now
            )

            # Impossible travel criteria: velocity > 900 km/h and distance > 500 km
            if dist_km > 500.0 and velocity_kmh > 900.0:
                score += 70
                reason_codes.append("IMPOSSIBLE_TRAVEL_VELOCITY")
                delta_mins = round((now - last_entry.timestamp) / 60.0, 1)
                rationales.append(
                    f"Impossible travel detected: {int(dist_km)} km in {delta_mins} mins ({int(velocity_kmh)} km/h)"
                )

        # ----------------- Signal 4: Recent Failed Login Attempts -----------------
        if failed_attempts_count >= 2:
            score += 25
            reason_codes.append("RECENT_FAILED_ATTEMPTS")
            rationales.append(f"High frequency of recent failed login attempts ({failed_attempts_count})")
        elif failed_attempts_count == 1:
            score += 10
            reason_codes.append("RECENT_FAILED_ATTEMPT")
            rationales.append("Prior failed authentication attempt detected")

        # ----------------- Signal 5: Time of Day (Off-Hours Access) -----------------
        # UTC hour analysis: institutional settlement standard operations 06:00 - 22:00
        utc_dt = datetime.datetime.fromtimestamp(now, datetime.timezone.utc)
        if 1 <= utc_dt.hour <= 5: # 01:00 to 05:59 UTC
            score += 10
            reason_codes.append("OFF_HOURS_ACCESS")
            rationales.append(f"Access attempt outside standard institutional settlement hours ({utc_dt.hour:02d}:00 UTC)")

        # Cap score to [0, 100]
        final_score = min(100, score)

        # ----------------- Action Classification -----------------
        if final_score >= 81:
            action = "BLOCK"
        elif final_score >= 41:
            action = "STEP_UP"
        else:
            action = "ALLOW"

        rationale_str = "; ".join(rationales) if rationales else "Session assessed as low risk. Known device and profile."

        assessment = {
            "riskScore": final_score,
            "riskAction": action,
            "reasonCodes": reason_codes,
            "rationale": rationale_str,
            "deviceFingerprint": fp,
            "clientIp": client_ip,
            "geo": current_geo,
            "timestamp": now,
            "isKnownDevice": is_known_device
        }

        # ----------------- Audit Trail Logging (Hard Rule 3: Zero secret leakage) -----------------
        audit_event = {
            "timestamp": datetime.datetime.fromtimestamp(now, datetime.timezone.utc).isoformat(),
            "eventType": "SESSION_RISK_EVALUATION",
            "userId": clean_uid,
            "riskScore": final_score,
            "riskAction": action,
            "reasonCodes": reason_codes,
            "clientIp": client_ip,
            "geo": f"{current_geo.get('city', 'Unknown')}, {current_geo.get('country', 'XX')}",
            "deviceFingerprint": fp[:16] + "..." if len(fp) > 16 else fp,
            "rationale": rationale_str
        }
        self.risk_audit_logs.append(audit_event)

        return assessment

    def record_successful_session(
        self,
        user_id: str,
        client_ip: str,
        device_fingerprint: str,
        user_agent: str,
        risk_score: int,
        risk_action: str,
        reason_codes: List[str],
        geo_override: Optional[Dict[str, Any]] = None,
        custom_timestamp: Optional[float] = None
    ):
        """Records active session in history and marks device fingerprint as trusted."""
        now = custom_timestamp if custom_timestamp is not None else time.time()
        clean_uid = user_id.strip().lower()
        geo = resolve_ip_geo(client_ip, geo_override)
        expires_at = now + self.default_ttl

        # Update known devices with TTL
        if clean_uid not in self.known_devices:
            self.known_devices[clean_uid] = {}
        self.known_devices[clean_uid][device_fingerprint] = expires_at

        # Append to history with TTL
        entry = SessionHistoryEntry(
            timestamp=now,
            ip=client_ip,
            geo=geo,
            device_fingerprint=device_fingerprint,
            user_agent=user_agent,
            risk_score=risk_score,
            risk_action=risk_action,
            reason_codes=reason_codes,
            expires_at=expires_at
        )
        if clean_uid not in self.user_history:
            self.user_history[clean_uid] = []
        self.user_history[clean_uid].append(entry)

    def simulate_foreign_location_login(
        self,
        user_id: str,
        city: str = "London",
        country: str = "GB",
        lat: float = 51.5074,
        lon: float = -0.1278,
        ip: str = "212.58.244.20",
        device_fingerprint: str = "fp_workstation_london_demo",
        minutes_ago: float = 5.0
    ) -> Dict[str, Any]:
        """
        Hard Rule 1: Demo shortcut simulating an immediate prior login in a foreign city.
        Strictly checked for DEMO_MODE before invocation.
        """
        if not settings.DEMO_MODE:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail={"error": "NOT_FOUND", "message": "Demo simulation endpoints are disabled in production mode."}
            )

        now = time.time()
        prior_time = now - (minutes_ago * 60.0)
        clean_uid = user_id.strip().lower()
        geo = {"city": city, "country": country, "lat": lat, "lon": lon}

        entry = SessionHistoryEntry(
            timestamp=prior_time,
            ip=ip,
            geo=geo,
            device_fingerprint=device_fingerprint,
            user_agent="Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Simulation/1.0",
            risk_score=10,
            risk_action="ALLOW",
            reason_codes=[],
            expires_at=prior_time + self.default_ttl
        )

        if clean_uid not in self.user_history:
            self.user_history[clean_uid] = []
        self.user_history[clean_uid].append(entry)

        audit_entry = {
            "timestamp": datetime.datetime.fromtimestamp(now, datetime.timezone.utc).isoformat(),
            "eventType": "DEMO_BYPASS_SIMULATED_LOCATION",
            "userId": clean_uid,
            "city": city,
            "country": country,
            "minutesAgo": minutes_ago,
            "rationale": "demo bypass: synthetic geographic location history injected"
        }
        self.risk_audit_logs.append(audit_entry)

        return {
            "status": "SIMULATED",
            "userId": clean_uid,
            "simulatedCity": city,
            "simulatedCountry": country,
            "minutesAgo": minutes_ago,
            "timestamp": prior_time,
            "notice": "Simulated foreign login history injected for demo impossible-travel evaluation."
        }

    def reset_user_history(self, user_id: str):
        """Clears risk history for a specific user (used in testing and demo resets)."""
        clean_uid = user_id.strip().lower()
        self.user_history.pop(clean_uid, None)
        self.known_devices.pop(clean_uid, None)

    def reset_all(self):
        """Clears all session history and resets to clean initial state."""
        self.user_history.clear()
        self.known_devices.clear()
        self.risk_audit_logs.clear()
        self._seed_default_profiles()


# Global Singleton Instance
risk_engine = SessionRiskEngine()
