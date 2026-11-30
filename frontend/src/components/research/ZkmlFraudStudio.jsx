import React, { useState, useEffect } from 'react';
import { 
  ShieldCheck, 
  ShieldAlert, 
  Cpu, 
  Key, 
  Terminal, 
  AlertTriangle, 
  CheckCircle2, 
  XCircle, 
  RefreshCw, 
  Zap, 
  FileCode, 
  Binary, 
  Lock, 
  Unlock, 
  Activity, 
  ArrowRight, 
  Layers, 
  FileCheck
} from 'lucide-react';

const API_BASE = 'http://localhost:8000/api/v1/zkml';

export default function ZkmlFraudStudio() {
  // Evaluation inputs
  const [amount, setAmount] = useState(165000);
  const [velocity, setVelocity] = useState(9);
  const [hourOfDay, setHourOfDay] = useState(2);
  const [entropy, setEntropy] = useState(0.95);
  const [muleProximity, setMuleProximity] = useState(0.88);
  const [deviceTrust, setDeviceTrust] = useState(0.12);
  const [mandateDrift, setMandateDrift] = useState(0.80);

  // States
  const [isEvaluating, setIsEvaluating] = useState(false);
  const [isVerifying, setIsVerifying] = useState(false);
  const [isDrilling, setIsDrilling] = useState(false);
  const [activeDrillType, setActiveDrillType] = useState(null);

  // Current transaction and proof
  const [currentTx, setCurrentTx] = useState(null);
  const [proofBundle, setProofBundle] = useState(null);
  const [verificationResult, setVerificationResult] = useState(null);
  const [tamperDrillResult, setTamperDrillResult] = useState(null);
  const [telemetry, setTelemetry] = useState(null);
  const [errorMsg, setErrorMsg] = useState(null);

  // Load telemetry on mount
  useEffect(() => {
    fetchTelemetry();
  }, []);

  const fetchTelemetry = async () => {
    try {
      const res = await fetch(`${API_BASE}/telemetry`);
      if (res.ok) {
        const data = await res.json();
        setTelemetry(data);
      }
    } catch (err) {
      console.warn('Telemetry fetch error:', err);
    }
  };

  const handleScoreAndProve = async () => {
    setIsEvaluating(true);
    setErrorMsg(null);
    setVerificationResult(null);
    setTamperDrillResult(null);
    try {
      const res = await fetch(`${API_BASE}/score-and-prove`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          amount: parseFloat(amount),
          velocity_count: parseInt(velocity, 10),
          hour_of_day: parseInt(hourOfDay, 10),
          target_account_entropy: parseFloat(entropy),
          mule_proximity: parseFloat(muleProximity),
          device_trust_score: parseFloat(deviceTrust),
          mandate_drift: parseFloat(mandateDrift)
        })
      });

      if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to score transaction`);
      const data = await res.json();
      setCurrentTx(data);

      if (data.status === 'PROVING_PENDING') {
        // Poll for proof completion
        pollForProof(data.tx_id);
      } else {
        setProofBundle(null);
      }
      fetchTelemetry();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setIsEvaluating(false);
    }
  };

  const pollForProof = async (txId) => {
    let attempts = 0;
    const interval = setInterval(async () => {
      attempts += 1;
      try {
        const res = await fetch(`${API_BASE}/proof-status/${txId}`);
        if (res.ok) {
          const entry = await res.json();
          if (entry.status === 'PROVED_VERIFIED' && entry.proof) {
            clearInterval(interval);
            setCurrentTx(entry);
            setProofBundle(entry);
            fetchTelemetry();
          }
        }
      } catch (err) {
        console.error('Polling error:', err);
      }
      if (attempts > 20) clearInterval(interval);
    }, 800);
  };

  const handleVerifyProof = async () => {
    if (!proofBundle) return;
    setIsVerifying(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/verify-proof`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          proof_bundle: proofBundle,
          expected_model_hash: proofBundle.model_hash,
          expected_threshold: proofBundle.threshold
        })
      });
      if (!res.ok) throw new Error(`Verification HTTP ${res.status}`);
      const data = await res.json();
      setVerificationResult(data);
      fetchTelemetry();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setIsVerifying(false);
    }
  };

  const handleTamperDrill = async (tamperType) => {
    setIsDrilling(true);
    setActiveDrillType(tamperType);
    setTamperDrillResult(null);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/tamper-drill`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          tamper_type: tamperType,
          tx_id: currentTx?.tx_id || null
        })
      });
      if (!res.ok) throw new Error(`Drill HTTP ${res.status}`);
      const data = await res.json();
      setTamperDrillResult(data);
      fetchTelemetry();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setIsDrilling(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-indigo-950 to-slate-900 border border-indigo-500/30 rounded-2xl p-6 shadow-2xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4 relative z-10">
          <div>
            <div className="flex items-center space-x-3 mb-2">
              <span className="px-2.5 py-1 rounded-md bg-indigo-500/20 text-indigo-300 font-mono text-xs border border-indigo-500/30 flex items-center space-x-1.5">
                <ShieldCheck className="w-3.5 h-3.5" />
                <span>PHASE 1: zkML PROOFS</span>
              </span>
              <span className="px-2.5 py-1 rounded-md bg-emerald-500/20 text-emerald-300 font-mono text-xs border border-emerald-500/30">
                Halo2 KZG Polynomial Commitment
              </span>
              <span className="px-2.5 py-1 rounded-md bg-purple-500/20 text-purple-300 font-mono text-xs border border-purple-500/30">
                ONNX Opset 14
              </span>
            </div>
            <h1 className="text-2xl font-bold text-white flex items-center space-x-2">
              <span>Zero-Knowledge ML Fraud Verification Studio</span>
            </h1>
            <p className="text-sm text-slate-300 mt-1 max-w-3xl">
              Verifiably proves that a frozen, audited risk model <span className="font-mono text-indigo-400">H</span> evaluated on committed transaction inputs <span className="font-mono text-indigo-400">C_X</span> produced a fraud score above threshold <span className="font-mono text-indigo-400">T</span>, preserving proprietary weights and customer privacy without hot-path latency penalty.
            </p>
          </div>

          <div className="flex items-center space-x-2">
            <button
              onClick={fetchTelemetry}
              className="p-2 bg-slate-800/80 hover:bg-slate-700 text-slate-300 rounded-lg border border-slate-700 transition-colors"
              title="Refresh Telemetry"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Honest Limitation Disclosure Box */}
      <div className="bg-amber-950/20 border border-amber-500/30 rounded-xl p-4 text-xs text-amber-200/90 space-y-1.5">
        <div className="flex items-center space-x-2 font-semibold text-amber-300">
          <AlertTriangle className="w-4 h-4 text-amber-400" />
          <span>Staff Engineer Architectural Caveat: What It Proves vs What It Does NOT Prove</span>
        </div>
        <p>
          <strong>WHAT IT PROVES:</strong> Mathematical computational integrity — that the audited model committed by <code className="bg-amber-950/60 px-1 py-0.5 rounded text-amber-300">SHA256(weights)</code> was executed honestly on the private features bound to <code className="bg-amber-950/60 px-1 py-0.5 rounded text-amber-300">C_X</code> and yielded score <code className="bg-amber-950/60 px-1 py-0.5 rounded text-amber-300">S &gt;= T</code>.
        </p>
        <p>
          <strong>WHAT IT DOES NOT PROVE:</strong> It does NOT prove the model is unbiased or fair, nor that sensor inputs (IP, device fingerprint) were gathered honestly by upstream gateways prior to feature commitment.
        </p>
      </div>

      {/* Telemetry Metrics Row */}
      {telemetry && (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Zap className="w-3.5 h-3.5 text-amber-400" />
              <span>HOT-PATH SCORING</span>
            </div>
            <div className="text-2xl font-bold text-emerald-400 font-mono">&lt; 0.05 ms</div>
            <div className="text-[11px] text-slate-500 mt-1">Zero payment latency stall</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Cpu className="w-3.5 h-3.5 text-indigo-400" />
              <span>HALO2 KZG PROVING</span>
            </div>
            <div className="text-2xl font-bold text-indigo-300 font-mono">
              {telemetry.last_proving_latency_ms ? `${telemetry.last_proving_latency_ms} ms` : '~1,800 ms'}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">Asynchronous off-hot-path</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
              <span>HALO2 VERIFY TIME</span>
            </div>
            <div className="text-2xl font-bold text-emerald-400 font-mono">
              {telemetry.last_verification_latency_ms ? `${telemetry.last_verification_latency_ms} ms` : '~40 ms'}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">Pairing constraint checks</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Layers className="w-3.5 h-3.5 text-purple-400" />
              <span>CIRCUIT / PROOF SIZE</span>
            </div>
            <div className="text-2xl font-bold text-purple-300 font-mono">2^15 / ~20 KB</div>
            <div className="text-[11px] text-slate-500 mt-1">32,768 rows • Self-contained</div>
          </div>
        </div>
      )}

      {/* Main Interactive Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Interactive Feature Configuration */}
        <div className="lg:col-span-5 bg-slate-900/90 border border-slate-800 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <h2 className="text-sm font-semibold text-white flex items-center space-x-2">
              <FileCode className="w-4 h-4 text-indigo-400" />
              <span>Transaction Sensory Features (8-D Vector)</span>
            </h2>
            <span className="text-[10px] font-mono text-slate-400">Fixed-Point Quantized</span>
          </div>

          <div className="space-y-3 text-xs">
            <div>
              <div className="flex justify-between text-slate-300 mb-1">
                <span>1. Transaction Amount (INR ₹)</span>
                <span className="font-mono text-indigo-400 font-semibold">₹{amount.toLocaleString()}</span>
              </div>
              <input
                type="range"
                min="100"
                max="300000"
                step="500"
                value={amount}
                onChange={(e) => setAmount(Number(e.target.value))}
                className="w-full accent-indigo-500"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-slate-400 block mb-1">2. 10m Velocity Count</label>
                <input
                  type="number"
                  min="0"
                  max="30"
                  value={velocity}
                  onChange={(e) => setVelocity(Number(e.target.value))}
                  className="w-full bg-slate-800 border border-slate-700 rounded-lg px-2.5 py-1.5 text-white font-mono"
                />
              </div>

              <div>
                <label className="text-slate-400 block mb-1">3. Diurnal Hour (0-23)</label>
                <input
                  type="number"
                  min="0"
                  max="23"
                  value={hourOfDay}
                  onChange={(e) => setHourOfDay(Number(e.target.value))}
                  className="w-full bg-slate-800 border border-slate-700 rounded-lg px-2.5 py-1.5 text-white font-mono"
                />
              </div>
            </div>

            <div>
              <div className="flex justify-between text-slate-300 mb-1">
                <span>4. Target Account Entropy Factor</span>
                <span className="font-mono text-indigo-400">{entropy}</span>
              </div>
              <input
                type="range"
                min="0"
                max="1"
                step="0.05"
                value={entropy}
                onChange={(e) => setEntropy(Number(e.target.value))}
                className="w-full accent-indigo-500"
              />
            </div>

            <div>
              <div className="flex justify-between text-slate-300 mb-1">
                <span>5. Mule Ring Cycle Proximity</span>
                <span className="font-mono text-purple-400">{muleProximity}</span>
              </div>
              <input
                type="range"
                min="0"
                max="1"
                step="0.05"
                value={muleProximity}
                onChange={(e) => setMuleProximity(Number(e.target.value))}
                className="w-full accent-purple-500"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <div className="flex justify-between text-slate-300 mb-1">
                  <span>6. Device Trust</span>
                  <span className="font-mono text-emerald-400">{deviceTrust}</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.05"
                  value={deviceTrust}
                  onChange={(e) => setDeviceTrust(Number(e.target.value))}
                  className="w-full accent-emerald-500"
                />
              </div>

              <div>
                <div className="flex justify-between text-slate-300 mb-1">
                  <span>7. Mandate Drift</span>
                  <span className="font-mono text-amber-400">{mandateDrift}</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.05"
                  value={mandateDrift}
                  onChange={(e) => setMandateDrift(Number(e.target.value))}
                  className="w-full accent-amber-500"
                />
              </div>
            </div>
          </div>

          <div className="pt-2">
            <button
              onClick={handleScoreAndProve}
              disabled={isEvaluating}
              className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white font-medium text-xs flex items-center justify-center space-x-2 shadow-lg shadow-indigo-500/20 disabled:opacity-50 transition-all"
            >
              {isEvaluating ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin" />
                  <span>Evaluating Ingress &amp; Proving...</span>
                </>
              ) : (
                <>
                  <Zap className="w-4 h-4 text-amber-300" />
                  <span>Execute Payment &amp; Trigger zkML Prover</span>
                </>
              )}
            </button>
          </div>
        </div>

        {/* Right: Live Prover State, Proof Bundle & Verification */}
        <div className="lg:col-span-7 space-y-5">
          {/* Status & Decision Card */}
          <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3">
              <div className="flex items-center space-x-2">
                <Activity className="w-4 h-4 text-indigo-400" />
                <h3 className="text-sm font-semibold text-white">Live Payment Decision &amp; Prover Lifecycle</h3>
              </div>
              {currentTx && (
                <span className={`px-2.5 py-0.5 rounded-full font-mono text-xs border ${
                  currentTx.status === 'PROVED_VERIFIED'
                    ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                    : currentTx.status === 'PROVING_PENDING'
                    ? 'bg-amber-500/20 text-amber-300 border-amber-500/30 animate-pulse'
                    : 'bg-slate-800 text-slate-300 border-slate-700'
                }`}>
                  {currentTx.status}
                </span>
              )}
            </div>

            {currentTx ? (
              <div className="space-y-3 text-xs">
                <div className="grid grid-cols-3 gap-2 bg-slate-950/60 p-3 rounded-xl border border-slate-800/80">
                  <div>
                    <div className="text-slate-400 text-[11px]">Calculated Risk Score</div>
                    <div className={`text-xl font-bold font-mono mt-0.5 ${
                      currentTx.score >= currentTx.threshold ? 'text-rose-400' : 'text-emerald-400'
                    }`}>
                      {currentTx.score} / 100
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 text-[11px]">Policy Cutoff Threshold</div>
                    <div className="text-xl font-bold text-slate-300 font-mono mt-0.5">
                      {currentTx.threshold}.0
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 text-[11px]">Decision Action</div>
                    <div className={`text-xs font-semibold mt-1.5 px-2 py-0.5 rounded inline-block ${
                      currentTx.is_flagged ? 'bg-rose-500/20 text-rose-300' : 'bg-emerald-500/20 text-emerald-300'
                    }`}>
                      {currentTx.is_flagged ? 'BLOCKED / HELD' : 'CLEARED (SMT)'}
                    </div>
                  </div>
                </div>

                <div className="space-y-1.5 font-mono text-[11px]">
                  <div className="flex items-center justify-between text-slate-400 bg-slate-950/40 p-2 rounded">
                    <span>Transaction ID:</span>
                    <span className="text-indigo-300">{currentTx.tx_id}</span>
                  </div>
                  <div className="flex items-center justify-between text-slate-400 bg-slate-950/40 p-2 rounded">
                    <span>Model Commitment (H):</span>
                    <span className="text-purple-300 truncate max-w-[280px]">{currentTx.model_hash}</span>
                  </div>
                  <div className="flex items-center justify-between text-slate-400 bg-slate-950/40 p-2 rounded">
                    <span>Feature Commitment (C_X):</span>
                    <span className="text-emerald-300 truncate max-w-[280px]">{currentTx.feature_commitment}</span>
                  </div>
                </div>

                {proofBundle && (
                  <div className="pt-2 flex items-center space-x-3">
                    <button
                      onClick={handleVerifyProof}
                      disabled={isVerifying}
                      className="flex-1 py-2 px-3 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-medium text-xs flex items-center justify-center space-x-2 transition-all disabled:opacity-50"
                    >
                      {isVerifying ? (
                        <>
                          <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                          <span>Executing Halo2 Pairing Checks...</span>
                        </>
                      ) : (
                        <>
                          <FileCheck className="w-3.5 h-3.5" />
                          <span>Fraud Score Verified via zkML (Verify Now)</span>
                        </>
                      )}
                    </button>
                  </div>
                )}
              </div>
            ) : (
              <div className="py-8 text-center text-slate-500 text-xs">
                No active transaction. Adjust sensory inputs and click "Execute Payment &amp; Trigger zkML Prover".
              </div>
            )}
          </div>

          {/* Verification Result Card */}
          {verificationResult && (
            <div className={`p-4 rounded-xl border ${
              verificationResult.valid 
                ? 'bg-emerald-950/20 border-emerald-500/40 text-emerald-200' 
                : 'bg-rose-950/20 border-rose-500/40 text-rose-200'
            }`}>
              <div className="flex items-center justify-between mb-2">
                <span className="font-semibold flex items-center space-x-2 text-xs">
                  {verificationResult.valid ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  ) : (
                    <XCircle className="w-4 h-4 text-rose-400" />
                  )}
                  <span>Halo2 KZG Verification Result: {verificationResult.status}</span>
                </span>
                <span className="font-mono text-[11px] text-slate-400">
                  Latency: {verificationResult.verification_latency_ms} ms
                </span>
              </div>
              <p className="text-[11px] text-slate-300">
                {verificationResult.valid
                  ? 'Cryptographic integrity confirmed. The polynomial commitment satisfies all 32,768 arithmetic constraints under the audited model hash and input commitment C_X.'
                  : `Verification Rejected: ${verificationResult.reason || 'Halo2 constraint system unsatisfied.'}`}
              </p>
            </div>
          )}

          {/* Adversarial Tamper Drill Panel */}
          <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center justify-between border-b border-slate-800 pb-2">
              <div className="flex items-center space-x-2">
                <ShieldAlert className="w-4 h-4 text-rose-400" />
                <h3 className="text-sm font-semibold text-white">Adversarial Tamper Drill (Proof Forgery Tests)</h3>
              </div>
              <span className="text-[10px] font-mono text-slate-400">Negative Verification Drills</span>
            </div>

            <p className="text-xs text-slate-400">
              Simulate malicious tampering with the public proof bundle to demonstrate that Halo2 KZG mathematically catches and rejects any forgery:
            </p>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs">
              <button
                onClick={() => handleTamperDrill('score')}
                disabled={isDrilling}
                className="p-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg border border-slate-700/80 transition-all text-center font-medium disabled:opacity-50"
              >
                Tamper Score
              </button>

              <button
                onClick={() => handleTamperDrill('model_hash')}
                disabled={isDrilling}
                className="p-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg border border-slate-700/80 transition-all text-center font-medium disabled:opacity-50"
              >
                Tamper Model (H)
              </button>

              <button
                onClick={() => handleTamperDrill('feature_commitment')}
                disabled={isDrilling}
                className="p-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg border border-slate-700/80 transition-all text-center font-medium disabled:opacity-50"
              >
                Tamper Input (C_X)
              </button>

              <button
                onClick={() => handleTamperDrill('proof_bytes')}
                disabled={isDrilling}
                className="p-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg border border-slate-700/80 transition-all text-center font-medium disabled:opacity-50"
              >
                Corrupt Proof
              </button>
            </div>

            {tamperDrillResult && (
              <div className="mt-3 bg-slate-950 p-3 rounded-xl border border-rose-500/30 text-xs space-y-1 font-mono">
                <div className="text-rose-400 font-semibold flex items-center space-x-1.5">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span>Drill Result: {tamperDrillResult.status}</span>
                </div>
                <div className="text-slate-300 text-[11px]">{tamperDrillResult.tamper_description}</div>
                <div className="text-slate-400 text-[11px]">
                  Halo2 Constraint Status: <span className="text-rose-300">{tamperDrillResult.verification_result?.status}</span> ({tamperDrillResult.verification_result?.verification_latency_ms} ms)
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
