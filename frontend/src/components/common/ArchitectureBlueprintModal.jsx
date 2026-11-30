import React, { useState } from 'react';
import { Network, Play, CheckCircle2, RefreshCw, X, ArrowRight, Database, Server, Shield, Cpu, Layers } from 'lucide-react';

const FLOW_STEPS = [
  { id: 1, title: 'Client Ingress & Gateway', desc: 'Mobile / API client dispatches POST /api/v1/payments with X-Idempotency-Key and X-Trace-Id headers via Spring Cloud Gateway.' },
  { id: 2, title: 'Redis Atomic Idempotency Check', desc: 'Redis SETNX checks idempotency key with 120s lease. If duplicate, returns cached payload in 2.1ms.' },
  { id: 3, title: 'Redisson Fair Mutex Contention', desc: 'Acquires fair distributed lock on wallet:lock:accountId (FIFO queue, lexicographical ordering, 3s timeout).' },
  { id: 4, title: 'ACID Transaction & Transactional Outbox', desc: 'PostgreSQL commits payment order and stores OutboxEvent in the same atomic database transaction.' },
  { id: 5, title: 'Apache Kafka KRaft Event Dispatch', desc: 'Scheduled OutboxPublisherWorker polls pending records and dispatches to topic payment-events across 3 partitions.' },
  { id: 6, title: 'Notification & SHA-256 PDF Generation', desc: 'NotificationService consumes event, verifies DLT safety, and renders OpenPDF receipt with immutable SHA-256 digital stamp.' }
];

export default function ArchitectureBlueprintModal({ isOpen, onClose }) {
  const [activeStep, setActiveStep] = useState(0);
  const [isSimulating, setIsSimulating] = useState(false);

  if (!isOpen) return null;

  const handleSimulateFlow = async () => {
    setIsSimulating(true);
    for (let i = 0; i < FLOW_STEPS.length; i++) {
      setActiveStep(i);
      await new Promise(r => setTimeout(r, 600));
    }
    setIsSimulating(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-md animate-fade-in">
      <div className="bg-slate-900 border border-slate-700/80 rounded-2xl max-w-4xl w-full p-6 space-y-6 shadow-2xl relative max-h-[90vh] overflow-y-auto font-sans">
        {/* Top Accent */}
        <div className="h-1 bg-gradient-to-r from-indigo-500 via-emerald-500 to-indigo-500 absolute top-0 left-0 right-0 rounded-t-2xl" />

        {/* Modal Header */}
        <div className="flex items-center justify-between border-b border-slate-800 pb-4">
          <div className="flex items-center space-x-3">
            <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
              <Network className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-white tracking-tight">
                PayPulse Distributed Architecture & Packet Traversal Blueprint
              </h3>
              <p className="text-xs text-slate-400 font-mono">
                End-to-End Cloud-Native Pipeline from Gateway Ingress to Cryptographic Settlement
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

        {/* Action Controls */}
        <div className="flex items-center justify-between bg-slate-950/60 p-3 rounded-xl border border-slate-800 font-mono text-xs">
          <span className="text-slate-300">Live Trace Packet Simulator:</span>
          <button
            onClick={handleSimulateFlow}
            disabled={isSimulating}
            className="flex items-center space-x-1.5 px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl transition-all shadow-md shadow-indigo-600/20 disabled:opacity-50 font-semibold"
          >
            {isSimulating ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5 fill-current" />}
            <span>Animate End-to-End Data Flow</span>
          </button>
        </div>

        {/* Interactive Architecture Flow Diagram */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          {FLOW_STEPS.map((step, idx) => {
            const isCurrent = activeStep === idx;
            const isDone = activeStep > idx;

            return (
              <div
                key={step.id}
                onClick={() => setActiveStep(idx)}
                className={`p-4 rounded-xl border transition-all cursor-pointer space-y-2 relative overflow-hidden ${
                  isCurrent
                    ? 'bg-indigo-950/40 border-indigo-500 shadow-lg shadow-indigo-500/10'
                    : isDone
                    ? 'bg-slate-950/80 border-slate-800'
                    : 'bg-slate-950/40 border-slate-800/60 opacity-60'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-slate-900 border border-slate-800 text-indigo-300 font-bold">
                    STEP 0{step.id}
                  </span>
                  {isDone ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  ) : isCurrent ? (
                    <span className="w-2.5 h-2.5 rounded-full bg-indigo-400 animate-ping" />
                  ) : null}
                </div>

                <h4 className="text-xs font-bold text-white tracking-tight">{step.title}</h4>
                <p className="text-[11px] text-slate-400 leading-relaxed font-sans">{step.desc}</p>
              </div>
            );
          })}
        </div>

        {/* Architectural Principles Callout */}
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 text-xs font-mono text-slate-400 space-y-2">
          <span className="text-white font-bold block uppercase text-[11px]">Key Architectural Invariants:</span>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2 text-[11px]">
            <div>• <strong className="text-slate-200">Transactional Outbox:</strong> Eliminates dual-write race condition between DB and Kafka.</div>
            <div>• <strong className="text-slate-200">Redlock Fair Mutex:</strong> Deterministic FIFO lock prevents double-spending under high concurrency.</div>
            <div>• <strong className="text-slate-200">Resilience4j Circuit Breaker:</strong> Fails fast on clearing bank latency &gt; 500ms.</div>
            <div>• <strong className="text-slate-200">Double-Entry Ledger:</strong> Guarantees Σ(Debits) - Σ(Credits) ≡ 0.00 across all accounts.</div>
          </div>
        </div>

        {/* Footer */}
        <div className="flex justify-end">
          <button
            onClick={onClose}
            className="px-5 py-2 bg-slate-800 hover:bg-slate-700 text-white rounded-xl text-xs font-semibold transition-colors"
          >
            Close Blueprint
          </button>
        </div>
      </div>
    </div>
  );
}
