# Phase 5: Proof-of-Latency Integrity (PoLI) & Dynamic Rail Routing

## 1. Architectural Definition & Standard Disclosures

> [!IMPORTANT]
> **Project-Defined Standard Disclosure**:
> **Proof-of-Latency Integrity (PoLI)** is a *project-defined* cryptographic telemetry protocol designed specifically for PayPulse. It is **NOT** an established ISO, IETF, or W3C RFC standard.

### Simulated Banking Rails Notice:
All 5 clearing corridors in this implementation (`RAIL_UPI_NPCI`, `RAIL_IMPS`, `RAIL_BBPS_COU`, `RAIL_CARD_RAZORPAY`, `RAIL_NEFT`) are software simulations designed to model realistic production network latencies, jitter distributions, tail spikes, and error rates.

---

## 2. What PoLI Proves vs. What It Does NOT Prove

| What PoLI Proves | What PoLI Does NOT Prove |
| :--- | :--- |
| **Transit Authenticity**: Proves telemetry observations were signed by the authorized Rail Health Authority via **Ed25519 (RFC 8032)** and were not modified by malicious proxies or intermediate aggregators. | **Physical Transit Speed**: Does **NOT** prove hardware-level atomic packet transit time (e.g. GPS/PTP atomic clock hardware timestamps) at the physical fiber optic layer. |
| **Mathematical Conformance**: Proves the claimed Latency Stability Score ($\text{LSS}$) is mathematically derived from the exact raw sample sequence with zero score inflation. | **Authority Omniscience**: Does **NOT** prevent an Authority from fabricating synthetic raw samples at generation time if the Authority private key is compromised. |
| **Tamper Rejection**: The verifier instantly rejects sample modification, metric tampering, signature corruption, and expired replay attacks in $<250\mu\text{s}$. | **Off-Chain Bank Settlement**: Does not prove off-chain core banking mainframe finality beyond the software switch boundary. |
| **Deterministic Failover**: Proves that routing decisions automatically cascade to healthy alternative rails when primary corridors degrade below the LSS threshold. | **Zero-Network Partition**: Does not prevent total network severance; in total blackouts, it falls back to deferred batch settlement (`RAIL_NEFT`). |

---

## 3. Mathematical Formulation: Latency Stability Score (LSS)

The Latency Stability Score ($\text{LSS}$) normalizes the operational health, reliability, and routing suitability of a payment rail onto a bounded scale $[0.0, 100.0]$:

$$\text{LSS} = \max\left(0, \min\left(100, 100 - \left( \frac{\text{p99}}{\text{SLO}} \times 40 + \frac{\text{Jitter}}{\text{p50}} \times 30 + \text{ErrorRate} \times 30 \right)\right)\right)$$

### Parameter Specifications:
- **$\text{SLO}$ (Service Level Objective)**: Target round-trip clearing time in milliseconds (UPI: 250ms, IMPS: 500ms, BBPS: 800ms, Cards: 3000ms, NEFT: 4000ms).
- **$\text{p99}$**: 99th percentile round-trip latency across the observation window $W$.
- **$\text{p50}$**: 50th percentile (median) round-trip latency across the observation window $W$.
- **$\text{Jitter}$**: RFC 3393 / RFC 3550 Inter-Packet Delay Variation (IPDV), calculated as the mean absolute difference between consecutive latency measurements:
  $$\text{Jitter} = \frac{1}{M-1} \sum_{i=1}^{M-1} |s_{i+1} - s_i|$$
  If $\text{p50} \le 0$, the jitter penalty ratio defaults to $0.0$.
- **$\text{ErrorRate}$**: Proportion of timed-out or declined transactions:
  $$\text{ErrorRate} = \frac{N_{\text{failed}}}{N_{\text{total}}} \in [0.0, 1.0]$$
- **Weight Allocation**: $40\% + 30\% + 30\% = 100\%$ total deduction weight.

### Routing Eligibility Thresholds:
- **$\text{LSS} \ge 80.0$ (`OPTIMAL`)**: High-priority routing; primary corridor for retail clearing.
- **$60.0 \le \text{LSS} < 80.0$ (`DEGRADED`)**: Acceptable for secondary fallback routing; flagged for traffic rebalancing.
- **$\text{LSS} < 60.0$ (`QUARANTINED`)**: Excluded from active payment dispatch; triggers immediate automated failover.

---

## 4. Cryptographic Envelope & Verifier Specifications

### Wire Schema (`PoliAttestationPacket`):
```json
{
  "attestation": {
    "attestation_id": "attest_4a91c2b87f10",
    "rail_id": "RAIL_UPI_NPCI",
    "rail_name": "Unified Payments Interface (NPCI Core STIP)",
    "slo_ms": 250.0,
    "sample_count": 50,
    "samples_hash": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    "metrics": {
      "p50_ms": 42.42,
      "p95_ms": 75.32,
      "p99_ms": 111.60,
      "jitter_ms": 4.09,
      "error_rate": 0.0000
    },
    "lss_score": 79.25,
    "breakdown": {
      "penalty_p99": 17.86,
      "penalty_jitter": 2.89,
      "penalty_error": 0.00,
      "total_penalty": 20.75,
      "raw_score": 79.25
    },
    "status": "DEGRADED",
    "is_primary": true,
    "fallback_rail_id": "RAIL_IMPS",
    "timestamp": "2026-11-27T12:00:00.000Z",
    "valid_until": "2026-11-27T12:01:00.000Z",
    "nonce": "7d91e6b812344ef59871029384756102",
    "hash_chain_anchor": "0xed8bd173d22e165e082e20914b51563eb66454b61c85cbd0bea550e5615493d7",
    "authority_id": "aut_rha_4decc535"
  },
  "raw_samples": [42.1, 41.8, 43.5, "..."],
  "authority_pubkey": "4decc535...",
  "signature": "a1b2c3d4..."
}
```

### Verifier Checklist (`verify_poli_attestation`):
1. **TTL Check**: Rejects with `EXPIRED_ATTESTATION` if `now > valid_until`.
2. **Samples Fingerprint**: Re-computes $\text{SHA-256}(\text{raw\_samples})$ and rejects with `SAMPLES_HASH_MISMATCH` if altered.
3. **Mathematical Recalculation**: Sorts samples, recomputes percentiles, IPDV jitter, error rate, and LSS. Rejects with `METRIC_TAMPERING_DETECTED` if claimed values diverge by $>0.05$.
4. **Digital Signature**: Cryptographically validates Ed25519 signature against `authority_pubkey`. Rejects with `SIGNATURE_VERIFICATION_FAILED` if signature is corrupt or forged.

---

## 5. Automated 5-Scenario Tampering Drill

PayPulse includes an automated adversarial test drill verifying the engine under attack:

```
[PASS] SCENARIO 1: Authentic Baseline (UPI Rail) -> Valid: True, Latency: 131.5µs
[PASS] SCENARIO 2: Raw Sample Tampering (Concealing latency spike) -> Rejection: SAMPLES_HASH_MISMATCH
[PASS] SCENARIO 3: Score Inflation Forgery (Claiming LSS=99.9) -> Rejection: METRIC_TAMPERING_DETECTED
[PASS] SCENARIO 4: Signature Mutilation (Corrupted signature bytes) -> Rejection: SIGNATURE_VERIFICATION_FAILED
[PASS] SCENARIO 5: Stale Replay Attack (Expired 60s validity TTL) -> Rejection: EXPIRED_ATTESTATION
```

---

## 6. 30-Second Staff Engineer Demo Script

1. **Open PoLI Studio**:
   - In Header, click **PoLI: Latency** pill.
   - Inspect the 5 live rail gauges: UPI (Optimal, ~80 LSS), IMPS (~66 LSS), Card Acquiring (Quarantined, ~30 LSS due to 45% error rate).
2. **Run Tampering Drill**:
   - Navigate to the **Tampering Drill Suite** tab.
   - Click **Execute 5-Attack Drill**.
   - Show how Scenarios 2–5 are rejected in $<150\mu\text{s}$ with explicit cryptographic error violations.
3. **Simulate Dynamic Failover**:
   - Navigate to the **Smart Route Selector & Failover** tab.
   - Select `RAIL_CARD_RAZORPAY` as the preferred rail with Minimum LSS $= 60.0$.
   - Click **Evaluate Route Selection**.
   - Point to the **Failover Cascade**: Card Gateway ($\text{LSS}=30.5 < 60$) is rejected; traffic dynamically routes to `RAIL_UPI_NPCI` ($\text{LSS}=79.2 \ge 60$) with zero service interruption.
