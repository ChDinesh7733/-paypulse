import os

class Settings:
    PROJECT_NAME: str = "PayPulse Unified Modern Stack"
    VERSION: str = "2.0.0"
    API_V1_PREFIX: str = "/api/v1"
    
    # Database: PostgreSQL with seamless SQLite fallback anchored to backend directory
    _db_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "paypulse_events.db").replace("\\", "/")
    DATABASE_URL: str = os.getenv("DATABASE_URL", f"sqlite:///{_db_path}")

    
    # Redis: Redis URL with fallback detection
    REDIS_URL: str = os.getenv("REDIS_URL", "redis://localhost:6379/0")
    
    # Sliding-Window Rate Limiter Specifications: 5 requests per second per user
    RATE_LIMIT_MAX_REQUESTS: int = int(os.getenv("RATE_LIMIT_MAX_REQUESTS", "5"))
    RATE_LIMIT_WINDOW_SECONDS: float = float(os.getenv("RATE_LIMIT_WINDOW_SECONDS", "1.0"))
    
    # Demo Mode Guard (HARD RULE 1: Demo shortcuts exist ONLY when DEMO_MODE=true)
    DEMO_MODE: bool = os.getenv("DEMO_MODE", "true").lower() in ("true", "1", "yes")
    TLS_VERSION: str = "TLS 1.3"
    HASHING_ALGORITHM: str = "Argon2id"
    ENVIRONMENT_NAME: str = "Demo Environment - Simulated Settlement Rails" if os.getenv("DEMO_MODE", "true").lower() in ("true", "1", "yes") else "Production Enclave"
    CSRF_SECRET: str = os.getenv("CSRF_SECRET", "paypulse_csrf_hmac_secret_key_prod_safe_2026")

    # Server Host & Port
    HOST: str = os.getenv("HOST", "0.0.0.0")
    PORT: int = int(os.getenv("PORT", "8000"))

settings = Settings()
