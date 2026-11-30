# PayPulse Frontier Lab - Stage 6: Post-Quantum Crypto Agility

## 1. Overview & Threat Model
Quantum computing introduces existential threats to modern financial telecommunication infrastructure (SWIFT, FedNow, SEPA, ACH):
- **Shor's Algorithm**: Efficiently solves prime factorization and discrete logarithms in polynomial time, rendering RSA, ECDSA, and standard Ed25519 vulnerable to signature forgery and key recovery once cryptanalytically relevant quantum computers (CRQC) emerge.
- **Harvest Now, Decrypt Later (HNDL)**: Adversaries can intercept and archive encrypted or signed interbank payment mandates today, aiming to forge retroactive settlement proofs in the future.
- **Wire Inflation & Fragmentation**: Abruptly replacing classical algorithms with post-quantum standards breaks existing payment formats (such as ISO 20022 XML fields or HSM buffer sizes) due to extreme key and signature size expansion:
  - **Ed25519**: 32-byte Public Key, 64-byte Signature (96 bytes wire overhead).
  - **NIST FIPS 204 ML-DSA-65 (Dilithium3)**: 1,952-byte Public Key, 3,293-byte Signature (5,245 bytes wire overhead — **~54.6x inflation**).

**Stage 6** introduces **Post-Quantum Crypto Agility** into PayPulse, combining NIST FIPS 204 lattice cryptography with classical digital signatures into an atomic composite structure, governed by corridor-level anti-downgrade migration policies.

---

## 2. Core Architecture & Components

### 1. Hybrid Composite Signatures
To ensure security against both unknown quantum algorithms and unproven lattice mathematics, PayPulse implements **dual-signature composite verification**:
$$\text{Valid}(\text{Payload}) \iff \text{Verify}_{\text{Ed25519}}(K_{\text{classic}}, \text{Payload}, \sigma_{\text{classic}}) \land \text{Verify}_{\text{ML-DSA-65}}(K_{\text{pqc}}, \text{Payload}, \sigma_{\text{pqc}})$$
If either signature is corrupted, forged, or missing, the payment authorization is rejected.

### 2. Corridor Migration Policy Engine
Each financial rail / corridor (e.g., `FEDNOW_US`, `SEPA_INSTANT`, `LEGACY_ACH`) defines an enforced security tier:
- `CLASSIC_ED25519`: Legacy baseline.
- `HYBRID_COMPOSITE`: Both classical and post-quantum required.
- `POST_QUANTUM_STRICT`: Pure lattice-based ML-DSA-65.
Corridors with `allowDowngrade = false` mathematically intercept and block downgrade attacks from malicious intermediaries attempting to strip the PQC component.

### 3. Wire Overhead Telemetry & Analysis
| Metric | Classical (Ed25519) | Post-Quantum (ML-DSA-65) | Hybrid Composite |
|---|---|---|---|
| **Public Key Size** | 32 bytes | 1,952 bytes | 1,984 bytes |
| **Signature Size** | 64 bytes | 3,293 bytes | 3,357 bytes |
| **Total Wire Footprint** | 96 bytes | 5,245 bytes | 5,341 bytes |
| **Footprint Inflation** | $1.0\times$ (Baseline) | $54.6\times$ | $55.6\times$ |

---

## 3. API Endpoints (Port 8099)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/pqc/participants/register` | Provisions composite keypairs for a bank or participant |
| `GET` | `/api/v1/pqc/participants/{id}/keys` | Exports participant public keys and algorithm specifications |
| `POST` | `/api/v1/pqc/sign` | Authorizes and signs a payment payload under the configured suite |
| `POST` | `/api/v1/pqc/verify` | Evaluates dual signatures with anti-downgrade checking |
| `GET` | `/api/v1/pqc/authorizations/{ref}` | Retrieves signed authorization and cryptographic metadata |
| `POST` | `/api/v1/pqc/policies/corridor` | Configures corridor migration policy |
| `GET` | `/api/v1/pqc/policies` | Lists active corridor policies |
| `GET` | `/api/v1/pqc/telemetry/bandwidth` | Comparative bandwidth inflation statistics |
| `POST` | `/api/v1/pqc/benchmark` | Runs empirical latency benchmarks across all suites |

---

## 4. Quickstart & Verification (cURL Examples)

### 1. Register a Hybrid Participant
```bash
curl -X POST http://localhost:8099/api/v1/pqc/participants/register \
  -H "Content-Type: application/json" \
  -d '{
    "participantId": "bank_wells_fargo",
    "participantName": "Wells Fargo Wholesale Payments",
    "suite": "HYBRID_COMPOSITE"
  }'
```

### 2. Sign a Payment on FedNow
```bash
curl -X POST http://localhost:8099/api/v1/pqc/sign \
  -H "Content-Type: application/json" \
  -d '{
    "corridor": "FEDNOW_US",
    "senderId": "bank_jpm_ny",
    "receiverId": "bank_bofa_nc",
    "amount": 75000.00,
    "currency": "USD",
    "paymentReference": "PMT-PQ-LIVE-001"
  }'
```

### 3. Verify Composite Signature
```bash
curl -X POST http://localhost:8099/api/v1/pqc/verify \
  -H "Content-Type: application/json" \
  -d '{
    "paymentReference": "PMT-PQ-LIVE-001",
    "corridor": "FEDNOW_US",
    "senderId": "bank_jpm_ny",
    "receiverId": "bank_bofa_nc",
    "amount": 75000.00,
    "currency": "USD",
    "messageSuite": "HYBRID_COMPOSITE",
    "classicSignatureHex": "<CLASSIC_HEX>",
    "pqcSignatureHex": "<PQC_HEX>"
  }'
```

### 4. Fetch Wire Telemetry
```bash
curl http://localhost:8099/api/v1/pqc/telemetry/bandwidth
```

### 5. Run Empirical Latency Benchmark
```bash
curl -X POST http://localhost:8099/api/v1/pqc/benchmark \
  -H "Content-Type: application/json" \
  -d '{ "iterations": 50 }'
```

---

## 5. REAL vs SIMULATED Classification

| Component | Status | Implementation Details & Production Differences |
|---|---|---|
| **NIST FIPS 204 ML-DSA-65 Engine** | **REAL** | Native BouncyCastle `DilithiumKeyPairGenerator` and `DilithiumSigner` generating genuine 1,952B public keys and ~3,293B lattice signatures. |
| **Ed25519 Engine** | **REAL** | RFC 8032 digital signatures generating 32B keys and 64B signatures. |
| **Hybrid Verification & Downgrade Prevention** | **REAL** | Composite evaluation requiring both algorithms to pass and enforcing corridor policies. |
| **Hardware Security Module (HSM) Storage** | **SIMULATED** | Private keys stored encrypted in database. Production requires PKCS#11 / AWS CloudHSM with post-quantum firmware support. |
| **ISO 20022 XML Wrapping** | **SIMULATED** | Signature payloads stored in structured JSON/hex columns rather than embedded within ISO 20022 `pacs.008.001.10` `AppHdr/Sgntr` envelopes. |
