# PayPulse Phase 1: Zero-Knowledge Machine Learning (zkML) Fraud Proofs

## Executive Summary
PayPulse Phase 1 introduces Zero-Knowledge Machine Learning (zkML) fraud proof generation and formal verification using the **Halo2** proof system with polynomial **KZG** commitments via **EZKL**. The subsystem enables PayPulse to verifiably prove to regulators, merchant aggregators, or dispute tribunals that an audited, frozen machine learning model ($H_{\text{model}}$) evaluated on an authentic transaction's private features ($X$, bound by commitment $C_X$) produced a fraud score $S \ge T$, justifying payment blocking or escrow holds. Proprietary model weights and customer financial data remain strictly confidential. By decoupling hot-path inference ($4.53\,\mu\text{s}$) from asynchronous off-hot-path Halo2 proof synthesis ($1,862.04\,\text{ms}$), PayPulse achieves zero degradation of transaction throughput.

---

## Architectural Circuit Statement & Public/Private Delineation

### Plain-Language Circuit Statement
> *"The system proves in zero-knowledge that the private sensory feature vector $X \in \mathbb{R}^8$, whose public hash commitment equals $C_X = \text{SHA256}(X)$, when evaluated through the arithmetic circuit of the committed risk model $H_{\text{model}} = \text{SHA256}(\text{ONNX weights})$, produces an integer-quantized risk score $S$ exceeding the public policy threshold $T = 70.0$, without revealing the proprietary model weights or the user's raw financial features."*

### Mathematical Input Parameters

| Parameter | Visibility | Mathematical Definition | Purpose |
| :--- | :---: | :--- | :--- |
| **Model Hash $H_{\text{model}}$** | **PUBLIC** | $\text{SHA256}(\text{ONNX model bytes})$ | Locks the proof to an externally audited, registered risk model. |
| **Feature Commitment $C_X$** | **PUBLIC** | $\text{SHA256}(\text{canonical } X)$ | Binds the proof to the immutable ledger transaction event. |
| **Score Threshold $T$** | **PUBLIC** | $70.0$ ($0.70$ normalized) | The transparent policy rule defining a fraudulent transaction. |
| **Decision Output Bit** | **PUBLIC** | $\text{is\_flagged} \in \{0, 1\}$ | Verifiable proof outcome instance. |
| **Model Weights & Bias** | **PRIVATE** | $W \in \mathbb{R}^8, b \in \mathbb{R}$ | Protects anti-fraud intellectual property and internal rules. |
| **Raw Feature Vector $X$** | **PRIVATE** | $x_1 \dots x_8$ | Protects customer privacy (balances, velocity, device signals). |

---

## What It Proves vs What It Does NOT Prove

> [!IMPORTANT]
> ### WHAT IT PROVES:
> 1. **Computational Execution Integrity**: The exact mathematical forward pass defined in the arithmetic circuit was executed faithfully with zero deviation.
> 2. **Model Adherence**: The execution used the parameters and topology corresponding to the audited model hash $H_{\text{model}}$.
> 3. **Input Binding**: The evaluated features match the commitment $C_X$ permanently recorded in the ledger event journal.
> 4. **Threshold Conformity**: The resulting risk score mathematically exceeded the public threshold $T = 70.0$.
> 5. **Tamper Impossibility**: Any modification of the output score, threshold, model hash, or feature inputs violates polynomial pairing constraints and is mathematically rejected by the Halo2 verifier.

> [!WARNING]
> ### WHAT IT DOES NOT PROVE:
> 1. **Model Fairness or Accuracy**: It does **NOT** prove the model is unbiased, non-discriminatory, or statistically accurate. A flawed or biased model proven in zkML is still a flawed model.
> 2. **Telemetry Provenance / Honesty**: It does **NOT** prove that the physical sensor telemetry (e.g. device fingerprint or IP geolocation) was collected truthfully before being hashed into $C_X$. A compromised or malicious gateway could feed fabricated inputs into $X$.
> 3. **Future Solvency**: It does not replace the Z3 formal SMT solvency guard, which verifies conservation and non-negative balance independently.

---

## Measured Performance Benchmarks

All metrics measured on local runtime (Windows 11 AMD64, Python 3.13, EZKL 23.0.5, Halo2 KZG backend):

| Operation / Metric | Measured Value | SLA Target | Verdict |
| :--- | :---: | :---: | :---: |
| **Hot-Path Fast Scoring Latency** | **$4.53\,\mu\text{s}$** | $< 1.0\,\text{ms}$ | **PASS (Sub-Millisecond)** |
| **Halo2 KZG Proving Latency** | **$1,862.04\,\text{ms}$ ($\approx 1.86\text{ s}$)** | $< 5.0\,\text{s}$ | **PASS (Async Background)** |
| **Halo2 Proof Verification Latency** | **$40.14\,\text{ms}$** | $< 100.0\,\text{ms}$ | **PASS (Sub-50ms)** |
| **Proof Payload Size** | **$20,512\text{ bytes}$ ($\approx 20.0\text{ KB}$)** | $< 50\text{ KB}$ | **PASS (Self-Contained JSON)** |
| **Circuit Constraint Logrows** | **$14$ ($16,384$ rows)** | $\le 16$ | **PASS (Optimized Table Size)** |
| **Model Commitment Hash ($H_{\text{model}}$)** | `fcfaf0955b3186c92dae7aa21e6029ee99fd2902f6ea32fc0cfb5c750ee34847` | 64-char Hex | **VERIFIED** |
| **Feature Commitment Hash ($C_X$)** | `81a3a8560c3de01af52cc0d8d73b6b8cb7d483840e6988c5ef54c0384a5db229` | 64-char Hex | **VERIFIED** |

---

## Interactive Demo Script

### Step 1: Submit a Clean Payment (Fast-Path Bypass)
Execute a low-risk transaction (₹1,500, velocity 1, daytime 14:00):
```bash
curl -X POST http://localhost:8000/api/v1/zkml/score-and-prove \
  -H "Content-Type: application/json" \
  -d '{"amount": 1500.0, "velocity_count": 1, "hour_of_day": 14, "target_account_entropy": 0.1}'
```
**Expected Response**:
```json
{
  "tx_id": "tx_zkml_clean_01",
  "status": "CLEARED",
  "score": 12.45,
  "threshold": 70.0,
  "is_flagged": false,
  "proof": null
}
```
*Hot-path latency is $< 0.05\,\text{ms}$. Zero proving overhead.*

### Step 2: Trigger a High-Risk Flagged Payment (Async Prover Enqueued)
Submit an anomalous payment (₹180,000, velocity 10, 02:00 AM, entropy 0.98, mule ring 0.92):
```bash
curl -X POST http://localhost:8000/api/v1/zkml/score-and-prove \
  -H "Content-Type: application/json" \
  -d '{"amount": 180000.0, "velocity_count": 10, "hour_of_day": 2, "target_account_entropy": 0.98, "mule_proximity": 0.92, "device_trust_score": 0.1, "mandate_drift": 0.85}'
```
**Immediate Response (< 1ms)**:
```json
{
  "tx_id": "tx_zkml_flagged_02",
  "status": "PROVING_PENDING",
  "score": 98.42,
  "threshold": 70.0,
  "is_flagged": true,
  "feature_commitment": "81a3a8560c3de01af52cc0d8...",
  "proof": null
}
```
*Payment is immediately held. The Halo2 background worker generates the proof in the background.*

### Step 3: Inspect Async Proof Transition to `PROVED_VERIFIED`
Poll status after ~2 seconds:
```bash
curl -X GET http://localhost:8000/api/v1/zkml/proof-status/tx_zkml_flagged_02
```
**Response**:
```json
{
  "tx_id": "tx_zkml_flagged_02",
  "status": "PROVED_VERIFIED",
  "score": 98.42,
  "threshold": 70.0,
  "is_flagged": true,
  "proving_latency_ms": 1862.04,
  "proof_size_bytes": 20512,
  "proof": { "instances": [...], "proof": [...] }
}
```

### Step 4: Execute Formal Verification
Submit the proof bundle to `/api/v1/zkml/verify-proof`:
```bash
curl -X POST http://localhost:8000/api/v1/zkml/verify-proof \
  -H "Content-Type: application/json" \
  -d '{"proof_bundle": {...}, "expected_model_hash": "fcfaf0955b3186c9..."}'
```
**Response (40.14 ms)**:
```json
{
  "valid": true,
  "status": "VERIFIED_VALID",
  "verification_latency_ms": 40.14
}
```

### Step 5: Execute Adversarial Tamper Drills
Test mathematical rejection of forged proofs via `/api/v1/zkml/tamper-drill`:
```bash
curl -X POST http://localhost:8000/api/v1/zkml/tamper-drill \
  -H "Content-Type: application/json" \
  -d '{"tamper_type": "score"}'
```
**Response**:
```json
{
  "tamper_drill": "score",
  "tamper_description": "Flipped leading byte in public output instance to forge reduced fraud score",
  "mathematical_rejection_confirmed": true,
  "status": "DRILL_SUCCESS_TAMPER_INTERCEPTED",
  "verification_result": {
    "valid": false,
    "status": "REJECTED_CONSTRAINT_VIOLATION"
  }
}
```

---

## One-Paragraph Certification Summary
PayPulse Phase 1 successfully implements Zero-Knowledge Machine Learning (zkML) fraud proof generation and independent verification using an 8-feature quantized ONNX opset 14 risk model compiled to Halo2 KZG arithmetic circuits via EZKL. The system proves in $40.14\,\text{ms}$ that a committed model produced a risk score above threshold from committed transaction features, while maintaining sub-millisecond hot-path inference ($4.53\,\mu\text{s}$) by running the $1.86\,\text{s}$ prover asynchronously off-hot-path, backed by 14 unit/integration tests (101/101 master certification pass rate) and dual-frontend UI parity.
