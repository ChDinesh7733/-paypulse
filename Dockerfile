# ==============================================================================
# PayPulse High-Performance Unified FinTech Container
# Python 3.11 FastAPI Core + Pre-Built React 18 3D Frontend
# ==============================================================================
FROM python:3.11-slim

WORKDIR /app

# Install minimal compiler tools in case binary wheels need compilation
RUN apt-get update && apt-get install -y --no-install-recommends \
    gcc \
    python3-dev \
    && rm -rf /var/lib/apt/lists/*

# Upgrade pip
RUN pip install --no-cache-dir --upgrade pip

# Install Python requirements
COPY fastapi-backend/requirements.txt ./fastapi-backend/requirements.txt
RUN pip install --no-cache-dir -r ./fastapi-backend/requirements.txt

# Copy FastAPI backend code
COPY fastapi-backend/ ./fastapi-backend/

# Copy pre-compiled React 18 production bundle
COPY frontend/dist/ ./frontend/dist/

EXPOSE 8000

ENV PORT=8000 \
    PYTHONUNBUFFERED=1 \
    SMT_GUARD_ENABLED=true \
    PQC_HYBRID_ENABLED=true \
    CRDT_LEDGER_ENABLED=true \
    ZK402_ENABLED=true \
    POLI_ENABLED=true

WORKDIR /app/fastapi-backend

# Start Uvicorn HTTP server
CMD ["sh", "-c", "python -m uvicorn main:app --host 0.0.0.0 --port ${PORT:-8000}"]
