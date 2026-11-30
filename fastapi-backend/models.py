import datetime
import json
import uuid
import hashlib
from typing import Generator, Optional
from sqlalchemy import (
    create_engine,
    Column,
    Integer,
    String,
    Float,
    DateTime,
    Text,
    Index
)
from sqlalchemy.orm import declarative_base, sessionmaker, Session
from config import settings

Base = declarative_base()

def compute_hash_chain_link(prev_hash: Optional[str], sequence_num: int, event_type: str, amount: float, payload_json: str) -> str:
    """Computes deterministic SHA-256 link for the immutable EventJournal chain."""
    h_prev = prev_hash or "0" * 64
    material = f"{h_prev}:{sequence_num}:{event_type}:{amount:.2f}:{payload_json}"
    return hashlib.sha256(material.encode("utf-8")).hexdigest()

class EventJournal(Base):
    """
    Immutable Append-Only Event Ledger (Event Sourcing).
    Zero SQL UPDATE statements are ever executed on this table.
    Balances are pure CQRS projections derived by folding over this event stream.
    Each event links cryptographically to its predecessor via prev_hash -> event_hash (Hash Chain).
    """
    __tablename__ = "event_journal"

    id = Column(Integer, primary_key=True, autoincrement=True)
    event_id = Column(String(64), unique=True, index=True, default=lambda: str(uuid.uuid4()))
    stream_id = Column(String(128), index=True, nullable=False) # e.g. "wallet:usr_demo"
    event_type = Column(String(64), index=True, nullable=False) # e.g. "PAYMENT_DEBITED", "PAYMENT_CREDITED"
    amount = Column(Float, nullable=False)
    currency = Column(String(8), default="INR")
    sequence_num = Column(Integer, nullable=False)
    payload_json = Column(Text, nullable=False)
    prev_hash = Column(String(64), nullable=True)
    event_hash = Column(String(64), nullable=True)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc), index=True)

    __table_args__ = (
        Index("idx_stream_seq", "stream_id", "sequence_num"),
    )

    def to_dict(self):
        return {
            "id": self.id,
            "eventId": self.event_id,
            "streamId": self.stream_id,
            "eventType": self.event_type,
            "amount": self.amount,
            "currency": self.currency,
            "sequenceNum": self.sequence_num,
            "prevHash": self.prev_hash,
            "eventHash": self.event_hash,
            "payload": json.loads(self.payload_json) if self.payload_json else {},
            "createdAt": self.created_at.isoformat() if self.created_at else None
        }

class AccountBalanceProjection(Base):
    """
    CQRS Read-Model Projection for high-throughput reads.
    Rebuilt asynchronously or on-demand from the immutable EventJournal.
    """
    __tablename__ = "account_balance_projections"

    account_id = Column(String(128), primary_key=True, index=True)
    balance = Column(Float, default=0.0, nullable=False)
    in_flight = Column(Float, default=0.0, nullable=False)
    last_sequence_num = Column(Integer, default=0, nullable=False)
    updated_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "accountId": self.account_id,
            "balance": self.balance,
            "inFlight": self.in_flight,
            "lastSequenceNum": self.last_sequence_num,
            "updatedAt": self.updated_at.isoformat() if self.updated_at else None
        }

class AccountSnapshot(Base):
    """
    Periodic Snapshot of Account State.
    Enables O(1) state recovery by loading the latest snapshot and replaying
    only delta events since last_sequence_num, avoiding O(N) full stream scan.
    """
    __tablename__ = "account_snapshots"

    id = Column(Integer, primary_key=True, autoincrement=True)
    stream_id = Column(String(128), index=True, nullable=False)
    sequence_num = Column(Integer, nullable=False)
    balance = Column(Float, nullable=False)
    state_hash = Column(String(64), nullable=False)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "id": self.id,
            "streamId": self.stream_id,
            "sequenceNum": self.sequence_num,
            "balance": self.balance,
            "stateHash": self.state_hash,
            "createdAt": self.created_at.isoformat() if self.created_at else None
        }

class TransactionalOutbox(Base):
    """
    Transactional Outbox Pattern.
    Guarantees reliable message publication without dual-write distributed transaction hazards.
    """
    __tablename__ = "transactional_outbox"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    event_type = Column(String(64), nullable=False)
    payload_json = Column(Text, nullable=False)
    status = Column(String(32), default="PENDING", index=True) # PENDING, PUBLISHED, FAILED
    retry_count = Column(Integer, default=0)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "id": self.id,
            "eventType": self.event_type,
            "payload": json.loads(self.payload_json) if self.payload_json else {},
            "status": self.status,
            "retryCount": self.retry_count,
            "createdAt": self.created_at.isoformat() if self.created_at else None
        }

class SagaInstance(Base):
    """
    Persisted Saga State Machine for Payment Flows.
    Orchestrates: AUTHORIZE -> HOLD -> CAPTURE -> SETTLE.
    On failure, dispatches backward compensating transactions: COMPENSATING -> COMPENSATED.
    """
    __tablename__ = "saga_instances"

    saga_id = Column(String(64), primary_key=True, default=lambda: f"saga_{uuid.uuid4().hex[:12]}")
    payment_id = Column(String(64), unique=True, index=True, nullable=False)
    user_id = Column(String(64), index=True, nullable=False)
    amount = Column(Float, nullable=False)
    currency = Column(String(8), default="INR")
    status = Column(String(32), default="STARTED", index=True) # STARTED, IN_PROGRESS, SETTLED, COMPENSATING, COMPENSATED, FAILED
    current_step = Column(String(32), default="INIT") # INIT, AUTHORIZE, HOLD, CAPTURE, SETTLE, COMPENSATE
    retries = Column(Integer, default=0)
    payload_json = Column(Text, nullable=False)
    error_message = Column(Text, nullable=True)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))
    updated_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "sagaId": self.saga_id,
            "paymentId": self.payment_id,
            "userId": self.user_id,
            "amount": self.amount,
            "currency": self.currency,
            "status": self.status,
            "currentStep": self.current_step,
            "retries": self.retries,
            "payload": json.loads(self.payload_json) if self.payload_json else {},
            "errorMessage": self.error_message,
            "createdAt": self.created_at.isoformat() if self.created_at else None,
            "updatedAt": self.updated_at.isoformat() if self.updated_at else None
        }

class SagaStepLog(Base):
    """
    Immutable trace log for each step of a Saga execution.
    Provides complete auditability for forward steps and backward compensations.
    """
    __tablename__ = "saga_step_logs"

    id = Column(Integer, primary_key=True, autoincrement=True)
    saga_id = Column(String(64), index=True, nullable=False)
    step_name = Column(String(32), nullable=False)
    action_type = Column(String(16), default="FORWARD") # FORWARD, COMPENSATION
    status = Column(String(16), nullable=False) # SUCCESS, FAILED
    latency_ms = Column(Float, default=0.0)
    details_json = Column(Text, nullable=True)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "id": self.id,
            "sagaId": self.saga_id,
            "stepName": self.step_name,
            "actionType": self.action_type,
            "status": self.status,
            "latencyMs": self.latency_ms,
            "details": json.loads(self.details_json) if self.details_json else {},
            "createdAt": self.created_at.isoformat() if self.created_at else None
        }

class IdempotencyRecord(Base):
    """
    Durable Idempotency Record Store.
    Protects against duplicate charges across server restarts and distributed worker clusters.
    """
    __tablename__ = "idempotency_records"

    idempotency_key = Column(String(128), primary_key=True)
    user_id = Column(String(64), index=True, nullable=False)
    payload_hash = Column(String(64), nullable=False) # SHA-256 of request payload
    status_code = Column(Integer, nullable=False)
    response_json = Column(Text, nullable=False)
    created_at = Column(DateTime, default=lambda: datetime.datetime.now(datetime.timezone.utc))

    def to_dict(self):
        return {
            "idempotencyKey": self.idempotency_key,
            "userId": self.user_id,
            "payloadHash": self.payload_hash,
            "statusCode": self.status_code,
            "response": json.loads(self.response_json) if self.response_json else {},
            "createdAt": self.created_at.isoformat() if self.created_at else None
        }

# Database Engine & Session Factory Setup
connect_args = {"check_same_thread": False} if settings.DATABASE_URL.startswith("sqlite") else {}
engine = create_engine(settings.DATABASE_URL, connect_args=connect_args)
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)

def init_db():
    Base.metadata.create_all(bind=engine)

def get_db() -> Generator[Session, None, None]:
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()

