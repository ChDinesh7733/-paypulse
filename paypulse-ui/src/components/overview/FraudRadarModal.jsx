import React, { useState } from 'react';
import Modal from '../common/Modal';
import { ShieldAlert, ShieldCheck, Zap, Activity, AlertTriangle, CheckCircle2, RotateCw } from 'lucide-react';

export default function FraudRadarModal({ isOpen, onClose, transaction }) {
  const [simulateHighRisk, setSimulateHighRisk] = useState(false);

  if (!transaction) return null;

  const baseScore = simulateHighRisk ? 84 : 18;
  const isHighRisk = baseScore >= 75;

  const factors = simulateHighRisk ? [
    { label: 'Amount Deviation', score: 45, max: 50, detail: '₹2,50,000 exceeds 99th percentile user baseline', risk: 'high' },
    { label: 'Velocity Burst', score: 40, max: 40, detail: '6 transactions within 120-second sliding window', risk: 'high' },
    { label: 'Temporal Anomaly', score: 20, max: 20, detail: 'Nocturnal origination during 02:40 AM UTC window', risk: 'high' },
    { label: 'Counterparty Variance', score: 15, max: 20, detail: 'First-time interaction with offshore clearing node', risk: 'moderate' },
  ] : [
    { label: 'Amount Deviation', score: 8, max: 50, detail: 'Within typical operational limits (< ₹50,000)', risk: 'low' },
    { label: 'Velocity Burst', score: 4, max: 40, detail: '1 transaction in last 10 minutes (Normal)', risk: 'low' },
    { label: 'Temporal Anomaly', score: 2, max: 20, detail: 'Standard market trading hours', risk: 'low' },
    { label: 'Counterparty Variance', score: 4, max: 20, detail: 'Established institutional counterparty node', risk: 'low' },
  ];

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="AI Fraud & Anomaly Risk Radar"
      subtitle="Real-Time Heuristic Scoring Engine (0-100 Vector Analysis)"
      maxWidth="max-w-lg"
    >
      <div className="space-y-5">
        {/* Top Score Hero Card */}
        <div className={`p-4 rounded-xl border flex items-center justify-between transition-colors ${
          isHighRisk 
            ? 'bg-rose-950/30 border-rose-500/40' 
            : 'bg-emerald-950/20 border-emerald-500/30'
        }`}>
          <div className="flex items-center space-x-3.5">
            <div className={`w-12 h-12 rounded-xl flex items-center justify-center ${
              isHighRisk ? 'bg-rose-500/20 text-rose-400' : 'bg-emerald-500/20 text-emerald-400'
            }`}>
              {isHighRisk ? <ShieldAlert className="w-6 h-6 animate-pulse" /> : <ShieldCheck className="w-6 h-6" />}
            </div>
            <div>
              <div className="text-[10px] font-mono uppercase text-slate-400">Composite Risk Score</div>
              <div className="flex items-baseline space-x-2">
                <span className={`text-2xl font-bold font-mono ${isHighRisk ? 'text-rose-400' : 'text-emerald-400'}`}>
                  {baseScore}
                </span>
                <span className="text-xs text-slate-400 font-mono">/ 100</span>
              </div>
            </div>
          </div>

          <div className="text-right">
            <span className={`px-2.5 py-1 rounded-full text-xs font-mono font-bold ${
              isHighRisk 
                ? 'bg-rose-500/20 text-rose-300 border border-rose-500/30' 
                : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
            }`}>
              {isHighRisk ? 'FLAGGED FOR 2FA' : 'AUTO-APPROVED'}
            </span>
            <div className="text-[10px] text-slate-400 font-mono mt-1">Latency: 1.4ms</div>
          </div>
        </div>

        {/* Multi-Dimensional Factor Bars */}
        <div className="space-y-3 font-mono text-xs">
          <div className="text-[11px] uppercase tracking-wider text-slate-400 font-semibold">
            Heuristic Risk Breakdown
          </div>

          {factors.map((f, idx) => (
            <div key={idx} className="bg-slate-950/70 p-3 rounded-xl border border-slate-800/80 space-y-1.5">
              <div className="flex justify-between items-center text-[11px]">
                <span className="text-white font-medium">{f.label}</span>
                <span className={`font-bold ${
                  f.risk === 'high' ? 'text-rose-400' :
                  f.risk === 'moderate' ? 'text-amber-400' : 'text-emerald-400'
                }`}>
                  +{f.score} pts
                </span>
              </div>

              {/* Progress Bar */}
              <div className="w-full bg-slate-900 h-1.5 rounded-full overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-500 ${
                    f.risk === 'high' ? 'bg-rose-500' :
                    f.risk === 'moderate' ? 'bg-amber-500' : 'bg-emerald-500'
                  }`}
                  style={{ width: `${(f.score / f.max) * 100}%` }}
                />
              </div>

              <p className="text-[10px] text-slate-400 font-sans">{f.detail}</p>
            </div>
          ))}
        </div>

        {/* Simulation Toggle Controls */}
        <div className="pt-2 border-t border-slate-800 flex items-center justify-between">
          <button
            onClick={() => setSimulateHighRisk(prev => !prev)}
            className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-lg text-xs font-mono transition-colors ${
              simulateHighRisk
                ? 'bg-rose-500/20 text-rose-300 border border-rose-500/30 hover:bg-rose-500/30'
                : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
            }`}
          >
            <RotateCw className="w-3.5 h-3.5" />
            <span>{simulateHighRisk ? 'Reset to Clean Baseline' : 'Simulate High-Risk Attack (>75)'}</span>
          </button>

          <span className="text-[10px] font-mono text-slate-400">
            Rule Engine: v1.4
          </span>
        </div>
      </div>
    </Modal>
  );
}
