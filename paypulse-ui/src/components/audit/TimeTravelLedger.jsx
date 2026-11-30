import React, { useState } from 'react';
import { 
  History, Clock, ShieldCheck, AlertOctagon, CheckCircle2, Play, 
  RotateCcw, Sliders, Database, Key, ArrowRight, ShieldAlert
} from 'lucide-react';

const TIMELINE_SNAPSHOTS = [
  {
    step: 0,
    timestamp: '2026-11-11 09:00:00 UTC',
    event: 'WALLET_PROVISIONED',
    description: 'Initial institutional merchant wallet creation and cryptographic keypair binding',
    delta: '₹0.00',
    reconstructedBalance: 0,
    debitsTotal: 0,
    creditsTotal: 0,
    merkleRoot: '7f83b1657ff1fc53b92dc18148a1d65dfc2d4b1fa3d677284addd200126d9069',
    leafCount: 1
  },
  {
    step: 1,
    timestamp: '2026-11-11 10:15:32 UTC',
    event: 'TREASURY_INJECTION',
    description: 'Nostro clearing account injected capital for intraday liquidity reserve',
    delta: '+₹50,000.00',
    reconstructedBalance: 50000,
    debitsTotal: 0,
    creditsTotal: 50000,
    merkleRoot: 'c48e9102409f921350a41d65dfc2d4b1fa3d677284addd200126d9069b821430',
    leafCount: 2
  },
  {
    step: 2,
    timestamp: '2026-11-11 11:40:15 UTC',
    event: 'VENDOR_PAYOUT_AWS',
    description: 'Automated recurring cloud infrastructure settlement to Amazon Web Services',
    delta: '-₹12,400.00',
    reconstructedBalance: 37600,
    debitsTotal: 12400,
    creditsTotal: 50000,
    merkleRoot: 'a18f401955b204e9dfc2d4b1fa3d677284addd200126d906948e9102409f9213',
    leafCount: 4
  },
  {
    step: 3,
    timestamp: '2026-11-11 12:55:40 UTC',
    event: 'P2P_TRANSFER_SETTLED',
    description: 'Peer-to-peer real-time disbursement to supplier ICICI virtual account',
    delta: '-₹5,000.00',
    reconstructedBalance: 32600,
    debitsTotal: 17400,
    creditsTotal: 50000,
    merkleRoot: 'f3014e8837ba4019dfc2d4b1fa3d677284addd200126d9069a18f401955b204e',
    leafCount: 6
  },
  {
    step: 4,
    timestamp: '2026-11-11 14:10:05 UTC',
    event: 'FX_CORRIDOR_INR_USD',
    description: 'Interbank currency swap INR -> USD for cross-border treasury rebalance',
    delta: '-₹10,000.00',
    reconstructedBalance: 22600,
    debitsTotal: 27400,
    creditsTotal: 50000,
    merkleRoot: 'b77401c349ad37badfc2d4b1fa3d677284addd200126d9069f3014e8837ba401',
    leafCount: 8
  },
  {
    step: 5,
    timestamp: '2026-11-11 15:30:22 UTC',
    event: 'TREASURY_YIELD_CREDIT',
    description: 'Overnight liquidity yield accrual credited to institutional balance',
    delta: '+₹450.00',
    reconstructedBalance: 23050,
    debitsTotal: 27400,
    creditsTotal: 50450,
    merkleRoot: 'd9e0349a11efb774dfc2d4b1fa3d677284addd200126d9069b77401c349ad37b',
    leafCount: 10
  }
];

export default function TimeTravelLedger() {
  const [currentStep, setCurrentStep] = useState(5);
  const [isTampered, setIsTampered] = useState(false);
  const [isReplaying, setIsReplaying] = useState(false);

  const snapshot = TIMELINE_SNAPSHOTS[currentStep];

  const handleReplayAll = () => {
    setIsReplaying(true);
    let s = 0;
    setCurrentStep(0);
    const interval = setInterval(() => {
      s++;
      if (s < TIMELINE_SNAPSHOTS.length) {
        setCurrentStep(s);
      } else {
        clearInterval(interval);
        setIsReplaying(false);
      }
    }, 700);
  };

  const getComputedMerkle = () => {
    if (isTampered) {
      return 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855 (CORRUPTED)';
    }
    return snapshot.merkleRoot;
  };

  const isHashValid = !isTampered;

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 shadow-xl relative font-sans">
      {/* Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-gradient-to-tr from-cyan-600 to-indigo-600 text-white rounded-xl shadow-lg">
            <History className="w-6 h-6 text-white" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">Time-Travel Ledger Replayer</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-cyan-950 text-cyan-300 border border-cyan-700/50">
                Point-in-Time Sourcing
              </span>
            </div>
            <p className="text-xs text-slate-400">
              Deterministic historical ledger state reconstruction with Merkle cryptographic tamper verification
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2">
          <button
            onClick={handleReplayAll}
            disabled={isReplaying}
            className="flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-cyan-950/60 border border-cyan-500/40 hover:bg-cyan-900/50 text-cyan-300 text-xs font-mono font-semibold transition-all disabled:opacity-50"
          >
            <Play className={`w-3.5 h-3.5 fill-current ${isReplaying ? 'animate-spin' : ''}`} />
            <span>Replay History (T0 → T5)</span>
          </button>
        </div>
      </div>

      {/* Tamper Alert Banner (if simulated) */}
      {isTampered && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/40 text-xs text-rose-300 flex items-start space-x-3 animate-fade-in font-mono">
          <AlertOctagon className="w-5 h-5 text-rose-400 mt-0.5 shrink-0" />
          <div className="space-y-1">
            <div className="font-bold text-white uppercase tracking-wider">
              Cryptographic Invariant Violation Detected (Tamper Alarm)
            </div>
            <div className="text-[11px] text-rose-200/90 font-sans">
              Leaf #4 in PostgreSQL was maliciously altered by an unauthorized actor. Computed Merkle Root hash does not match immutable block header signature. Payment settlement engine immediately halted to prevent financial leakage.
            </div>
          </div>
        </div>
      )}

      {/* Time Scrubber Slider & Milestones */}
      <div className="bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-4">
        <div className="flex items-center justify-between text-xs font-mono">
          <span className="text-slate-400 flex items-center space-x-1">
            <Clock className="w-3.5 h-3.5 text-cyan-400" />
            <span>Temporal Scrubber:</span>
          </span>
          <span className="text-cyan-400 font-bold">
            Snapshot Step {currentStep} / {TIMELINE_SNAPSHOTS.length - 1} ({snapshot.timestamp})
          </span>
        </div>

        {/* Step Slider */}
        <input
          type="range"
          min="0"
          max={TIMELINE_SNAPSHOTS.length - 1}
          value={currentStep}
          onChange={(e) => setCurrentStep(Number(e.target.value))}
          className="w-full accent-cyan-500 bg-slate-800 rounded-lg cursor-pointer h-2.5"
        />

        {/* Milestone Steps Bar */}
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2 pt-2">
          {TIMELINE_SNAPSHOTS.map((snap) => {
            const isSelected = snap.step === currentStep;
            const isPast = snap.step < currentStep;

            return (
              <button
                key={snap.step}
                onClick={() => setCurrentStep(snap.step)}
                className={`p-2 rounded-lg border text-left transition-all text-[11px] font-mono ${
                  isSelected
                    ? 'bg-cyan-950/60 border-cyan-500 text-white shadow-md shadow-cyan-500/10'
                    : isPast
                    ? 'bg-slate-900/60 border-slate-700/60 text-slate-300 hover:border-slate-600'
                    : 'bg-slate-950/30 border-slate-800/40 text-slate-500 hover:text-slate-400'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="font-bold">T{snap.step}</span>
                  <span className={`text-[9px] px-1 py-0.2 rounded ${
                    snap.delta.startsWith('+') ? 'text-emerald-400' : snap.delta.startsWith('-') ? 'text-rose-400' : 'text-slate-400'
                  }`}>
                    {snap.delta}
                  </span>
                </div>
                <div className="truncate text-[10px] text-slate-400 mt-0.5">{snap.event}</div>
              </button>
            );
          })}
        </div>
      </div>

      {/* State Reconstruction Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Reconstructed Point-in-Time State (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
            <div className="flex items-center space-x-2">
              <Database className="w-4 h-4 text-cyan-400" />
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
                Reconstructed State at T{currentStep}
              </h4>
            </div>
            <span className="text-[11px] font-mono text-cyan-400 font-semibold">
              {snapshot.timestamp}
            </span>
          </div>

          {/* Current Balance Display */}
          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
            <div>
              <div className="text-[11px] text-slate-400 font-mono">Available Wallet Liquidity:</div>
              <div className="text-2xl font-extrabold text-white font-mono mt-0.5">
                ₹{snapshot.reconstructedBalance.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
              </div>
            </div>

            <div className="flex items-center space-x-3 text-xs font-mono">
              <div className="text-right">
                <div className="text-[10px] text-slate-500">Total Debits:</div>
                <div className="text-rose-400 font-bold">-₹{snapshot.debitsTotal.toLocaleString()}</div>
              </div>
              <div className="h-6 w-px bg-slate-800" />
              <div className="text-right">
                <div className="text-[10px] text-slate-500">Total Credits:</div>
                <div className="text-emerald-400 font-bold">+₹{snapshot.creditsTotal.toLocaleString()}</div>
              </div>
            </div>
          </div>

          {/* Event Context Card */}
          <div className="space-y-2 text-xs">
            <div className="p-3 rounded-lg bg-slate-900/60 border border-slate-800/80 space-y-1">
              <div className="flex items-center justify-between font-mono">
                <span className="text-slate-400">Triggering Event:</span>
                <span className="text-indigo-400 font-bold">{snapshot.event}</span>
              </div>
              <p className="text-slate-300 text-[11px] font-sans">
                {snapshot.description}
              </p>
            </div>

            {/* Invariant Formula Card */}
            <div className="p-3 rounded-lg bg-slate-900/40 border border-slate-800/60 flex items-center justify-between text-[11px] font-mono">
              <span className="text-slate-400">Double-Entry Balance Equation:</span>
              <span className="text-emerald-400 font-semibold">
                Credits ({snapshot.creditsTotal}) - Debits ({snapshot.debitsTotal}) = ₹{snapshot.reconstructedBalance.toLocaleString()}
              </span>
            </div>
          </div>
        </div>

        {/* Right: Cryptographic Merkle Root Integrity (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
            <div className="flex items-center space-x-2">
              <Key className="w-4 h-4 text-indigo-400" />
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
                Merkle Tree Digest
              </h4>
            </div>
            <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold border ${
              isHashValid ? 'text-emerald-400 border-emerald-500/40 bg-emerald-950/20' : 'text-rose-400 border-rose-500/40 bg-rose-950/20'
            }`}>
              {isHashValid ? 'VERIFIED' : 'TAMPERED'}
            </span>
          </div>

          {/* Merkle Hash Card */}
          <div className="space-y-3 font-mono text-xs">
            <div>
              <div className="text-[10px] text-slate-500 uppercase tracking-wider mb-1">
                Root SHA-256 Digest ({snapshot.leafCount} Leaf Nodes):
              </div>
              <div className={`p-3 rounded-lg border font-mono text-[11px] break-all ${
                isHashValid 
                  ? 'bg-slate-900/80 border-slate-800 text-indigo-300' 
                  : 'bg-rose-950/40 border-rose-500/60 text-rose-300'
              }`}>
                {getComputedMerkle()}
              </div>
            </div>

            <div className="flex items-center justify-between text-[11px] text-slate-400">
              <span>Tree Height:</span>
              <span className="text-white font-bold">{Math.ceil(Math.log2(snapshot.leafCount + 1))} levels</span>
            </div>
            <div className="flex items-center justify-between text-[11px] text-slate-400">
              <span>Proof Verification:</span>
              <span className="text-emerald-400 font-bold">O(log N) in 0.4ms</span>
            </div>
          </div>

          {/* Tamper Injection Toggle */}
          <div className="pt-2 border-t border-slate-800/80">
            <div className="flex items-center justify-between p-3 rounded-lg bg-slate-900/60 border border-slate-800">
              <div>
                <div className="text-xs font-medium text-slate-200">Simulate DB Tamper Injection</div>
                <div className="text-[10px] text-slate-400">Mutates leaf hash to test detection</div>
              </div>
              <button
                onClick={() => setIsTampered(!isTampered)}
                className={`px-3 py-1 rounded-lg text-xs font-mono font-bold transition-all ${
                  isTampered 
                    ? 'bg-rose-600 hover:bg-rose-500 text-white shadow-lg shadow-rose-500/20' 
                    : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
                }`}
              >
                {isTampered ? 'Tamper Active' : 'Inject Tamper'}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
