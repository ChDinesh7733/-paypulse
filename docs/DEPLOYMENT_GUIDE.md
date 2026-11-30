# PayPulse 1-Click Cloud Deployment & Recruiter Access Guide

This guide walks through deploying the entire PayPulse FinTech ecosystem to **Vercel** (Frontend) and **Render / Railway / Supabase** (Backend, Redis, and PostgreSQL) with zero manual infrastructure provisioning.

---

## 1. Quick Access: Pre-Seeded Demo Credentials

Recruiters and interviewers **do not need to sign up or create accounts**. Use these pre-configured credentials directly on the live dashboard:

| User Role | User ID / Login | PIN / Secret | Pre-Seeded State & Permissions |
| :--- | :--- | :--- | :--- |
| **Demo Payer / Treasury User** | `usr_demo` | `1234` | **₹50,000.00 INR** Genesis balance, append-only event stream, active VPA: `usr_demo@paypulse` |
| **Maker-Checker Admin / Auditor** | `usr_admin` | `admin123` | Role: `ADMIN` / `CHECKER`. Dual-control approval rights for payments `> ₹50,000 INR`, circuit breaker kill-switch |
| **Autonomous AI Agent** | `agent_cloud_procurement` | Biscuit Datalog Token | Cap: `₹5,000 INR/day`, Groth16 zk402 capability proofs, rate-limited to 5 req/s |
| **Merchant Counterparty** | `merch_cloud_gpu` | `sk_live_agent_402_x` | Settles instant HTTP 402 AI micro-payments with automatic nullifier verification |

---

## 2. Deploying the Backend (FastAPI + Redis + PostgreSQL on Render)

### Option A: 1-Click Render Blueprint (Recommended)

1. Fork or push this repository to your GitHub account (`https://github.com/<your-username>/paypulse`).
2. Log in to [Render Dashboard](https://dashboard.render.com/).
3. Click **"New +"** $\to$ **"Blueprint"**.
4. Connect your GitHub repository.
5. Render reads `render.yaml` and will automatically spin up:
   - **`paypulse-backend`**: Python 3.13 Web Service running FastAPI & Uvicorn.
   - **`paypulse-redis`**: Managed Redis instance for Redlock distributed locking & rate limiting.
   - **`paypulse-postgres`**: Managed PostgreSQL instance with append-only event sourcing tables.
6. Click **"Apply"**. Once deployed, copy your backend URL (e.g., `https://paypulse-backend.onrender.com`).

### Option B: Deploying via Docker / Railway

If using [Railway](https://railway.app):
1. Click **"New Project"** $\to$ **"Deploy from GitHub repo"**.
2. Set Root Directory to `/fastapi-backend`.
3. Add a **Redis** plugin and **PostgreSQL** plugin.
4. Set the environment variables:
   ```bash
   DATABASE_URL=${{Postgres.DATABASE_URL}}
   REDIS_URL=${{Redis.REDIS_URL}}
   SMT_GUARD_ENABLED=true
   PQC_HYBRID_ENABLED=true
   CRDT_LEDGER_ENABLED=true
   ZK402_ENABLED=true
   POLI_ENABLED=true
   ```
5. Railway deploys the FastAPI container with health checks at `/api/v1/health`.

---

## 3. Deploying the Frontend to Vercel

1. Log in to [Vercel Dashboard](https://vercel.com/).
2. Click **"Add New..."** $\to$ **"Project"**.
3. Import your PayPulse GitHub repository.
4. In the configuration settings:
   - **Framework Preset**: `Vite`
   - **Root Directory**: `frontend` (or `paypulse-ui`)
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
5. Under **Environment Variables**, add:
   ```bash
   VITE_FASTAPI_BASE=https://paypulse-backend.onrender.com
   VITE_API_BASE=https://paypulse-backend.onrender.com
   ```
   *(Replace with your actual deployed Render or Railway backend URL)*
6. Click **"Deploy"**. Vercel will build and assign an instant production URL (e.g., `https://paypulse-fintech.vercel.app`).
7. Thanks to `frontend/vercel.json`, all `/api/*` requests automatically proxy to your backend, and all client-side routes fallback to `index.html`.

---

## 4. Post-Deployment Verification Checklist

Once deployed, verify the live system using these quick checks:

```bash
# 1. Verify Backend Health & Diagnostic Probe:
curl -s https://paypulse-backend.onrender.com/api/v1/health
# Response: {"status":"UP","services":{"database":"CONNECTED","redis":"CONNECTED"}}

# 2. Verify SMT Proof Guard Status:
curl -s https://paypulse-backend.onrender.com/api/v1/smt/status
# Response: {"enabled":true,"engine":"Z3 QF_LRA Solver"}

# 3. Verify Hybrid PQC Diagnostics:
curl -s https://paypulse-backend.onrender.com/api/v1/pqc/status
# Response: {"pqcEnabled":true,"algorithm":"ML-DSA-65"}

# 4. Verify PoLI Telemetry Engine:
curl -s https://paypulse-backend.onrender.com/api/v1/poli/status
# Response: {"enabled":true,"railsMonitored":4}
```

---

## 5. Local Standalone Development (Zero Cloud Required)

If running locally without cloud services:

```powershell
# In PowerShell:
# 1. Launch FastAPI Backend with In-Memory / SQLite Fallback:
cd fastapi-backend
python -m pip install -r requirements.txt
uvicorn main:app --port 8000 --reload

# 2. In a second terminal, launch the React Frontend:
cd frontend
npm install
npm run dev
```

Visit `http://localhost:3000` to interact with the full platform locally.
