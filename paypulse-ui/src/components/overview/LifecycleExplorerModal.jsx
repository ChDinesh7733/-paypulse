import React, { useState } from 'react';
import { 
  GitBranch, CheckCircle2, Clock, X, ArrowRight, Database, Shield, Zap, Lock, Terminal, FileCode, Check
} from 'lucide-react';

export default function LifecycleExplorerModal({ isOpen, onClose, transaction }) {
  const [selectedStepIndex, setSelectedStepIndex] = useState(0);

  if (!isOpen || !transaction) return null;

  const aggregateId = transaction.aggregateId || `agg_${transaction.id || '9f81a20c'}`;
  const isHeld = transaction.status === 'HELD';

  const SAGA_STEPS = [
    {
      id: 1,
      name: 'Command Received',
      rail: 'API Ingress',
      durationMs: '1.2ms',
      status: 'CONFIRMED',
      desc: 'Client dispatched payment intent with idempotency key and trace context via Spring Cloud Gateway.',
      payload: {
        eventType: 'COMMAND_INGESTED',
        aggregateId,
        idempotencyKey: `idem_${transaction.referenceId || 'pay_01'}`,
        traceId: transaction.traceId,
        clientIp: '192.168.1.104',
        amount: transaction.amountInr,
        currency: 'INR'
      }
    },
    {
      id: 2,
      name: 'Policy Evaluated',
      rail: 'OPA WASM Data Plane',
      durationMs: '0.4ms',
      status: isHeld ? 'HELD_BY_POLICY' : 'CONFIRMED',
      desc: isHeld 
        ? `Policy V2 Triggered Hold: ${transaction.heldReason || 'Risk score > 0.85'}`
        : 'Evaluated corridor ceiling, velocity checks, and sanctions rules in <15µs WASM bytecode.',
      payload: {
        eventType: 'POLICY_EVALUATED',
        aggregateId,
        policyVersion: 'v1.5.0-wasm',
        result: isHeld ? 'POLICY_HOLD' : 'ALLOW',
        riskScore: isHeld ? 0.88 : 0.04,
        structuredReason: transaction.heldReason || 'ALLOW_CLEARED',
        evalLatencyMicros: 14.2
      }
    },
    {
      id: 3,
      name: 'Mandate Verified',
      rail: 'VAM Biscuit Engine',
      durationMs: '2.1ms',
      status: 'CONFIRMED',
      desc: transaction.isAgent 
        ? `Cryptographically verified Biscuit token (${transaction.biscuitToken}) for ${transaction.agentName}. Daily budget intact.`
        : 'User authorization verified via FIDO2 WebAuthn biometric key signature.',
      payload: {
        eventType: 'MANDATE_VERIFIED',
        aggregateId,
        mandateType: transaction.isAgent ? 'AI_AGENT_BISCUIT_TOKEN' : 'RETAIL_USER_SIGNATURE',
        agentName: transaction.agentName || null,
        biscuitToken: transaction.biscuitToken || 'bis_tok_user_session',
        attenuationProof: 'ED25519_OK'
      }
    },
    {
      id: 4,
      name: 'Rail Dispatched (UPI)',
      rail: 'Instant Rail STIP Adapter',
      durationMs: isHeld ? 'SKIPPED' : '28.4ms',
      status: isHeld ? 'SKIPPED' : 'CONFIRMED',
      desc: isHeld
        ? 'Dispatch withheld pending multi-signature compliance override.'
        : 'ISO 20022 pacs.008 message routed to NPCI UPI switch connector with sub-50ms priority flag.',
      payload: {
        eventType: 'RAIL_DISPATCHED',
        aggregateId,
        rail: 'UPI_DIRECT_STIP',
        corridor: 'DOMESTIC_FAST_CLEARING',
        uetr: '4f9c8d20-1a74-42b1-9871-3c9f28a01b74',
        switchAcks: isHeld ? 'HOLD_SUSPENDED' : 'ACK_RECEIVED_200'
      }
    },
    {
      id: 5,
      name: 'Settlement Confirmed',
      rail: 'PostgreSQL & Redlock Mutex',
      durationMs: isHeld ? 'SKIPPED' : '3.8ms',
      status: isHeld ? 'SKIPPED' : 'CONFIRMED',
      desc: isHeld
        ? 'Funds held in escrow sub-ledger; source wallet locked against concurrent drain.'
        : 'Double-entry balanced ledger updated; transactional outbox event committed.',
      payload: {
        eventType: 'SETTLEMENT_COMMITTED',
        aggregateId,
        debitLedger: `wallet:debit:${transaction.id}`,
        creditLedger: `corridor:clearing:upi`,
        netDelta: '0.0000_ZERO_SUM',
        lockReleased: true
      }
    },
    {
      id: 6,
      name: 'Proof Assembled',
      rail: 'Merkle Accumulator',
      durationMs: '0.9ms',
      status: 'CONFIRMED',
      desc: 'Leaf hash appended to batch Merkle tree; signed with ECDSA NIST P-256 for non-repudiation.',
      payload: {
        eventType: 'PROOF_ASSEMBLED',
        aggregateId,
        merkleRoot: transaction.merkleRoot || "0x8f7b3c2e140d5889a7a972138b0e6fc851b4421b93f2ad304918e77df021b72e",
        leafIndex: 4,
        signature: transaction.signature ? transaction.signature.slice(0, 32) + '...' : '0x30450221...',
        prover: 'Browser Native SubtleCrypto API'
      }
    }
  ];

  const activeStep = SAGA_STEPS[selectedStepIndex];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/85 backdrop-blur-md animate-fade-in font-sans">
      <div className="bg-slate-900 border border-slate-700/80 rounded-2xl max-w-4xl w-full p-6 space-y-6 shadow-2xl relative max-h-[92vh] overflow-y-auto">
        {/* Top Accent */}
        <div className="h-1 bg-gradient-to-r from-indigo-500 via-cyan-400 to-emerald-500 absolute top-0 left-0 right-0 rounded-t-2xl" />

        {/* Modal Header */}
        <div className="flex items-center justify-between border-b border-slate-800 pb-4">
          <div className="flex items-center space-x-3">
            <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
              <GitBranch className="w-5 h-5 text-indigo-400" />
            </div>
            <div>
              <h3 className="text-base font-bold text-white tracking-tight flex items-center space-x-2">
                <span>The Lifecycle Explorer (Saga Progression DAG)</span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-indigo-950 text-indigo-300 border border-indigo-500/30">
                  EVENT STORE TIMELINE
                </span>
              </h3>
              <p className="text-xs text-slate-400 font-mono">
                Aggregate ID: <span className="text-cyan-300 font-semibold">{aggregateId}</span> • Ref: {transaction.referenceId}
              </p>
            </div>
          </div>

          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-white rounded-lg transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Visual Graph / DAG Steps */}
        <div className="bg-slate-950/80 border border-slate-800 rounded-2xl p-4">
          <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider mb-3 flex items-center justify-between">
            <span>Saga Pipeline Nodes (Click any node to inspect Event Store JSON):</span>
            <span className="text-emerald-400 font-bold">{isHeld ? '1 HOLD ENCOUNTERED' : 'ALL 6 STEPS COMPLETED'}</span>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2 relative">
            {SAGA_STEPS.map((step, idx) => {
              const isSelected = selectedStepIndex === idx;
              const isStepHeld = step.status === 'HELD_BY_POLICY';
              const isStepSkipped = step.status === 'SKIPPED';

              return (
                <button
                  key={step.id}
                  onClick={() => setSelectedStepIndex(idx)}
                  className={`p-3 rounded-xl border text-left transition-all relative flex flex-col justify-between min-h-[115px] ${
                    isSelected
                      ? 'bg-indigo-950/60 border-indigo-500 shadow-lg shadow-indigo-500/20 ring-1 ring-indigo-400/50'
                      : isStepHeld
                      ? 'bg-rose-950/40 border-rose-500/60 text-rose-300'
                      : isStepSkipped
                      ? 'bg-slate-900/40 border-slate-800/60 opacity-50'
                      : 'bg-slate-900/80 border-slate-800 hover:border-slate-700'
                  }`}
                >
                  <div>
                    <div className="flex items-center justify-between text-[10px] font-mono text-slate-400 mb-1">
                      <span>STEP 0{step.id}</span>
                      <span className={`px-1 rounded text-[9px] ${
                        isStepHeld ? 'bg-rose-900 text-rose-200' : isStepSkipped ? 'bg-slate-800 text-slate-400' : 'bg-emerald-950 text-emerald-300'
                      }`}>
                        {step.durationMs}
                      </span>
                    </div>
                    <div className="font-bold text-xs text-white leading-tight mb-1">
                      {step.name}
                    </div>
                  </div>

                  <div className="flex items-center justify-between pt-1 border-t border-slate-800/60 text-[10px] font-mono">
                    <span className="text-slate-400 truncate">{step.rail.split(' ')[0]}</span>
                    {isStepHeld ? (
                      <span className="text-rose-400 font-bold">HOLD</span>
                    ) : isStepSkipped ? (
                      <span className="text-slate-500">SKIP</span>
                    ) : (
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                    )}
                  </div>
                </button>
              );
            })}
          </div>
        </div>

        {/* Selected Node Deep-Dive Inspector */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs font-mono">
          {/* Left: Step Description */}
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4 space-y-3">
            <div className="flex items-center justify-between border-b border-slate-800 pb-2">
              <span className="font-bold text-white text-sm flex items-center space-x-2">
                <span>Step 0{activeStep.id}: {activeStep.name}</span>
              </span>
              <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                activeStep.status === 'CONFIRMED'
                  ? 'bg-emerald-950 text-emerald-400 border border-emerald-500/30'
                  : activeStep.status === 'HELD_BY_POLICY'
                  ? 'bg-rose-950 text-rose-400 border border-rose-500/30'
                  : 'bg-slate-800 text-slate-400'
              }`}>
                {activeStep.status}
              </span>
            </div>

            <div className="text-slate-300 text-xs leading-relaxed">
              {activeStep.desc}
            </div>

            <div className="pt-2 border-t border-slate-800/60 space-y-1.5 text-[11px]">
              <div>• Subsystem / Rail: <span className="text-indigo-300 font-semibold">{activeStep.rail}</span></div>
              <div>• Execution Time: <span className="text-cyan-300 font-semibold">{activeStep.durationMs}</span></div>
              <div>• Aggregate Key: <span className="text-slate-400">{aggregateId}</span></div>
            </div>
          </div>

          {/* Right: Event Store JSON Payload */}
          <div className="bg-slate-950 border border-slate-800 rounded-xl p-4 space-y-2">
            <div className="flex items-center justify-between text-slate-400 text-[11px] border-b border-slate-800 pb-1.5">
              <span className="flex items-center space-x-1.5 text-indigo-300">
                <FileCode className="w-3.5 h-3.5" />
                <span>Event Store JSON Payload:</span>
              </span>
              <span className="text-[10px] text-slate-500 font-mono">Immutable Append Log</span>
            </div>
            <pre className="p-2.5 bg-slate-900/90 rounded-lg text-emerald-400 text-[11px] overflow-x-auto max-h-48 border border-slate-800">
              {JSON.stringify(activeStep.payload, null, 2)}
            </pre>
          </div>
        </div>

        {/* Modal Footer */}
        <div className="flex items-center justify-between pt-2 border-t border-slate-800 text-xs font-mono text-slate-400">
          <div className="flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span>Deterministic Saga Orchestration Active (Compensating Rollback Armed)</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 transition-colors"
          >
            Close Timeline
          </button>
        </div>
      </div>
    </div>
  );
}
