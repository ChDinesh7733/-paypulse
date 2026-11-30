import time
import uuid
import threading
from typing import Tuple, Dict, Any, Optional
import redis
from fastapi import HTTPException, status
from config import settings

class SlidingWindowRateLimiter:
    """
    Industry-Standard Sliding-Window Rate Limiter.
    Enforces 'Max N transactions per second per user' using Redis Sorted Sets (ZSET).
    
    Algorithm:
    1. Key: 'rate_limit:user:{user_id}'
    2. Evict timestamps older than (current_time - window_seconds) via ZREMRANGEBYSCORE.
    3. Count remaining timestamps in the sliding window via ZCARD.
    4. If count >= limit, reject with HTTP 429 and compute precise Retry-After header.
    5. If count < limit, append current timestamp via ZADD and refresh TTL.
    """

    def __init__(self, redis_url: str = settings.REDIS_URL, max_requests: int = settings.RATE_LIMIT_MAX_REQUESTS, window_seconds: float = settings.RATE_LIMIT_WINDOW_SECONDS):
        self.max_requests = max_requests
        self.window_seconds = window_seconds
        self.redis_client = None
        self._in_memory_store: Dict[str, list] = {}
        self._lock = threading.Lock()
        
        # Attempt connection to Redis
        try:
            client = redis.Redis.from_url(redis_url, socket_timeout=0.5, socket_connect_timeout=0.5)
            client.ping()
            self.redis_client = client
            self.is_connected = True
        except Exception:
            self.redis_client = None
            self.is_connected = False

    def is_allowed(self, user_id: str) -> Tuple[bool, Dict[str, Any]]:
        """
        Evaluates whether user_id is permitted to execute a transaction within the sliding window.
        Returns: (allowed: bool, metadata: dict)
        """
        now = time.time()
        window_start = now - self.window_seconds
        key = f"rate_limit:user:{user_id}"

        # Path A: Real Redis Sorted Set (ZSET)
        if self.redis_client and self.is_connected:
            try:
                pipe = self.redis_client.pipeline()
                # 1. Remove timestamps older than window_start
                pipe.zremrangebyscore(key, 0, window_start)
                # 2. Get count of requests in current window
                pipe.zcard(key)
                # 3. Add current request
                req_uuid = f"{now}:{uuid.uuid4().hex[:8]}"
                pipe.zadd(key, {req_uuid: now})
                # 4. Set TTL on key
                pipe.expire(key, max(2, int(self.window_seconds) + 2))
                
                results = pipe.execute()
                current_count = results[1] # count BEFORE adding current request

                if current_count >= self.max_requests:
                    # Remove the request we just added since it was rejected
                    self.redis_client.zrem(key, req_uuid)
                    return False, {
                        "allowed": False,
                        "limit": self.max_requests,
                        "remaining": 0,
                        "current_count": current_count,
                        "retry_after": round(self.window_seconds, 2),
                        "mode": "redis_cluster"
                    }

                return True, {
                    "allowed": True,
                    "limit": self.max_requests,
                    "remaining": self.max_requests - current_count - 1,
                    "current_count": current_count + 1,
                    "retry_after": 0.0,
                    "mode": "redis_cluster"
                }
            except Exception:
                # If Redis fails mid-operation, degrade to in-memory fallback
                self.is_connected = False

        # Path B: Thread-Safe In-Memory Sorted Set (Zero-Dependency Fallback)
        with self._lock:
            if key not in self._in_memory_store:
                self._in_memory_store[key] = []
            
            # Prune expired timestamps
            self._in_memory_store[key] = [t for t in self._in_memory_store[key] if t > window_start]
            current_count = len(self._in_memory_store[key])

            if current_count >= self.max_requests:
                earliest = self._in_memory_store[key][0]
                retry_after = max(0.01, round((earliest + self.window_seconds) - now, 2))
                return False, {
                    "allowed": False,
                    "limit": self.max_requests,
                    "remaining": 0,
                    "current_count": current_count,
                    "retry_after": retry_after,
                    "mode": "in_memory_emulation"
                }

            # Record current timestamp
            self._in_memory_store[key].append(now)
            return True, {
                "allowed": True,
                "limit": self.max_requests,
                "remaining": self.max_requests - current_count - 1,
                "current_count": current_count + 1,
                "retry_after": 0.0,
                "mode": "in_memory_emulation"
            }

    def check_rate_limit(self, user_id: str):
        """
        FastAPI dependency/guard. Raises HTTP 429 if the user exceeds the rate limit.
        """
        allowed, meta = self.is_allowed(user_id)
        if not allowed:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail={
                    "error": "RATE_LIMIT_EXCEEDED",
                    "message": f"Rate limit exceeded: Maximum {self.max_requests} transactions per second per user.",
                    "userId": user_id,
                    "limit": meta["limit"],
                    "remaining": meta["remaining"],
                    "retryAfterSeconds": meta["retry_after"],
                    "backendStorage": meta["mode"]
                },
                headers={
                    "X-RateLimit-Limit": str(self.max_requests),
                    "X-RateLimit-Remaining": "0",
                    "Retry-After": str(meta["retry_after"])
                }
            )
        return meta

# Global singleton instance
rate_limiter = SlidingWindowRateLimiter()
