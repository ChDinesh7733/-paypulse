# PayPulse Frontier Lab - Stage 7: FlowScore (Alternative Credit Scoring)

## 1. Overview & Problem Statement
Traditional credit bureaus (FICO, Experian, CIBIL) evaluate creditworthiness primarily through historical debt servicing records (existing credit cards, mortgages, auto loans). This structure creates a persistent barrier for "credit invisible" segments:
- **Gig Economy Workers & Freelancers**: Irregular, multi-client income streams that standard bureau underwriting models mark as volatile.
- **Thin-File / New-to-Credit Individuals**: Consumers with zero formal debt history despite substantial recurring liquid inflows.
- **Early-Stage Digital SMBs**: High transactional cash flow with minimal collateral.

**FlowScore** provides **real-time cash-flow underwriting**, evaluating live payment streams, bank statements, and wallet ledger events to generate an alternative credit score (**300 to 850**) accompanied by automated credit line sizing and CFPB/FCRA-compliant Adverse Action explainability factors.

---

## 2. Quantitative Feature Engineering & Mathematical Model

FlowScore extracts key econometric indicators from historical transaction sequences:

1. **Savings Rate Ratio ($S_R$)**:
   $$S_R = \frac{\sum \text{Inflows} - \sum \text{Outflows}}{\sum \text{Inflows}}$$
   Measures net capital retention (Weight: $30\%$, up to $165$ points).
2. **Inflow Cadence Regularity ($R_{\text{inflow}}$)**:
   $$R_{\text{inflow}} = \max\left(0.1, \min\left(1.0, 1.0 - 0.5 \times \frac{\sigma_{\Delta t}}{\mu_{\Delta t}}\right)\right)$$
   Measures the coefficient of variation ($CV$) between consecutive receivable dates (Weight: $25\%$, up to $137.5$ points).
3. **Liquidity Buffer Runway ($B_{\text{days}}$)**:
   $$B_{\text{days}} = \frac{\text{Median Daily Balance}}{\text{Average Daily Outflow}}$$
   Evaluates how many days operating liquidity can sustain essential outflows without new inflows (Weight: $25\%$, up to $137.5$ points).
4. **Net Cash Momentum ($M_{\text{cash}}$)**:
   Directional slope comparing net cash flow in the recent half vs older half of the transaction window (Weight: $10\%$, up to $55$ points).
5. **Discretionary Spending Ratio ($D_R$)**:
   Fraction of total expenditure allocated to non-essential discretionary categories (Weight: $10\%$, up to $55$ points).
6. **NSF & Overdraft Penalties**:
   $-45$ points subtracted for each zero-balance breach or failed debit event.

---

## 3. Score Tiers & Underwriting Decision Matrix

$$\text{FlowScore} = \text{clamp}_{[300, 850]}\left(300 + P_{\text{savings}} + P_{\text{cadence}} + P_{\text{buffer}} + P_{\text{momentum}} + P_{\text{discretionary}} - P_{\text{NSF}}\right)$$

| Score Range | Credit Tier | Underwriting Decision | Credit Line Sizing Formula | Adverse Action |
|---|---|---|---|---|
| **750 – 850** | **`EXCELLENT`** | `APPROVED` | $\min(\$15,000, 3.0 \times \text{Net Monthly Savings})$ | None |
| **670 – 749** | **`GOOD`** | `APPROVED` | $\min(\$8,000, 1.8 \times \text{Net Monthly Savings})$ | None |
| **580 – 669** | **`FAIR`** | `CONDITIONAL_APPROVAL` | $\min(\$2,500, 0.75 \times \text{Net Monthly Savings})$ | Generated with weekly monitoring |
| **300 – 579** | **`POOR`** | `DECLINED` | $\$0.00$ | Statutory Adverse Action Notice citing top risk drivers |

---

## 4. API Endpoints (Port 8100)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/flowscore/profiles` | Registers applicant profile |
| `POST` | `/api/v1/flowscore/transactions/batch` | Ingests a batch of cash-flow transactions |
| `POST` | `/api/v1/flowscore/underwrite/{userId}` | Runs real-time feature extraction and evaluates credit line |
| `GET` | `/api/v1/flowscore/underwrite/{userId}/latest` | Retrieves latest underwriting assessment with explainability factor breakdown |
| `GET` | `/api/v1/flowscore/profiles/{userId}` | Retrieves applicant profile snapshot |
| `GET` | `/api/v1/flowscore/profiles` | Lists all applicant profiles |
| `POST` | `/api/v1/flowscore/benchmark` | Runs empirical latency benchmarks ($p50/p95$) across multi-month cash flow streams |

---

## 5. Quickstart & Verification (cURL Examples)

### 1. Register an Applicant Profile
```bash
curl -X POST http://localhost:8100/api/v1/flowscore/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user_consultant_anita",
    "userName": "Anita Desai",
    "employmentType": "MANAGEMENT_CONSULTANT"
  }'
```

### 2. Ingest Transaction Stream
```bash
curl -X POST http://localhost:8100/api/v1/flowscore/transactions/batch \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user_consultant_anita",
    "transactions": [
      {
        "direction": "INFLOW",
        "amount": 5000.00,
        "category": "CLIENT_RETAINER",
        "postBalance": 5000.00,
        "timestamp": "2026-10-01T10:00:00Z"
      },
      {
        "direction": "OUTFLOW",
        "amount": 1800.00,
        "category": "RENT",
        "postBalance": 3200.00,
        "timestamp": "2026-10-05T10:00:00Z"
      },
      {
        "direction": "INFLOW",
        "amount": 5000.00,
        "category": "CLIENT_RETAINER",
        "postBalance": 8200.00,
        "timestamp": "2026-11-01T10:00:00Z"
      }
    ]
  }'
```

### 3. Run Underwriting & FlowScore Evaluation
```bash
curl -X POST http://localhost:8100/api/v1/flowscore/underwrite/user_consultant_anita
```

### 4. Fetch Latest Assessment & Explainability
```bash
curl http://localhost:8100/api/v1/flowscore/underwrite/user_consultant_anita/latest
```

### 5. Run Empirical Underwriting Benchmark
```bash
curl -X POST http://localhost:8100/api/v1/flowscore/benchmark \
  -H "Content-Type: application/json" \
  -d '{ "iterations": 50 }'
```

---

## 6. REAL vs SIMULATED Classification

| Component | Status | Implementation Details & Production Differences |
|---|---|---|
| **Quantitative Feature Extraction** | **REAL** | Computes real variance, cadence coefficient, runway buffer days, and momentum from transaction streams. |
| **FlowScore Scoring Kernel** | **REAL** | Standardized 300–850 scoring engine with dynamic point weighting and threshold clamping. |
| **Regulatory Explainability Attribution** | **REAL** | Compiles specific positive and negative contributing factors satisfying CFPB Adverse Action requirements. |
| **Open Banking / Plaid / Aggregator Ingestion** | **SIMULATED** | Transactions ingested via JSON API. Production systems connect to Plaid, MX, or RBI Account Aggregators (Sahamati) via OAuth2. |
| **Loan Servicing & ACH Origination** | **SIMULATED** | Calculates recommended credit line limits; disbursement via FedNow or NACHA ACH originates in upstream payment-service. |
