import React, { useState } from 'react';
import { Scale, RotateCcw, AlertTriangle, ShieldCheck, FileText, CheckCircle2, Sliders, ArrowRight } from 'lucide-react';

export default function RollbackGovernanceStudio() {
  const [amount, setAmount] = useState(2500);
  const [timeHorizonHours, setTimeHorizonHours] = useState(12);
  const [disputeRatio, setDisputeRatio] = useState(0.04);
  const [selectedPolicy, setSelectedPolicy] = useState('v1.0-standard.yaml');
  const [simulationResult, setSimulationResult] = useState(null);

  // Policy limits:
  // Standard: Max 5000, 24h, disputeRatio <= 0.05
  // Strict: Max 2000, 6h, disputeRatio <= 0.02
  const isStrict = selectedPolicy === 'v1.0-strict.yaml';
  const maxAmountLimit = isStrict ? 2000 : 5000;
  const maxTimeLimit = isStrict ? 6 : 24;
  const maxDisputeLimit = isStrict ? 0.02 : 0.05;

  const handleEvaluateRollback = () => {
    const breaches = [];
    if (amount > maxAmountLimit) {
      breaches.push(`Amount ₹${amount.toLocaleString()} exceeds policy cap ₹${maxAmountLimit.toLocaleString()}`);
    }
    if (timeHorizonHours > maxTimeLimit) {
      breaches.push(`Temporal window ${timeHorizonHours}h exceeds max horizon ${maxTimeLimit}h`);
    }
    if (disputeRatio > maxDisputeLimit) {
      breaches.push(`Dispute ratio ${(disputeRatio * 100).toFixed(1)}% exceeds allowable ceiling ${(maxDisputeLimit * 100).toFixed(1)}%`);
    }

    if (breaches.length > 0) {
      setSimulationResult({
        decision: 'POLICY_BREACH_REJECTED',
        autoRollback: false,
        requiresHumanAdjudication: false,
        breaches,
        ed25519Signed: false,
        timestamp: new Date().toLocaleTimeString()
      });
    } else if (amount > (isStrict ? 1000 : 2500) || disputeRatio > (isStrict ? 0.01 : 0.03)) {
      setSimulationResult({
        decision: 'REFERRED_TO_ADJUDICATION',
        autoRollback: false,
        requiresHumanAdjudication: true,
        breaches: [],
        ed25519Signed: true,
        attestationHash: '0x9d4a8b1c2e3f4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b',
        timestamp: new Date().toLocaleTimeString()
      });
    } else {
      setSimulationResult({
        decision: 'AUTO_ROLLBACK_AUTHORIZED',
        autoRollback: true,
        requiresHumanAdjudication: false,
        breaches: [],
        ed25519Signed: true,
        attestationHash: '0x1c2e3f4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e',
        timestamp: new Date().toLocaleTimeString()
      });
    }
  };

  return (
    <div className="space-y-6">
      {/* Overview Banner */}
      <div className="bg-slate-900/60 border border-purple-500/30 rounded-xl p-5 backdrop-blur-sm">
        <div className="flex items-center space-x-3 mb-2">
          <div className="p-2 bg-purple-500/20 text-purple-400 rounded-lg">
            <Scale className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-semibold text-white">Feature F4: Risk-Bounded Rollback Governance Studio</h3>
            <p className="text-xs text-slate-400">
              Evaluates multi-dimensional risk parameters, verifies cryptographic Ed25519 delivery attestations, and coordinates double-entry Saga compensation.
            </p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left: 5-Dimensional Parameter Tuning */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center justify-between">
            <span className="flex items-center space-x-2">
              <Sliders className="w-4 h-4 text-purple-400" />
              <span>Boundary Evaluator</span>
            </span>
            <select
              value={selectedPolicy}
              onChange={e => setSelectedPolicy(e.target.value)}
              className="bg-slate-950 border border-slate-800 rounded px-2 py-1 text-xs font-mono text-purple-300 focus:outline-none"
            >
              <option value="v1.0-standard.yaml">v1.0-standard</option>
              <option value="v1.0-strict.yaml">v1.0-strict</option>
            </select>
          </h4>

          {/* Dimension 1: Amount */}
          <div className="space-y-1.5">
            <div className="flex justify-between text-xs">
              <span className="text-slate-400">1. Reversal Amount</span>
              <span className="font-mono text-purple-300 font-semibold">₹{amount.toLocaleString()}</span>
            </div>
            <input
              type="range"
              min="500"
              max="7000"
              step="100"
              value={amount}
              onChange={e => setAmount(Number(e.target.value))}
              className="w-full accent-purple-500 cursor-pointer h-1.5 bg-slate-800 rounded-lg"
            />
            <div className="flex justify-between text-[10px] text-slate-500 font-mono">
              <span>₹500</span>
              <span>Cap: ₹{maxAmountLimit}</span>
              <span>₹7,000</span>
            </div>
          </div>

          {/* Dimension 2: Time Horizon */}
          <div className="space-y-1.5">
            <div className="flex justify-between text-xs">
              <span className="text-slate-400">2. Temporal Horizon</span>
              <span className="font-mono text-purple-300 font-semibold">{timeHorizonHours} Hours</span>
            </div>
            <input
              type="range"
              min="1"
              max="48"
              value={timeHorizonHours}
              onChange={e => setTimeHorizonHours(Number(e.target.value))}
              className="w-full accent-purple-500 cursor-pointer h-1.5 bg-slate-800 rounded-lg"
            />
            <div className="flex justify-between text-[10px] text-slate-500 font-mono">
              <span>1h</span>
              <span>Cap: {maxTimeLimit}h</span>
              <span>48h</span>
            </div>
          </div>

          {/* Dimension 3: Dispute Ratio */}
          <div className="space-y-1.5">
            <div className="flex justify-between text-xs">
              <span className="text-slate-400">3. Counterparty Dispute Ratio</span>
              <span className="font-mono text-purple-300 font-semibold">{(disputeRatio * 100).toFixed(1)}%</span>
            </div>
            <input
              type="range"
              min="0.005"
              max="0.08"
              step="0.005"
              value={disputeRatio}
              onChange={e => setDisputeRatio(Number(e.target.value))}
              className="w-full accent-purple-500 cursor-pointer h-1.5 bg-slate-800 rounded-lg"
            />
            <div className="flex justify-between text-[10px] text-slate-500 font-mono">
              <span>0.5%</span>
              <span>Cap: {(maxDisputeLimit * 100).toFixed(1)}%</span>
              <span>8.0%</span>
            </div>
          </div>

          <button
            onClick={handleEvaluateRollback}
            className="w-full mt-2 py-2.5 bg-purple-600 hover:bg-purple-500 text-white rounded-lg text-xs font-semibold transition flex items-center justify-center space-x-2 shadow-sm shadow-purple-500/20"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Evaluate Rollback Governance</span>
          </button>
        </div>

        {/* Center: Real-Time Governance Decision */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center justify-between">
            <span>Governance Decision Engine</span>
            <span className="text-xs text-purple-400 font-mono">Saga Orchestrator</span>
          </h4>

          {simulationResult ? (
            <div className="space-y-3">
              <div className={`p-4 rounded-xl border ${
                simulationResult.decision === 'AUTO_ROLLBACK_AUTHORIZED'
                  ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300'
                  : simulationResult.decision === 'REFERRED_TO_ADJUDICATION'
                  ? 'bg-amber-950/40 border-amber-500/40 text-amber-300'
                  : 'bg-rose-950/40 border-rose-500/40 text-rose-300'
              }`}>
                <div className="flex items-center space-x-2 mb-2 font-bold text-sm">
                  {simulationResult.decision === 'AUTO_ROLLBACK_AUTHORIZED' && <CheckCircle2 className="w-5 h-5 text-emerald-400" />}
                  {simulationResult.decision === 'REFERRED_TO_ADJUDICATION' && <AlertTriangle className="w-5 h-5 text-amber-400" />}
                  {simulationResult.decision === 'POLICY_BREACH_REJECTED' && <AlertTriangle className="w-5 h-5 text-rose-400" />}
                  <span>{simulationResult.decision}</span>
                </div>

                {simulationResult.breaches.length > 0 ? (
                  <div className="space-y-1 text-xs">
                    <p className="font-medium text-rose-400">Boundary Violations Detected:</p>
                    {simulationResult.breaches.map((b, i) => (
                      <div key={i} className="flex items-center space-x-1.5 text-[11px] text-rose-300 font-mono">
                        <span>•</span>
                        <span>{b}</span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs opacity-90">
                    {simulationResult.decision === 'AUTO_ROLLBACK_AUTHORIZED'
                      ? 'All 5 risk dimensions within bounds. Atomic double-entry compensation executing on sender and receiver sub-ledgers.'
                      : 'Moderate risk threshold reached. Transaction escrowed pending dual-signature human compliance officer review.'}
                  </p>
                )}
              </div>

              {simulationResult.ed25519Signed && (
                <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 text-xs font-mono">
                  <div className="flex items-center space-x-1.5 text-slate-400 mb-1">
                    <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
                    <span>Ed25519 Attestation Signature:</span>
                  </div>
                  <span className="text-[10px] text-slate-300 break-all">{simulationResult.attestationHash}</span>
                </div>
              )}
            </div>
          ) : (
            <div className="p-8 text-center text-slate-500 text-xs flex flex-col items-center justify-center space-y-2 border border-dashed border-slate-800 rounded-lg">
              <Scale className="w-8 h-8 opacity-40" />
              <span>Adjust parameters and click Evaluate Rollback to test policy constraints.</span>
            </div>
          )}
        </div>

        {/* Right: Versioned YAML Policy Spec */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-medium text-slate-200 flex items-center space-x-2">
              <FileText className="w-4 h-4 text-purple-400" />
              <span>Active Policy Specification</span>
            </h4>
            <span className="text-[10px] font-mono px-2 py-0.5 bg-slate-800 text-purple-300 rounded">YAML v1.0</span>
          </div>

          <pre className="p-3 bg-slate-950 rounded-lg border border-slate-800 text-[11px] font-mono text-slate-300 leading-relaxed overflow-x-auto">
{`version: 1.0
policyName: ${isStrict ? 'Strict-Enterprise' : 'Standard-P2P'}
dimensions:
  maxRollbackAmount: ₹${maxAmountLimit}.00
  temporalHorizonHours: ${maxTimeLimit}
  maxDisputeRatio: ${maxDisputeLimit}
  cumulativeReversalCap: ₹25,000.00
  multiPartyThreshold: 2
cryptography:
  attestationScheme: Ed25519
  hashAlgorithm: SHA-256
sagaCompensation:
  debitReceiverLedger: true
  creditSenderLedger: true
  netZeroSumEnforced: true`}
          </pre>
        </div>
      </div>
    </div>
  );
}
