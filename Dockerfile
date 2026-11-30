# ==============================================================================
# PayPulse High-Performance Unified FinTech Container
# Multi-stage build: React 18 3D Frontend + Python 3.11 FastAPI Core
# ==============================================================================

# Stage 1: Build React 18 Production Bundle
FROM node:20-alpine AS frontend-builder
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm install
COPY frontend/ ./
RUN npm run build

# Stage 2: Production Python FinTech Runtime
FROM python:3.11-slim AS runtime
WORKDIR /app

# Install system dependencies
RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential \
    curl \
    && rm -rf /var/lib/apt/lists/*

# Install Python requirements
COPY fastapi-backend/requirements.txt ./fastapi-backend/requirements.txt
RUN pip install --no-cache-dir -r ./fastapi-backend/requirements.txt

# Copy FastAPI backend code
COPY fastapi-backend/ ./fastapi-backend/

# Copy compiled React frontend assets from Stage 1
COPY --from=frontend-builder /build/frontend/dist ./frontend/dist

# Expose default HTTP port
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
CMD ["sh", "-c", "uvicorn main:app --host 0.0.0.0 --port ${PORT}"]
