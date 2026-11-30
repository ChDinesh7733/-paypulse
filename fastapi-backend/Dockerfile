# ==============================================================================
# PayPulse High-Performance Unified FinTech Container
# Python 3.11 FastAPI Core + Pre-Built React 18 3D Frontend
# ==============================================================================
FROM python:3.11-slim

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    gcc \
    python3-dev \
    && rm -rf /var/lib/apt/lists/*

RUN pip install --no-cache-dir --upgrade pip

COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

COPY . ./fastapi-backend/
COPY ../frontend/dist/ ./frontend/dist/

EXPOSE 8000

ENV PORT=8000 \
    PYTHONUNBUFFERED=1 \
    SMT_GUARD_ENABLED=true \
    PQC_HYBRID_ENABLED=true \
    CRDT_LEDGER_ENABLED=true \
    ZK402_ENABLED=true \
    POLI_ENABLED=true

WORKDIR /app/fastapi-backend

CMD ["sh", "-c", "python -m uvicorn main:app --host 0.0.0.0 --port ${PORT:-8000}"]
