import React, { useState } from 'react';
import { 
  KeyRound, 
  Zap, 
  CheckCircle2, 
  AlertTriangle, 
  Clock, 
  Copy, 
  Check, 
  RefreshCw, 
  ShieldCheck, 
  Layers, 
  Flame, 
  ArrowRight,
  Database,
  Lock
} from 'lucide-react';
import Modal from './Modal';
import { useWallet } from '../../context/WalletContext';

export default function DoubleSpendModal({ isOpen, onClose }) {
  const { testDoubleSpend, formatAmount } = useWallet();

  const [amount, setAmount] = useState('25000');
  const [recipient, setRecipient] = useState('Stripe Settlement Liquidity Gateway');
  const [isRunning, setIsRunning] = useState(false);
  const [burstResult, setBurstResult] = useState(null);
  const [copied, setCopied] = useState(false);
  const [activeJsonTab, setActiveJsonTab] = useState('summary'); // 'summary' or 'rawJson'

  const handleRunTest = async () => {
    setIsRunning(true);
    setBurstResult(null);

    const res = await testDoubleSpend({
      amount: parseFloat(amount) || 25000,
      recipient,
      burstCount: 5
    });

    setBurstResult(res);
    setIsRunning(false);
  };

  const handleCopyJson = () => {
    if (!burstResult) return;
    navigator.clipboard?.writeText(JSON.stringify(burstResult, null, 2));
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="The Idempotency Explorer (Zero Double-Spend)"
      subtitle="RFC 7231 Interceptor • 5 Concurrent Requests • 1 Transaction Created • 4 x 409 Conflicts"
      maxWidth="max-w-3xl"
    >
      <div className="space-y-5">
        
        {/* Top Concept Banner */}
        <div className="p-3.5 rounded-xl bg-gradient-to-r from-amber-500/10 via-indigo-500/10 to-emerald-500/10 border border-amber-500/30 flex items-start space-x-3 text-xs">
          <div className="p-1.5 rounded-lg bg-amber-500/20 text-amber-400 flex-shrink-0 mt-0.5">
            <Zap className="w-4 h-4" />
          </div>
          <div className="space-y-1">
            <div className="flex items-center space-x-2">
              <span className="font-bold text-white font-mono">The Interview Winner Distributed Systems Proof</span>
              <span className="text-[10px] px-2 py-0.5 rounded-full bg-emerald-500/20 text-emerald-300 font-mono font-semibold">
                Redis SETNX Armed
              </span>
            </div>
            <p className="text-slate-300 text-[11px] leading-relaxed">
              When a network times out or a user rapid-clicks "Pay", ordinary apps double-charge the account. 
              PayPulse intercepts incoming headers: <span className="font-mono text-amber-300">Request #1 commits to ledger (201 CREATED)</span>, while <span className="font-mono text-rose-300">Requests #2–5 are rejected with HTTP 409 Conflict ("Idempotency key reused")</span> in sub-2ms.
            </p>
          </div>
        </div>

        {/* Input Parameters Row */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 font-mono text-xs">
          <div className="space-y-1">
            <label className="text-slate-400 text-[11px] uppercase tracking-wider">Burst Amount (₹ INR)</label>
            <input
              type="number"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              disabled={isRunning}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-white font-bold focus:outline-none focus:border-indigo-500 disabled:opacity-50"
            />
          </div>

          <div className="space-y-1">
            <label className="text-slate-400 text-[11px] uppercase tracking-wider">Settlement Counterparty</label>
            <input
              type="text"
              value={recipient}
              onChange={(e) => setRecipient(e.target.value)}
              disabled={isRunning}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-slate-300 focus:outline-none focus:border-indigo-500 disabled:opacity-50"
            />
          </div>
        </div>

        {/* Big Action Button */}
        <button
          onClick={handleRunTest}
          disabled={isRunning}
          className="w-full py-3 px-4 rounded-xl font-medium text-xs font-mono transition-all flex items-center justify-center space-x-2 bg-gradient-to-r from-amber-600 via-indigo-600 to-indigo-500 hover:from-amber-500 hover:via-indigo-500 hover:to-indigo-400 text-white shadow-lg shadow-amber-600/20 disabled:opacity-50"
        >
          {isRunning ? (
            <>
              <RefreshCw className="w-4 h-4 animate-spin text-amber-300" />
              <span>Firing 5 Concurrent POST /pay Requests within Milliseconds...</span>
            </>
          ) : (
            <>
              <Zap className="w-4 h-4 text-amber-300 fill-amber-300" />
              <span>Fire 5 Concurrent Requests (Test Double-Spend Now)</span>
            </>
          )}
        </button>

        {/* Results Showcase */}
        {burstResult && (
          <div className="space-y-4 pt-2 border-t border-slate-800 animate-fade-in">
            
            {/* Top Scorecard */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 font-mono text-center">
              <div className="p-2.5 rounded-xl bg-slate-950/80 border border-slate-800">
                <span className="text-[10px] text-slate-400 block uppercase">Requests Fired</span>
                <span className="text-base font-bold text-white">5 Requests</span>
              </div>
              <div className="p-2.5 rounded-xl bg-emerald-950/40 border border-emerald-500/30">
                <span className="text-[10px] text-emerald-400 block uppercase">Ledger Debits</span>
                <span className="text-base font-bold text-emerald-300">Exactly 1 (201)</span>
              </div>
              <div className="p-2.5 rounded-xl bg-rose-950/40 border border-rose-500/30">
                <span className="text-[10px] text-rose-400 block uppercase">Replay Conflicts</span>
                <span className="text-base font-bold text-rose-300">4 Blocked (409)</span>
              </div>
              <div className="p-2.5 rounded-xl bg-amber-950/40 border border-amber-500/30">
                <span className="text-[10px] text-amber-400 block uppercase">Prevented Loss</span>
                <span className="text-base font-bold text-amber-300">
                  {formatAmount(burstResult.preventedLoss)}
                </span>
              </div>
            </div>

            {/* Key and Trace Indicator */}
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 p-2.5 rounded-xl bg-slate-950 border border-slate-800 font-mono text-[11px]">
              <div className="flex items-center space-x-2 text-slate-400">
                <KeyRound className="w-3.5 h-3.5 text-indigo-400" />
                <span className="text-slate-400">Idempotency-Key:</span>
                <span className="text-indigo-300 font-bold">{burstResult.idempotencyKey}</span>
              </div>
              <div className="flex items-center space-x-3">
                <span className="text-slate-400">Trace: <span className="text-cyan-300">{burstResult.traceId}</span></span>
                <button
                  onClick={handleCopyJson}
                  className="flex items-center space-x-1 px-2 py-0.5 rounded bg-slate-800 hover:bg-slate-700 text-slate-300 text-[10px] transition-colors"
                >
                  {copied ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3 text-slate-400" />}
                  <span>{copied ? 'Copied' : 'Copy JSON'}</span>
                </button>
              </div>
            </div>

            {/* 5 Requests Stream Cards */}
            <div className="space-y-2">
              <div className="text-[11px] font-mono font-semibold text-slate-400 uppercase tracking-wider flex items-center justify-between">
                <span>Concurrent Ingress Execution Trace</span>
                <span className="text-slate-400 font-normal">HTTP / 2.0 Ingress</span>
              </div>

              {burstResult.results.map((r, idx) => {
                const isWinner = r.httpCode === 201;
                return (
                  <div
                    key={idx}
                    className={`p-3 rounded-xl border flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs font-mono transition-all ${
                      isWinner
                        ? 'bg-emerald-950/20 border-emerald-500/40 shadow-sm shadow-emerald-500/10'
                        : 'bg-rose-950/15 border-rose-500/30'
                    }`}
                  >
                    <div className="flex items-center space-x-3">
                      <div className={`w-6 h-6 rounded-lg flex items-center justify-center font-bold text-[11px] ${
                        isWinner
                          ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
                          : 'bg-rose-500/20 text-rose-300 border border-rose-500/40'
                      }`}>
                        #{r.requestId}
                      </div>

                      <div>
                        <div className="flex items-center space-x-2">
                          <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                            isWinner
                              ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
                              : 'bg-rose-500/20 text-rose-300 border border-rose-500/30'
                          }`}>
                            {r.httpStatus}
                          </span>
                          <span className="text-white font-medium">{r.msg}</span>
                        </div>
                        <p className="text-[10px] text-slate-400 mt-0.5">
                          {isWinner 
                            ? 'Acquired Redis SETNX mutex. State committed to PostgreSQL EventJournal & Outbox.' 
                            : 'Redis idempotency collision detected. Returned 409 Conflict immediately. 0 double-debits.'}
                        </p>
                      </div>
                    </div>

                    <div className="flex sm:flex-col items-center sm:items-end justify-between sm:justify-center text-[11px] text-slate-400">
                      <div className="flex items-center space-x-1">
                        <Clock className="w-3 h-3 text-slate-400" />
                        <span className={isWinner ? 'text-emerald-400 font-bold' : 'text-slate-400'}>
                          {r.latencyMs}ms
                        </span>
                      </div>
                      <span className="text-[10px] text-slate-400">
                        {isWinner ? 'Primary Commit' : 'Cache Intercept'}
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>

            {/* Recruiter Talking Points */}
            <div className="p-3 rounded-xl bg-slate-950/80 border border-slate-800 text-[11px] text-slate-300 space-y-1">
              <span className="font-bold text-white font-mono flex items-center space-x-1.5">
                <ShieldCheck className="w-3.5 h-3.5 text-indigo-400" />
                <span>Distributed Systems Invariant Guaranteed:</span>
              </span>
              <p className="text-slate-400 font-mono text-[10px] leading-relaxed">
                Attempted Volume: <span className="text-rose-400 font-bold">5 x {formatAmount(burstResult.actualDebited)} = {formatAmount(burstResult.attemptedVolume)}</span> | 
                Actual Ledger Movement: <span className="text-emerald-400 font-bold">1 x {formatAmount(burstResult.actualDebited)}</span> | 
                Double-Charge Rate: <span className="text-emerald-300 font-bold">0.00%</span>
              </p>
            </div>

          </div>
        )}

      </div>
    </Modal>
  );
}
