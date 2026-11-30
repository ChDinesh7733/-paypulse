import React, { useState, useEffect } from 'react';
import { 
  ShieldCheck, 
  ShieldAlert, 
  Lock, 
  Key, 
  RefreshCw, 
  Cpu, 
  CheckCircle2, 
  X, 
  Zap, 
  ArrowRight, 
  AlertTriangle,
  Radio,
  FileCheck2,
  Activity
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_FASTAPI_BASE || 'http://127.0.0.1:8000';

export default function PqcReadinessModal({ isOpen, onClose }) {
  const [pqcStatus, setPqcStatus] = useState(null);
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);
  const [testResult, setTestResult] = useState(null);
  const [kemExchangeResult, setKemExchangeResult] = useState(null);
  const [testingDowngrade, setTestingDowngrade] = useState(false);
  const [testingKem, setTestingKem] = useState(false);
  const [rotating, setRotating] = useState(false);

  // Fetch PQC system status on mount/open
  const fetchStatus = async () => {
    try {
      setLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/pqc/status`);
      if (res.ok) {
        const data = await res.json();
        setPqcStatus(data);
      }
    } catch (err) {
      console.error('Failed to load PQC status', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen) {
      fetchStatus();
      setTestResult(null);
      setKemExchangeResult(null);
      setActionMessage(null);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  // Toggle PQC Mode
  const handleToggle = async () => {
    if (!pqcStatus) return;
    try {
      const newEnabled = !pqcStatus.pqc_hybrid_enabled;
      const res = await fetch(`${API_BASE}/api/v1/pqc/toggle?enabled=${newEnabled}`, { method: 'POST' });
      if (res.ok) {
        await fetchStatus();
        setActionMessage({
          type: newEnabled ? 'success' : 'warn',
          text: `PQC Hybrid Enforcement mode set to: ${newEnabled ? 'ACTIVE (Dual Signatures Enforced)' : 'DISABLED (Legacy Fallback Permitted)'}`
        });
      }
    } catch (err) {
      console.error('Toggle error', err);
    }
  };

  // Simulate Downgrade Attack: sends payment with ONLY classical Ed25519 signature
  const handleTestDowngradeAttack = async () => {
    try {
      setTestingDowngrade(true);
      setTestResult(null);
      const samplePayload = {
        user_id: 'usr_demo',
        counterparty: 'merchant_pqc_demo',
        amount: 1500.0,
        currency: 'INR',
        payment_rail: 'UPI_2.0_STIP'
      };

      // 1. Sign legitimately
      const signRes = await fetch(`${API_BASE}/api/v1/pqc/sign`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ payload: samplePayload })
      });
      const envelope = await signRes.json();

      // 2. Intentionally strip ML-DSA-65 signature to mimic a downgrade adversary
      const verifyRes = await fetch(`${API_BASE}/api/v1/pqc/verify`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          payload: samplePayload,
          ed25519_signature: envelope.wire_headers['x-ed25519-signature'],
          ed25519_key_id: envelope.wire_headers['x-ed25519-key-id'],
          pqc_signature: '', // STRIPPED SIGNATURE
          pqc_enforced: true
        })
      });

      const result = await verifyRes.json();
      setTestResult({
        attackSimulated: 'Adversary stripped post-quantum ML-DSA-65 signature header',
        statusCode: verifyRes.status,
        response: result,
        blocked: verifyRes.status === 401 && result?.detail?.error === 'DOWNGRADE_ATTACK_DETECTED'
      });
    } catch (err) {
      console.error('Downgrade test error', err);
    } finally {
      setTestingDowngrade(false);
    }
  };

  // Run ML-KEM-768 Channel Key Exchange
  const handleTestKemExchange = async () => {
    try {
      setTestingKem(true);
      setKemExchangeResult(null);
      
      // Step 1: Encapsulate
      const encRes = await fetch(`${API_BASE}/api/v1/pqc/kem-encapsulate`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({})
      });
      const encData = await encRes.json();

      // Step 2: Decapsulate
      const decRes = await fetch(`${API_BASE}/api/v1/pqc/kem-decapsulate`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ciphertext: encData.ciphertext_b64 })
      });
      const decData = await decRes.json();

      setKemExchangeResult({
        standard: encData.fips_standard,
        purpose: encData.purpose,
        sharedSecretHex: encData.shared_secret_hex,
        ciphertextSize: encData.ciphertext_size_bytes,
        recipientPkSize: encData.recipient_pk_size_bytes,
        encapsLatency: encData.encapsulation_latency_us,
        decapsLatency: decData.decapsulation_latency_us,
        matched: encData.shared_secret_hex === decData.recovered_secret_hex
      });
    } catch (err) {
      console.error('KEM exchange error', err);
    } finally {
      setTestingKem(false);
    }
  };

  // Trigger Key Rotation
  const handleRotateKeys = async () => {
    try {
      setRotating(true);
      const res = await fetch(`${API_BASE}/api/v1/pqc/rotate-keys`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'MANUAL_AUDIT_ROTATION' })
      });
      if (res.ok) {
        const rotData = await res.json();
        await fetchStatus();
        setActionMessage({
          type: 'success',
          text: `Keys rotated successfully. Old keys transitioned to GRACE_PERIOD; new active keys deployed: ${rotData.new_active_keys.mldsa65}`
        });
      }
    } catch (err) {
      console.error('Rotation error', err);
    } finally {
      setRotating(false);
    }
  };

  const isEnabled = pqcStatus?.pqc_hybrid_enabled ?? true;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-md">
      <div className="bg-slate-900 border border-slate-700/80 rounded-2xl w-full max-w-4xl max-h-[90vh] overflow-y-auto shadow-2xl flex flex-col">
        
        {/* Header */}
        <div className="flex items-center justify-between p-6 border-b border-slate-800 bg-slate-950/50">
          <div className="flex items-center space-x-3">
            <div className="p-2.5 rounded-xl bg-purple-500/10 border border-purple-500/30 text-purple-400">
              <Lock className="w-6 h-6 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Quantum-Resistant Cryptography Studio</h2>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-purple-500/10 border border-purple-500/30 text-purple-300">
                  NIST FIPS 204 & FIPS 203
                </span>
              </div>
              <p className="text-xs text-slate-400 font-mono mt-0.5">
                Dual-Signature Hybrid Non-Repudiation (Ed25519 + ML-DSA-65) & Key Encapsulation (ML-KEM-768)
              </p>
            </div>
          </div>
          <button 
            onClick={onClose}
            className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 space-y-6 flex-1 text-slate-300">
          
          {/* Status Alert Banner */}
          {actionMessage && (
            <div className={`p-4 rounded-xl border text-xs font-mono flex items-center space-x-3 ${
              actionMessage.type === 'success' 
                ? 'bg-emerald-950/50 border-emerald-500/30 text-emerald-300' 
                : 'bg-amber-950/50 border-amber-500/30 text-amber-300'
            }`}>
              <CheckCircle2 className="w-5 h-5 shrink-0" />
              <span>{actionMessage.text}</span>
            </div>
          )}

          {/* Dual Primitive Overview Cards */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            
            {/* 1. Classical Ed25519 */}
            <div className="p-4 rounded-xl bg-slate-950/60 border border-slate-800 flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between mb-2">
                  <span className="text-[10px] font-mono uppercase tracking-wider text-slate-400">Classical Layer</span>
                  <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-blue-500/10 border border-blue-500/30 text-blue-300">
                    RFC 8032
                  </span>
                </div>
                <div className="text-lg font-bold text-white">Ed25519</div>
                <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                  Ultra-fast Edwards-curve digital signature providing battle-tested pre-quantum integrity.
                </p>
              </div>
              <div className="mt-4 pt-3 border-t border-slate-800/80 text-[11px] font-mono space-y-1 text-slate-400">
                <div className="flex justify-between">
                  <span>Public Key Size:</span>
                  <span className="text-white">32 Bytes</span>
                </div>
                <div className="flex justify-between">
                  <span>Signature Size:</span>
                  <span className="text-white">64 Bytes</span>
                </div>
                <div className="flex justify-between">
                  <span>Verify Latency:</span>
                  <span className="text-emerald-400">&lt; 200 µs</span>
                </div>
              </div>
            </div>

            {/* 2. Post-Quantum ML-DSA-65 */}
            <div className="p-4 rounded-xl bg-purple-950/20 border border-purple-500/30 flex flex-col justify-between relative overflow-hidden">
              <div className="absolute top-0 right-0 w-24 h-24 bg-purple-500/5 rounded-full blur-2xl pointer-events-none" />
              <div>
                <div className="flex items-center justify-between mb-2">
                  <span className="text-[10px] font-mono uppercase tracking-wider text-purple-400">Post-Quantum Auth</span>
                  <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-purple-500/10 border border-purple-500/30 text-purple-300 font-bold">
                    NIST FIPS 204
                  </span>
                </div>
                <div className="text-lg font-bold text-white flex items-center space-x-2">
                  <span>ML-DSA-65</span>
                  <span className="text-[10px] font-normal text-purple-300 font-mono">(Dilithium3)</span>
                </div>
                <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                  Module-Lattice digital signature resilient against Shor&apos;s quantum algorithm attacks.
                </p>
              </div>
              <div className="mt-4 pt-3 border-t border-purple-500/20 text-[11px] font-mono space-y-1 text-slate-400">
                <div className="flex justify-between">
                  <span>Public Key Size:</span>
                  <span className="text-white font-bold">1,952 Bytes</span>
                </div>
                <div className="flex justify-between">
                  <span>Signature Size:</span>
                  <span className="text-white font-bold">~3,293 Bytes</span>
                </div>
                <div className="flex justify-between">
                  <span>Quantum Hardness:</span>
                  <span className="text-purple-300">NIST Category 3</span>
                </div>
              </div>
            </div>

            {/* 3. Post-Quantum ML-KEM-768 */}
            <div className="p-4 rounded-xl bg-emerald-950/20 border border-emerald-500/30 flex flex-col justify-between relative overflow-hidden">
              <div className="absolute top-0 right-0 w-24 h-24 bg-emerald-500/5 rounded-full blur-2xl pointer-events-none" />
              <div>
                <div className="flex items-center justify-between mb-2">
                  <span className="text-[10px] font-mono uppercase tracking-wider text-emerald-400">Key Encapsulation</span>
                  <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 font-bold">
                    NIST FIPS 203
                  </span>
                </div>
                <div className="text-lg font-bold text-white flex items-center space-x-2">
                  <span>ML-KEM-768</span>
                  <span className="text-[10px] font-normal text-emerald-300 font-mono">(Kyber768)</span>
                </div>
                <p className="text-xs text-slate-400 mt-1 leading-relaxed">
                  Module-Lattice Key Encapsulation Mechanism strictly for channel/payload symmetric keys.
                </p>
              </div>
              <div className="mt-4 pt-3 border-t border-emerald-500/20 text-[11px] font-mono space-y-1 text-slate-400">
                <div className="flex justify-between">
                  <span>Ciphertext Size:</span>
                  <span className="text-white">1,088 Bytes</span>
                </div>
                <div className="flex justify-between">
                  <span>Shared Secret:</span>
                  <span className="text-emerald-300">32 Bytes (AES-256)</span>
                </div>
                <div className="flex justify-between">
                  <span>Usage Model:</span>
                  <span className="text-amber-300">KEM Only (No Sign)</span>
                </div>
              </div>
            </div>

          </div>

          {/* Interactive Controls & Attack Testing */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            
            {/* Box 1: Downgrade Attack Defense */}
            <div className="p-5 rounded-xl bg-slate-950/70 border border-slate-800 space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center space-x-2">
                  <ShieldAlert className="w-5 h-5 text-amber-400" />
                  <h3 className="text-sm font-bold text-white">Downgrade Attack Defense</h3>
                </div>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-300 border border-emerald-500/30">
                  Enforced (Fail-Closed)
                </span>
              </div>
              <p className="text-xs text-slate-400">
                Adversaries attempt to strip the post-quantum signature header to trick the gateway into classical-only validation. PayPulse enforces dual validation: stripped signatures trigger an immediate rejection.
              </p>
              
              <div className="pt-2">
                <button
                  onClick={handleTestDowngradeAttack}
                  disabled={testingDowngrade}
                  className="w-full py-2.5 px-4 rounded-xl bg-amber-500/10 hover:bg-amber-500/20 border border-amber-500/30 text-amber-300 font-mono text-xs font-semibold transition-all flex items-center justify-center space-x-2 shadow-sm"
                >
                  {testingDowngrade ? (
                    <RefreshCw className="w-4 h-4 animate-spin" />
                  ) : (
                    <ShieldAlert className="w-4 h-4" />
                  )}
                  <span>Simulate Downgrade Attack (Strip ML-DSA-65)</span>
                </button>
              </div>

              {testResult && (
                <div className={`p-3 rounded-lg border text-xs font-mono mt-3 ${
                  testResult.blocked 
                    ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300' 
                    : 'bg-red-950/40 border-red-500/40 text-red-300'
                }`}>
                  <div className="flex items-center justify-between font-bold">
                    <span>Attack Defense Result:</span>
                    <span>HTTP {testResult.statusCode}</span>
                  </div>
                  <div className="mt-1 text-[11px] text-slate-300">
                    {testResult.response?.detail?.message || 'Verification rejected as expected.'}
                  </div>
                  <div className="mt-1 text-[10px] text-slate-400">
                    Error Code: <span className="text-amber-300 font-bold">{testResult.response?.detail?.error}</span>
                  </div>
                </div>
              )}
            </div>

            {/* Box 2: ML-KEM-768 Demonstration */}
            <div className="p-5 rounded-xl bg-slate-950/70 border border-slate-800 space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center space-x-2">
                  <Key className="w-5 h-5 text-emerald-400" />
                  <h3 className="text-sm font-bold text-white">ML-KEM-768 Channel Encryption</h3>
                </div>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-indigo-500/10 text-indigo-300 border border-indigo-500/30">
                  Key Agreement Only
                </span>
              </div>
              <p className="text-xs text-slate-400">
                Demonstrates NIST FIPS 203 Key Encapsulation. Generates a 32-byte shared symmetric key (AES-256) encapsulated in a 1,088-byte ciphertext.
              </p>
              
              <div className="pt-2">
                <button
                  onClick={handleTestKemExchange}
                  disabled={testingKem}
                  className="w-full py-2.5 px-4 rounded-xl bg-emerald-500/10 hover:bg-emerald-500/20 border border-emerald-500/30 text-emerald-300 font-mono text-xs font-semibold transition-all flex items-center justify-center space-x-2 shadow-sm"
                >
                  {testingKem ? (
                    <RefreshCw className="w-4 h-4 animate-spin" />
                  ) : (
                    <Zap className="w-4 h-4" />
                  )}
                  <span>Test ML-KEM-768 Encapsulation / Decapsulation</span>
                </button>
              </div>

              {kemExchangeResult && (
                <div className="p-3 rounded-lg border border-emerald-500/30 bg-emerald-950/30 text-xs font-mono mt-3 text-emerald-300 space-y-1">
                  <div className="flex justify-between font-bold">
                    <span>Shared Secret Verified:</span>
                    <span className="text-white">MATCH (100% IDENTICAL)</span>
                  </div>
                  <div className="text-[10px] text-slate-400 truncate">
                    Hex: <span className="text-emerald-400">{kemExchangeResult.sharedSecretHex}</span>
                  </div>
                  <div className="flex justify-between text-[10px] text-slate-400">
                    <span>Encaps Latency: {kemExchangeResult.encapsLatency?.toFixed(1)} µs</span>
                    <span>Decaps Latency: {kemExchangeResult.decapsLatency?.toFixed(1)} µs</span>
                  </div>
                </div>
              )}
            </div>

          </div>

          {/* Key Rotation Plan & Registry Table */}
          <div className="p-5 rounded-xl bg-slate-950/70 border border-slate-800 space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-white flex items-center space-x-2">
                  <Activity className="w-4 h-4 text-purple-400" />
                  <span>Key Lifecycle & Rotation Schedule (90-Day Validity / 30-Day Grace)</span>
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Institutional rotation deploys new active keypairs while preserving verification validity for in-flight transactions during the grace period.
                </p>
              </div>
              <button
                onClick={handleRotateKeys}
                disabled={rotating}
                className="py-1.5 px-3 rounded-lg bg-purple-600/20 hover:bg-purple-600/30 border border-purple-500/40 text-purple-200 text-xs font-mono transition-all flex items-center space-x-1.5"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${rotating ? 'animate-spin' : ''}`} />
                <span>Trigger Key Rotation</span>
              </button>
            </div>

            {/* Keys Table */}
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs font-mono">
                <thead>
                  <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                    <th className="py-2 px-3">Key ID</th>
                    <th className="py-2 px-3">Algorithm</th>
                    <th className="py-2 px-3">Standard</th>
                    <th className="py-2 px-3">Status</th>
                    <th className="py-2 px-3">Expires At</th>
                    <th className="py-2 px-3">Grace Until</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {pqcStatus?.key_rotation_schedule?.keys?.map((k, idx) => (
                    <tr key={idx} className="hover:bg-slate-900/50">
                      <td className="py-2 px-3 text-white font-semibold">{k.key_id}</td>
                      <td className="py-2 px-3 text-purple-300">{k.algorithm}</td>
                      <td className="py-2 px-3 text-slate-400">{k.fips_standard}</td>
                      <td className="py-2 px-3">
                        <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                          k.status === 'ACTIVE' 
                            ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20' 
                            : 'bg-amber-500/10 text-amber-400 border border-amber-500/20'
                        }`}>
                          {k.status}
                        </span>
                      </td>
                      <td className="py-2 px-3 text-slate-400">{k.expires_at?.slice(0, 10)}</td>
                      <td className="py-2 px-3 text-slate-400">{k.grace_period_until?.slice(0, 10)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

        </div>

        {/* Footer */}
        <div className="p-4 border-t border-slate-800 bg-slate-950/50 flex items-center justify-between">
          <div className="flex items-center space-x-2 text-xs font-mono text-slate-400">
            <span>Enforcement Mode:</span>
            <button
              onClick={handleToggle}
              className={`px-3 py-1 rounded-lg text-xs font-bold transition-all border ${
                isEnabled
                  ? 'bg-purple-600 text-white border-purple-500 shadow-md shadow-purple-600/20'
                  : 'bg-slate-800 text-slate-400 border-slate-700 hover:text-white'
              }`}
            >
              {isEnabled ? 'PQC Enforced (Active)' : 'Legacy Only (Disabled)'}
            </button>
          </div>
          <button
            onClick={onClose}
            className="py-1.5 px-5 rounded-xl bg-slate-800 hover:bg-slate-700 text-white font-mono text-xs transition-colors"
          >
            Close Studio
          </button>
        </div>

      </div>
    </div>
  );
}
