import asyncio
import json
import hashlib
import time
import uuid
from typing import Dict, Any, List
import redis
from config import settings
from models import SessionLocal, TransactionalOutbox, EventJournal

class OutboxWorker:
    """
    Simulated Kafka / Message Queue via Redis Pub/Sub & Transactional Outbox.
    Decouples payment state persistence from asynchronous receipt generation,
    fraud detection, and Saga compensations.
    """

    def __init__(self, redis_url: str = settings.REDIS_URL):
        self.redis_url = redis_url
        self.channel = "events.payment.settled"
        self.processed_count = 0
        self.published_events: List[Dict[str, Any]] = []
        self._running = False
        self._in_memory_queue: asyncio.Queue = None
        self.redis_client = None

        # Check Redis connection once on startup
        try:
            client = redis.Redis.from_url(redis_url, socket_timeout=0.2, socket_connect_timeout=0.2)
            client.ping()
            self.redis_client = client
        except Exception:
            self.redis_client = None

    async def start(self):
        """Starts the asynchronous consumer loop."""
        self._running = True
        self._in_memory_queue = asyncio.Queue()
        asyncio.create_task(self._consumer_loop())

    async def stop(self):
        self._running = False

    async def publish_event(self, event_type: str, payload: Dict[str, Any]):
        """
        Publishes an outbox event to the queue.
        Attempts Redis Pub/Sub, falls back gracefully to async queue.
        """
        message = {
            "id": str(uuid.uuid4()),
            "eventType": event_type,
            "payload": payload,
            "timestamp": time.time()
        }
        
        if self.redis_client:
            try:
                self.redis_client.publish(self.channel, json.dumps(message))
            except Exception:
                self.redis_client = None

        if self._in_memory_queue:
            await self._in_memory_queue.put(message)

        return message

    async def _consumer_loop(self):
        """Asynchronously consumes outbox events, simulates Kafka batch processing."""
        while self._running:
            try:
                # Wait for next event
                message = await asyncio.wait_for(self._in_memory_queue.get(), timeout=1.0)
                await self._process_event(message)
                self._in_memory_queue.task_done()
            except asyncio.TimeoutError:
                continue
            except Exception:
                await asyncio.sleep(0.5)

    async def _process_event(self, message: Dict[str, Any]):
        """Processes an outbox event: calculates SHA-256 receipt digest and updates DB."""
        payload = message.get("payload", {})
        tx_id = payload.get("tx_id", str(uuid.uuid4()))
        amount = payload.get("amount", 0.0)

        # 1. Compute Cryptographic SHA-256 Receipt Fingerprint
        raw_stamp = f"{tx_id}:{amount}:INR:SUCCESS:{message.get('timestamp')}"
        sha256_digest = hashlib.sha256(raw_stamp.encode()).hexdigest().upper()
        
        message["receiptSha256"] = sha256_digest
        message["processedAt"] = time.time()
        
        self.published_events.append(message)
        if len(self.published_events) > 50:
            self.published_events.pop(0)
            
        self.processed_count += 1

        # 2. Update Database Outbox status to PUBLISHED
        db = SessionLocal()
        try:
            outbox_entry = db.query(TransactionalOutbox).filter(TransactionalOutbox.id == message.get("id")).first()
            if outbox_entry:
                outbox_entry.status = "PUBLISHED"
                db.commit()
        except Exception:
            db.rollback()
        finally:
            db.close()

    def get_stats(self) -> Dict[str, Any]:
        return {
            "queueName": self.channel,
            "processedCount": self.processed_count,
            "lastEvent": self.published_events[-1] if self.published_events else None,
            "status": "RUNNING" if self._running else "STOPPED"
        }

# Global singleton outbox worker
outbox_worker = OutboxWorker()
