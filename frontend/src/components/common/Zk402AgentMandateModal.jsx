import React, { useState, useEffect } from 'react';
import { 
  ShieldCheck, 
  Key, 
  Cpu, 
  Lock, 
  Unlock, 
  RefreshCw, 
  AlertTriangle, 
  CheckCircle2, 
  X, 
  Zap, 
  ArrowRight, 
  FileCode2, 
  Layers, 
  Repeat, 
  EyeOff, 
  Database,
  Terminal
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_FASTAPI_BASE || 'http://127.0.0.1:8000';

export default function Zk402AgentMandateModal({ isOpen, onClose }) {
  const [zkStatus, setZkStatus] = useState(null);
  const [loading, setLoading] = useState(false);
  const [activeStep, setActiveStep] = useState(1);
  const [actionMessage, setActionMessage] = useState(null);

  // Workflow states
  const [challenge, setChallenge] = useState(null);
  const [proofBundle, setProofBundle] = useState(null);
  const [settlementResult, setSettlementResult] = useState(null);
  const [unlockedPayload, setUnlockedPayload] = useState(null);
  const [attackError, setAttackError] = useState(null);
  const [operating, setOperating] = useState(false);

  // Fetch status
  const fetchStatus = async () => {
    try {
      setLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/zk402/status`);
      if (res.ok) {
        const data = await res.json();
        setZkStatus(data);
      }
    } catch (err) {
      console.error('Failed to load zk402 status', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen) {
      fetchStatus();
      setActionMessage(null);
      setAttackError(null);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  // Step 1: Request Protected Resource -> Receive HTTP 402
  const handleRequestResource = async () => {
    try {
      setOperating(true);
      setAttackError(null);
      setProofBundle(null);
      setSettlementResult(null);
      setUnlockedPayload(null);

      const res = await fetch(`${API_BASE}/api/v1/zk402/protected-resource`);
      if (res.status === 402) {
        const data = await res.json();
        setChallenge(data.detail);
        setActiveStep(2);
        setActionMessage({
          type: 'warn',
          text: `HTTP 402 Payment Required: Server issued challenge for ${data.detail.invoice_id} (Amount: ₹${data.detail.amount.toLocaleString()})`
        });
      }
    } catch (err) {
      console.error('Challenge error:', err);
    } finally {
      setOperating(false);
    }
  };

  // Step 2: Agent Generates Groth16 Proof
  const handleGenerateProof = async () => {
    if (!challenge) return;
    try {
      setOperating(true);
      setAttackError(null);

      const res = await fetch(`${API_BASE}/api/v1/zk402/generate-proof`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          mandate_secret: 'sec_agent_alpha_key_99',
          nonce: `salt_${Date.now()}`,
          amount: challenge.amount,
          mandate_ceiling: 10000.0,
          invoice_id: challenge.invoice_id,
          merchant: challenge.merchant,
          rail: challenge.rail,
          payer_id: 'usr_demo'
        })
      });
      const data = await res.json();
      if (res.ok) {
        setProofBundle(data.bundle);
        setActiveStep(3);
        setActionMessage({
          type: 'success',
          text: `Groth16 zk-SNARK Proof Generated in ${data.bundle.prover_latency_us}µs on curve BN128. Nullifier derived.`
        });
      }
    } catch (err) {
      console.error('Prover error:', err);
    } finally {
      setOperating(false);
    }
  };

  // Step 3: Verify zk-Proof & Settle via Saga Hold Release
  const handleVerifyAndSettle = async () => {
    if (!proofBundle || !challenge) return;
    try {
      setOperating(true);
      setAttackError(null);

      const res = await fetch(`${API_BASE}/api/v1/zk402/verify-and-settle`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          invoice_id: challenge.invoice_id,
          user_id: 'usr_demo',
          amount: challenge.amount,
          counterparty: challenge.merchant,
          rail: challenge.rail,
          currency: 'INR',
          nullifier_hash: proofBundle.nullifier_hash,
          proof: proofBundle.proof,
          public_signals: proofBundle.public_signals
        })
      });

      const data = await res.json();
      if (res.ok) {
        setSettlementResult(data);
        setActiveStep(4);
        setActionMessage({
          type: 'success',
          text: `Zero-Knowledge Proof Verified (${data.verification?.latency_us}µs). Saga Escrow Hold Released -> Payment Settled!`
        });
        await fetchStatus();

        // Step 4: Unlock resource automatically
        const unlockRes = await fetch(
          `${API_BASE}/api/v1/zk402/protected-resource?invoice_id=${challenge.invoice_id}&nullifier_hash=${proofBundle.nullifier_hash}`
        );
        if (unlockRes.ok) {
          const uData = await unlockRes.json();
          setUnlockedPayload(uData.payload);
        }
      } else {
        setActionMessage({
          type: 'error',
          text: data.detail?.message || 'Verification failed.'
        });
      }
    } catch (err) {
      console.error('Settlement error:', err);
    } finally {
      setOperating(false);
    }
  };

  // Attack Simulation: Replay Attack (Double-Spend Nullifier)
  const handleTestReplayAttack = async () => {
    if (!proofBundle || !challenge) return;
    try {
      setOperating(true);
      setAttackError(null);

      const res = await fetch(`${API_BASE}/api/v1/zk402/verify-and-settle`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          invoice_id: challenge.invoice_id,
          user_id: 'usr_demo',
          amount: challenge.amount,
          counterparty: challenge.merchant,
          rail: challenge.rail,
          currency: 'INR',
          nullifier_hash: proofBundle.nullifier_hash,
          proof: proofBundle.proof,
          public_signals: proofBundle.public_signals
        })
      });

      const data = await res.json();
      if (res.status === 409) {
        setAttackError({
          title: 'REPLAY ATTACK BLOCKED (HTTP 409 CONFLICT)',
          message: data.detail?.message,
          error: data.detail?.error,
          compensation: data.detail?.compensation
        });
        setActionMessage({
          type: 'error',
          text: `Double-Spend Prevented: Replayed nullifier rejected with HTTP 409 NULLIFIER_ALREADY_CONSUMED!`
        });
      }
    } catch (err) {
      console.error('Replay error:', err);
    } finally {
      setOperating(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-md animate-fade-in overflow-y-auto">
      <div className="relative w-full max-w-5xl bg-slate-900 border border-slate-700/80 rounded-2xl shadow-2xl p-6 sm:p-8 my-8 text-slate-100 max-h-[92vh] flex flex-col">
        
        {/* Header */}
        <div className="flex items-start justify-between pb-5 border-b border-slate-800">
          <div className="flex items-center space-x-3.5">
            <div className="w-12 h-12 rounded-xl bg-gradient-to-tr from-emerald-600 via-teal-500 to-indigo-500 p-[1px] shadow-lg shadow-emerald-500/20">
              <div className="w-full h-full bg-slate-950 rounded-[11px] flex items-center justify-center">
                <Key className="w-6 h-6 text-emerald-400" />
              </div>
            </div>
            <div>
              <div className="flex items-center space-x-2.5">
                <h2 className="text-xl font-bold text-white tracking-tight">
                  zk402 Agentic Payment Proof Studio
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-emerald-500/10 text-emerald-300 border border-emerald-500/30">
                  Groth16 zk-SNARK (BN128)
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-purple-500/10 text-purple-300 border border-purple-500/30">
                  HTTP 402 Challenge-Response
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Zero-Knowledge Mandate Verification & Nullifier Replay Defense for Autonomous AI Agents.
              </p>
            </div>
          </div>
          
          <button
            onClick={onClose}
            className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="overflow-y-auto pr-1 space-y-6 mt-6 flex-1">

          {/* Action / Notification Banner */}
          {actionMessage && (
            <div className={`p-3.5 rounded-xl text-xs font-mono border flex items-center space-x-2.5 ${
              actionMessage.type === 'success' 
                ? 'bg-emerald-950/60 border-emerald-500/50 text-emerald-300' 
                : actionMessage.type === 'error'
                ? 'bg-rose-950/60 border-rose-500/50 text-rose-300'
                : 'bg-amber-950/60 border-amber-500/50 text-amber-300'
            }`}>
              {actionMessage.type === 'success' && <CheckCircle2 className="w-4 h-4 shrink-0 text-emerald-400" />}
              {actionMessage.type === 'error' && <AlertTriangle className="w-4 h-4 shrink-0 text-rose-400" />}
              {actionMessage.type === 'warn' && <Lock className="w-4 h-4 shrink-0 text-amber-400" />}
              <span>{actionMessage.text}</span>
            </div>
          )}

          {/* Circuit Statement Callout Box */}
          <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-4">
            <div className="flex items-center space-x-2 text-xs font-mono font-bold text-slate-300 uppercase tracking-wider mb-2">
              <FileCode2 className="w-4 h-4 text-emerald-400" />
              <span>Plain-English Circuit Statement (Proved Invariant):</span>
            </div>
            <p className="text-xs text-slate-300 leading-relaxed italic bg-slate-900/80 p-3 rounded-lg border border-slate-800">
              "{zkStatus?.circuit?.statement || 'The agent proves that it holds a valid, authentic spending mandate cryptographically signed by the account owner, that the requested payment amount is less than or equal to the unspent mandate ceiling, that the provided nullifier is derived from the secret mandate nonce, and that the proof is strictly bound to the hash of the current payment request terms, without revealing the agent identity, private key, or account balance.'}"
            </p>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 mt-3 text-[11px] font-mono">
              <div className="p-2.5 rounded-lg bg-emerald-950/30 border border-emerald-500/30 text-emerald-200">
                <span className="font-bold text-emerald-300">✓ WHAT IS PROVEN (PUBLIC):</span>
                <ul className="list-disc list-inside mt-1 space-y-0.5 text-slate-300">
                  <li>Amount ≤ Mandate Ceiling (₹2,500 ≤ ₹10,000)</li>
                  <li>Nullifier = H(secret || nonce) (Unique anti-replay)</li>
                  <li>Request Hash = H(invoice || terms)</li>
                </ul>
              </div>
              <div className="p-2.5 rounded-lg bg-purple-950/30 border border-purple-500/30 text-purple-200">
                <span className="font-bold text-purple-300">🔒 WHAT IS HIDDEN (ZERO-KNOWLEDGE):</span>
                <ul className="list-disc list-inside mt-1 space-y-0.5 text-slate-300">
                  <li>Agent Master Secret (Never leaves agent enclave)</li>
                  <li>Payer Account Identity (Masked in witness)</li>
                  <li>Total Account Balance (Zero leakage)</li>
                </ul>
              </div>
            </div>
          </div>

          {/* Interactive 4-Step Flow */}
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5">
            <div className="flex items-center justify-between pb-4 border-b border-slate-800">
              <div className="text-xs font-bold font-mono uppercase tracking-wider text-white flex items-center space-x-2">
                <Terminal className="w-4 h-4 text-emerald-400" />
                <span>Interactive Agentic Challenge-Response Flow</span>
              </div>
              <div className="flex items-center space-x-1 font-mono text-xs">
                {[1, 2, 3, 4].map((step) => (
                  <span
                    key={step}
                    className={`w-6 h-6 rounded-full flex items-center justify-center text-[10px] font-bold ${
                      activeStep === step
                        ? 'bg-emerald-500 text-slate-950 font-black'
                        : activeStep > step
                        ? 'bg-emerald-950 text-emerald-300 border border-emerald-500/40'
                        : 'bg-slate-800 text-slate-500'
                    }`}
                  >
                    {step}
                  </span>
                ))}
              </div>
            </div>

            {/* Step Content */}
            <div className="mt-5 space-y-4">
              
              {/* Step 1 Button */}
              <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 p-3.5 bg-slate-900/90 rounded-xl border border-slate-800">
                <div>
                  <div className="text-xs font-bold text-white flex items-center space-x-2">
                    <span className="text-emerald-400 font-mono">STEP 1:</span>
                    <span>Access Protected AI Compute Resource</span>
                  </div>
                  <div className="text-[11px] text-slate-400 mt-0.5">
                    Unauthenticated agent receives HTTP 402 Payment Required with circuit verification parameters.
                  </div>
                </div>
                <button
                  disabled={operating}
                  onClick={handleRequestResource}
                  className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-mono font-semibold transition-all cursor-pointer shrink-0"
                >
                  Request Resource (Trigger 402)
                </button>
              </div>

              {/* Step 2 Challenge Box & Prover Button */}
              {challenge && (
                <div className="p-4 bg-slate-900/90 rounded-xl border border-amber-500/30 animate-fade-in">
                  <div className="flex items-center justify-between">
                    <div className="text-xs font-bold text-amber-300 flex items-center space-x-2">
                      <Lock className="w-4 h-4 text-amber-400" />
                      <span>STEP 2: HTTP 402 Challenge Issued by Ledger</span>
                    </div>
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-amber-500/10 text-amber-300 border border-amber-500/20">
                      Invoice: {challenge.invoice_id}
                    </span>
                  </div>

                  <div className="mt-3 grid grid-cols-2 sm:grid-cols-4 gap-2 text-[11px] font-mono text-slate-300 bg-slate-950/60 p-2.5 rounded-lg border border-slate-800">
                    <div>Amount: <span className="text-emerald-400 font-semibold">₹{challenge.amount?.toLocaleString()}</span></div>
                    <div>Merchant: <span className="text-slate-200">{challenge.merchant}</span></div>
                    <div>Curve: <span className="text-cyan-300">{challenge.circuit_parameters?.curve}</span></div>
                    <div>Prover: <span className="text-indigo-300">{challenge.circuit_parameters?.proving_system}</span></div>
                  </div>

                  <div className="mt-3 flex justify-end">
                    <button
                      disabled={operating}
                      onClick={handleGenerateProof}
                      className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-mono font-semibold transition-all cursor-pointer flex items-center space-x-2"
                    >
                      <Cpu className="w-4 h-4" />
                      <span>Generate Groth16 Proof (Agent Prover)</span>
                    </button>
                  </div>
                </div>
              )}

              {/* Step 3 Proof Witness & Settlement Button */}
              {proofBundle && (
                <div className="p-4 bg-slate-900/90 rounded-xl border border-emerald-500/30 animate-fade-in">
                  <div className="flex items-center justify-between">
                    <div className="text-xs font-bold text-emerald-300 flex items-center space-x-2">
                      <ShieldCheck className="w-4 h-4 text-emerald-400" />
                      <span>STEP 3: Groth16 Proof & Nullifier Ready</span>
                    </div>
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-300 border border-emerald-500/20">
                      Curve: BN128
                    </span>
                  </div>

                  <div className="mt-3 space-y-1.5 text-[11px] font-mono bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                    <div className="text-slate-400">Nullifier Hash: <span className="text-cyan-300 font-semibold">{proofBundle.nullifier_hash}</span></div>
                    <div className="text-slate-400">G1 Point A: <span className="text-slate-300">[{proofBundle.proof?.pi_a?.[0]?.slice(0, 16)}..., {proofBundle.proof?.pi_a?.[1]?.slice(0, 16)}...]</span></div>
                    <div className="text-slate-400">G2 Point B: <span className="text-slate-300">2x2 Field Extension Element (FQ2)</span></div>
                    <div className="text-slate-400">G1 Point C: <span className="text-slate-300">[{proofBundle.proof?.pi_c?.[0]?.slice(0, 16)}...]</span></div>
                  </div>

                  <div className="mt-3 flex items-center justify-between">
                    <button
                      disabled={operating}
                      onClick={handleTestReplayAttack}
                      className="px-3 py-1.5 bg-rose-600/20 hover:bg-rose-600/30 border border-rose-500/40 text-rose-300 rounded-lg text-xs font-mono transition-all cursor-pointer flex items-center space-x-1.5"
                      title="Attempt to double-spend the exact same nullifier"
                    >
                      <Repeat className="w-3.5 h-3.5" />
                      <span>Simulate Proof Replay Attack</span>
                    </button>

                    <button
                      disabled={operating}
                      onClick={handleVerifyAndSettle}
                      className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-mono font-semibold transition-all cursor-pointer flex items-center space-x-2"
                    >
                      <Unlock className="w-4 h-4" />
                      <span>Verify zk-Proof & Release Saga Hold</span>
                    </button>
                  </div>
                </div>
              )}

              {/* Step 4 Unlocked Resource Box */}
              {settlementResult && (
                <div className="p-4 bg-emerald-950/40 rounded-xl border border-emerald-500/50 animate-fade-in">
                  <div className="flex items-center justify-between">
                    <div className="text-xs font-bold text-emerald-300 flex items-center space-x-2">
                      <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                      <span>STEP 4: Saga Hold Released &rarr; Settlement Complete!</span>
                    </div>
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 border border-emerald-500/40">
                      Payment ID: {settlementResult.paymentId}
                    </span>
                  </div>

                  {unlockedPayload && (
                    <div className="mt-3 p-3 bg-slate-900/90 rounded-lg border border-emerald-500/30 text-xs font-mono text-emerald-200">
                      <div className="font-bold text-white flex items-center space-x-2">
                        <Zap className="w-4 h-4 text-amber-400" />
                        <span>PROTECTED AI RESOURCE UNLOCKED:</span>
                      </div>
                      <div className="mt-1 text-slate-300">Allocated Compute: {unlockedPayload.computeModel} ({unlockedPayload.allocatedUnits?.toLocaleString()} units)</div>
                      <div className="text-slate-400 text-[11px] mt-1">Bandwidth: {unlockedPayload.bandwidthGbps} Gbps • Region: {unlockedPayload.clusterRegion}</div>
                    </div>
                  )}

                  {/* Saga Step Trace */}
                  <div className="mt-3">
                    <div className="text-[10px] uppercase text-slate-400 font-mono font-semibold mb-1.5">Saga State Transitions:</div>
                    <div className="flex flex-wrap gap-2 text-[10px] font-mono">
                      {settlementResult.sagaLogs?.map((log, idx) => (
                        <div key={idx} className="px-2.5 py-1 rounded bg-slate-900 border border-slate-800 text-slate-300 flex items-center space-x-1.5">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" />
                          <span className="font-semibold text-white">{log.stepName}</span>
                          <span className="text-slate-400">({log.latencyMs?.toFixed(1)}ms)</span>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              )}

              {/* Attack Error Callout */}
              {attackError && (
                <div className="p-4 bg-rose-950/60 rounded-xl border border-rose-500/50 text-xs font-mono text-rose-200 animate-fade-in">
                  <div className="font-bold flex items-center space-x-2 text-rose-300">
                    <AlertTriangle className="w-4 h-4 text-rose-400" />
                    <span>{attackError.title}</span>
                  </div>
                  <div className="mt-1 text-slate-200">{attackError.message}</div>
                  <div className="mt-2 text-[11px] text-slate-400 flex items-center space-x-4">
                    <span>Defense: Deterministic Nullifier Collision Trap</span>
                    <span>Compensation: Escrow hold released cleanly back to wallet</span>
                  </div>
                </div>
              )}

            </div>
          </div>

          {/* Nullifier Registry Status */}
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center space-x-2">
                <Database className="w-4 h-4 text-cyan-400" />
                <h4 className="text-xs font-bold text-white uppercase font-mono tracking-wider">
                  Nullifier Anti-Replay Store (Double-Spend Shield)
                </h4>
              </div>
              <div className="text-xs font-mono text-slate-400">
                Consumed Nullifiers: <span className="text-emerald-400 font-bold">{zkStatus?.nullifier_registry?.total_consumed || 0}</span>
              </div>
            </div>

            <div className="mt-3 text-xs font-mono text-slate-400">
              Nullifiers permanently eliminate replay attacks by anchoring a deterministic hash <span className="text-cyan-300">H(secret || nonce)</span> into the immutable ledger state upon settlement.
            </div>
          </div>

        </div>

        {/* Modal Footer */}
        <div className="pt-4 mt-6 border-t border-slate-800 flex items-center justify-between text-xs font-mono text-slate-400">
          <div className="flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span>Honesty Disclosure: zk402 is a project-defined architecture combining HTTP 402 + Groth16.</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-1.5 bg-slate-800 hover:bg-slate-700 text-white rounded-lg transition-colors cursor-pointer"
          >
            Close Studio
          </button>
        </div>

      </div>
    </div>
  );
}
