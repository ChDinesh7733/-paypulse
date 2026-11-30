"""
PayPulse Real-Time ML Fraud Detection Microservice.
FastAPI REST Interface exposing sub-millisecond inference and health metrics.
"""

from fastapi import FastAPI, HTTPException, status
from pydantic import BaseModel, Field
from typing import Optional, List, Dict, Any
import time
import uvicorn
from model import fraud_model

app = FastAPI(
    title="PayPulse ML Fraud Radar",
    description="Real-Time Machine Learning Anomaly Detection Microservice for FinTech Payment Processing",
    version="1.0.0"
)

class TransactionEvaluationRequest(BaseModel):
    transaction_id: Optional[str] = Field(None, example="tx_4f82a17b")
    source_wallet_id: Optional[str] = Field(None, example="wlt_91a27e")
    target_wallet_id: Optional[str] = Field(None, example="wlt_88bf20")
    amount: float = Field(..., gt=0, example=1250.00, description="Payment amount in INR/USD")
    velocity_count: int = Field(default=0, ge=0, example=2, description="Recent payments in 10-minute window")
    hour_of_day: Optional[int] = Field(None, ge=0, le=23, example=14, description="Hour in UTC (0-23)")
    target_account_entropy: Optional[float] = Field(default=0.1, ge=0.0, le=1.0, description="Counterparty risk score")

class TransactionEvaluationResponse(BaseModel):
    transaction_id: Optional[str]
    risk_score: float
    decision: str
    risk_tier: str
    is_anomaly: bool
    raw_decision_score: float
    anomaly_factors: List[str]
    inference_latency_ms: float
    features_evaluated: Dict[str, Any]

@app.get("/health", tags=["Telemetry"])
def health_check():
    return {
        "status": "UP",
        "service": "paypulse-ml-fraud-detector",
        "model_type": "IsolationForest",
        "model_trained": fraud_model.is_trained,
        "n_estimators": fraud_model.model.n_estimators,
        "timestamp": time.time()
    }

@app.post("/api/v1/fraud/evaluate", response_model=TransactionEvaluationResponse, tags=["Inference"])
def evaluate_transaction(req: TransactionEvaluationRequest):
    start_time = time.perf_counter()
    
    hour = req.hour_of_day
    if hour is None:
        hour = time.gmtime().tm_hour

    entropy = req.target_account_entropy if req.target_account_entropy is not None else 0.1
    # Check if unverified target
    if req.target_wallet_id and (req.target_wallet_id.startswith("0000") or "unknown" in req.target_wallet_id.lower()):
        entropy = 0.85

    result = fraud_model.score_transaction(
        amount=req.amount,
        velocity_count=req.velocity_count,
        hour_of_day=hour,
        target_account_entropy=entropy
    )

    elapsed_ms = (time.perf_counter() - start_time) * 1000.0

    return TransactionEvaluationResponse(
        transaction_id=req.transaction_id,
        risk_score=result["risk_score"],
        decision=result["decision"],
        risk_tier=result["risk_tier"],
        is_anomaly=result["is_anomaly"],
        raw_decision_score=result["raw_decision_score"],
        anomaly_factors=result["anomaly_factors"],
        inference_latency_ms=round(elapsed_ms, 3),
        features_evaluated=result["features_evaluated"]
    )

if __name__ == "__main__":
    uvicorn.run("main:app", host="0.0.0.0", port=8091, reload=False, log_level="info")
