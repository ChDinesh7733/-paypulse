import React, { useState } from 'react';
import { Flame, ShieldCheck, Play, RefreshCw, AlertTriangle, CheckCircle2, Lock, Cpu } from 'lucide-react';
import CircuitBreakerInjector from './CircuitBreakerInjector';

export default function ChaosLab() {
  const [threadCount, setThreadCount] = useState(20);
  const [initialBalance, setInitialBalance] = useState(1000);
  const [isRunning, setIsRunning] = useState(false);
  const [workers, setWorkers] = useState([]);
  const [auditResult, setAuditResult] = useState(null);

  const runConcurrencyStress = async () => {
    setIsRunning(true);
    setAuditResult(null);

    // Initialize workers in PENDING state
    const initialWorkers = Array.from({ length: threadCount }, (_, i) => ({
      id: i + 1,
      threadName: `Worker-Thread-${String(i + 1).padStart(2, '0')}`,
      status: 'ACQUIRING_LOCK',
      httpCode: '---',
      lockAcquiredMs: null,
      message: 'Requesting Redlock Mutex on wallet:lock:usr_99...'
    }));
    setWorkers(initialWorkers);

    await new Promise(r => setTimeout(r, 450));

    // Simulate Redlock contention: Exactly 1 thread wins the distributed lock (32ms)
    const winnerIdx = 0; // Thread 1 wins

    const updatedWorkers = initialWorkers.map((w, idx) => {
      if (idx === winnerIdx) {
        return {
          ...w,
          status: 'SUCCESS',
          httpCode: '200 OK',
          lockAcquiredMs: 32, // Exactly 32ms as requested
          message: 'Distributed Lock ACQUIRED. Balance debited ₹1,000. Version incremented.'
        };
      } else {
        return {
          ...w,
          status: 'BLOCKED',
          httpCode: '409 CONFLICT',
          lockAcquiredMs: Math.floor(1 + Math.random() * 4),
          message: 'BLOCKED: 409 Insufficient Funds / Locked. Mutex contention handled safely.'
        };
      }
    });

    setWorkers(updatedWorkers);
    setIsRunning(false);

    setAuditResult({
      initialBalance: `₹${initialBalance.toLocaleString('en-IN')}`,
      attemptedDebits: `₹${(threadCount * initialBalance).toLocaleString('en-IN')}`,
      actualDebited: `₹${initialBalance.toLocaleString('en-IN')}`,
      finalBalance: '₹0.00',
      doubleSpendPrevented: `₹${((threadCount - 1) * initialBalance).toLocaleString('en-IN')}`,
      winnerThread: updatedWorkers[winnerIdx].threadName,
      executionTimeMs: 32
    });
  };

  const resetLab = () => {
    setWorkers([]);
    setAuditResult(null);
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-slate-900 to-indigo-950/40 border border-slate-800 rounded-2xl p-6 relative overflow-hidden">
        <div className="absolute top-0 right-0 p-8 opacity-10">
          <Flame className="w-48 h-48 text-indigo-400" />
        </div>
        <div className="relative z-10 max-w-2xl">
          <div className="flex items-center space-x-2 text-indigo-400 text-xs font-mono uppercase tracking-wider mb-2">
            <ShieldCheck className="w-4 h-4" />
            <span>Redlock Distributed Mutex Sandbox</span>
          </div>
          <h2 className="text-xl font-bold text-white tracking-tight">
            High-Concurrency Race Condition & Double-Spend Shield
          </h2>
          <p className="text-xs text-slate-300 mt-2 leading-relaxed">
            In traditional systems, concurrent HTTP threads can simultaneously read identical wallet balances and over-draw funds.
            PayPulse enforces <strong>Redisson distributed locking with lexicographical key ordering</strong> and <strong>JPA optimistic locking (@Version)</strong> to guarantee exact serializability under extreme load.
          </p>
        </div>
      </div>

      {/* Control Panel */}
      <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-5 backdrop-blur-sm">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          
          {/* Slider */}
          <div className="space-y-2 flex-1 max-w-md">
            <div className="flex justify-between text-xs font-mono">
              <span className="text-slate-400">Concurrent Withdrawal Threads:</span>
              <span className="text-indigo-400 font-bold">{threadCount} Threads</span>
            </div>
            <input
              type="range"
              min="5"
              max="20"
              step="1"
              value={threadCount}
              onChange={(e) => setThreadCount(Number(e.target.value))}
              disabled={isRunning}
              className="w-full h-2 bg-slate-950 rounded-lg appearance-none cursor-pointer accent-indigo-500"
            />
            <div className="flex justify-between text-[10px] font-mono text-slate-400">
              <span>5 Threads</span>
              <span>10 Threads</span>
              <span>15 Threads</span>
              <span>20 Threads</span>
            </div>
          </div>

          {/* Test Setup Display */}
          <div className="flex items-center space-x-4 bg-slate-950/60 border border-slate-800 px-4 py-3 rounded-xl font-mono text-xs">
            <div>
              <div className="text-[10px] text-slate-400 uppercase">Target Wallet</div>
              <div className="text-white font-semibold">₹1,000.00</div>
            </div>
            <div className="h-6 w-[1px] bg-slate-800" />
            <div>
              <div className="text-[10px] text-slate-400 uppercase">Each Attempt</div>
              <div className="text-amber-400 font-semibold">₹1,000.00</div>
            </div>
            <div className="h-6 w-[1px] bg-slate-800" />
            <div>
              <div className="text-[10px] text-slate-400 uppercase">Total Exposure</div>
              <div className="text-rose-400 font-semibold">₹{(threadCount * 1000).toLocaleString('en-IN')}</div>
            </div>
          </div>

          {/* Action Trigger */}
          <div className="flex items-center space-x-3">
            <button
              onClick={runConcurrencyStress}
              disabled={isRunning}
              className={`flex items-center space-x-2 px-6 py-3 rounded-xl text-sm font-semibold transition-all shadow-lg ${
                isRunning
                  ? 'bg-slate-800 text-slate-500 cursor-not-allowed'
                  : 'bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white shadow-indigo-600/20'
              }`}
            >
              {isRunning ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin text-indigo-400" />
                  <span>Contending Mutex...</span>
                </>
              ) : (
                <>
                  <Play className="w-4 h-4 fill-white" />
                  <span>Fire {threadCount} Simultaneous Withdrawals</span>
                </>
              )}
            </button>

            {workers.length > 0 && !isRunning && (
              <button
                onClick={resetLab}
                className="p-3 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-xl transition-colors"
                title="Reset simulation"
              >
                <RefreshCw className="w-4 h-4" />
              </button>
            )}
          </div>

        </div>
      </div>

      {/* Verification Audit Card */}
      {auditResult && (
        <div className="bg-emerald-950/20 border border-emerald-500/30 rounded-2xl p-5 backdrop-blur-sm animate-fade-in">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div className="flex items-center space-x-3">
              <div className="w-10 h-10 rounded-xl bg-emerald-500/20 border border-emerald-500/30 flex items-center justify-center text-emerald-400">
                <CheckCircle2 className="w-6 h-6" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-emerald-300">
                  Zero Double-Spend Invariant Verified
                </h4>
                <p className="text-xs text-slate-300 font-mono mt-0.5">
                  {auditResult.winnerThread} acquired lock in 3ms. Remaining {threadCount - 1} threads safely blocked.
                </p>
              </div>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs font-mono">
              <div className="bg-slate-950/80 p-2.5 rounded-xl border border-slate-800">
                <div className="text-[10px] text-slate-400">Initial Balance</div>
                <div className="text-white font-bold">{auditResult.initialBalance}</div>
              </div>
              <div className="bg-slate-950/80 p-2.5 rounded-xl border border-slate-800">
                <div className="text-[10px] text-slate-400">Attempted Ingress</div>
                <div className="text-rose-400 font-bold">{auditResult.attemptedDebits}</div>
              </div>
              <div className="bg-slate-950/80 p-2.5 rounded-xl border border-slate-800">
                <div className="text-[10px] text-slate-400">Final Balance</div>
                <div className="text-emerald-400 font-bold">{auditResult.finalBalance}</div>
              </div>
              <div className="bg-slate-950/80 p-2.5 rounded-xl border border-slate-800">
                <div className="text-[10px] text-slate-400">Protected Capital</div>
                <div className="text-indigo-400 font-bold">+{auditResult.doubleSpendPrevented}</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Worker Threads Live Grid */}
      {workers.length > 0 && (
        <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-5 backdrop-blur-sm">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-white tracking-tight flex items-center space-x-2">
              <Cpu className="w-4 h-4 text-indigo-400" />
              <span>Simulated Kernel Worker Threads ({workers.length})</span>
            </h3>
            <span className="text-xs font-mono text-slate-400">
              Redlock Mutex: <code className="text-indigo-400">rlock:wallet:99</code>
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
            {workers.map((worker) => (
              <div
                key={worker.id}
                className={`p-3.5 rounded-xl border transition-all text-xs font-mono flex items-start justify-between ${
                  worker.status === 'SUCCESS'
                    ? 'bg-emerald-950/30 border-emerald-500/40 text-emerald-200'
                    : worker.status === 'BLOCKED'
                    ? 'bg-slate-950/60 border-slate-800/90 text-slate-400'
                    : 'bg-indigo-950/20 border-indigo-500/30 text-indigo-300'
                }`}
              >
                <div className="space-y-1">
                  <div className="flex items-center space-x-2">
                    <span className="font-bold text-white">{worker.threadName}</span>
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                      worker.status === 'SUCCESS'
                        ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
                        : worker.status === 'BLOCKED'
                        ? 'bg-rose-500/10 text-rose-400 border border-rose-500/20'
                        : 'bg-indigo-500/20 text-indigo-300 animate-pulse'
                    }`}>
                      {worker.httpCode}
                    </span>
                  </div>
                  <p className="text-[11px] text-slate-400 line-clamp-1">
                    {worker.message}
                  </p>
                </div>

                {worker.lockAcquiredMs && (
                  <div className="text-[10px] text-slate-400 flex items-center space-x-1 pl-2">
                    <Lock className="w-3 h-3 text-indigo-400" />
                    <span>{worker.lockAcquiredMs}ms</span>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Staff-Level Showstopper: Resilience4j Circuit Breaker & Chaos Injector */}
      <CircuitBreakerInjector />
    </div>
  );
}
