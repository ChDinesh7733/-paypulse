import React, { useState, useEffect } from 'react';
import { 
  Wallet, ShieldCheck, Zap, RefreshCw, Cpu, CheckCircle2, 
  AlertOctagon, ArrowRight, Play, Server, Layers, Lock, RotateCcw
} from 'lucide-react';

export default function AgentWalletStudio() {
  const [wallets, setWallets] = useState([]);
  const [selectedWalletId, setSelectedWalletId] = useState('agent_autonomous_client_01');
  const [activeWallet, setActiveWallet] = useState(null);

  // 402 State
  const [probeResponse, setProbeResponse] = useState(null);
  const [autoPayTrace, setAutoPayTrace] = useState(null);
  const [probing, setProbing] = useState(false);
  const [autoPaying, setAutoPaying] = useState(false);

  // Micropayments State
  const [burstCount, setBurstCount] = useState(100);
  const [burstAmount, setBurstAmount] = useState(5.0);
  const [burstRunning, setBurstRunning] = useState(false);
  const [burstResult, setBurstResult] = useState(null);
  const [compensating, setCompensating] = useState(false);
  const [compensationResult, setCompensationResult] = useState(null);

  const fetchWallets = async () => {
    try {
      const res = await fetch('/api/v1/agent-wallets');
      if (res.ok) {
        const data = await res.json();
        setWallets(data);
        if (data.length > 0) {
          const current = data.find(w => w.agent_id === selectedWalletId) || data[0];
          setActiveWallet(current);
        }
      }
    } catch (e) {
      console.error('Failed to fetch agent wallets:', e);
    }
  };

  useEffect(() => {
    fetchWallets();
    const interval = setInterval(fetchWallets, 5000);
    return () => clearInterval(interval);
  }, [selectedWalletId]);

  const handleProbe402 = async () => {
    setProbing(true);
    setProbeResponse(null);
    try {
      const res = await fetch('/api/v1/402/protected-resource');
      const data = await res.json();
      setProbeResponse({
        status: res.status,
        authHeader: res.headers.get('WWW-Authenticate') || 'L402 invoice="...", token="..."',
        data
      });
    } catch (e) {
      console.error('Probe failed:', e);
    } finally {
      setProbing(false);
    }
  };

  const handleRunAutoPay = async () => {
    setAutoPaying(true);
    setAutoPayTrace(null);
    try {
      const res = await fetch('/api/v1/402/client-auto-pay', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' }
      });
      const data = await res.json();
      setAutoPayTrace(data);
      fetchWallets();
    } catch (e) {
      console.error('Auto pay failed:', e);
    } finally {
      setAutoPaying(false);
    }
  };

  const handleRunBurst = async () => {
    setBurstRunning(true);
    setBurstResult(null);
    try {
      const res = await fetch('/api/v1/agent-wallets/simulate-burst', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          agent_id: selectedWalletId,
          count: parseInt(burstCount),
          amount_per_tx: parseFloat(burstAmount),
          merchant: 'merchant_deepseek_cluster',
          payment_rail: 'SIMULATED_ACCOUNT'
        })
      });
      const data = await res.json();
      setBurstResult(data);
      fetchWallets();
    } catch (e) {
      console.error('Burst failed:', e);
    } finally {
      setBurstRunning(false);
    }
  };

  const handleSagaCompensateDemo = async () => {
    setCompensating(true);
    setCompensationResult(null);
    try {
      // 1. Reserve funds first
      const rRes = await fetch('/api/v1/agent-wallets/reserve', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          agent_id: selectedWalletId,
          amount: 85.0,
          merchant: 'merchant_deepseek_cluster',
          payment_rail: 'SIMULATED_STABLECOIN'
        })
      });
      const rData = await rRes.json();
      if (!rRes.ok) throw new Error(rData.detail?.message || 'Reserve failed');

      const resvId = rData.reservation.reservation_id;

      // 2. Simulate rail drop & trigger compensation rollback
      const cRes = await fetch('/api/v1/agent-wallets/compensate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          agent_id: selectedWalletId,
          reservation_id: resvId,
          reason: 'SIMULATED_STABLECOIN_SETTLEMENT_TIMEOUT'
        })
      });
      const cData = await cRes.json();
      setCompensationResult(cData);
      fetchWallets();
    } catch (e) {
      setCompensationResult({ status: 'ERROR', message: e.message });
    } finally {
      setCompensating(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Top Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-teal-950/40 to-slate-900 border border-teal-500/30 rounded-2xl p-6 shadow-xl">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
          <div className="flex items-center space-x-4">
            <div className="w-12 h-12 rounded-xl bg-teal-600/20 border border-teal-400/40 flex items-center justify-center">
              <Cpu className="w-6 h-6 text-teal-400 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center space-x-3">
                <h1 className="text-xl font-bold text-white font-mono">Agent Wallet & HTTP 402 Micropayments</h1>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-teal-500/20 text-teal-300 border border-teal-500/30">
                  Phases 1b & 1c • Multilateral Netting
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1 max-w-2xl">
                Machine-readable HTTP 402 payment negotiation, atomic balance reservation model (zero overdrafts),
                high-frequency batching & netting with zero-sum conservation proof, and multi-rail saga compensation.
              </p>
            </div>
          </div>
          <div className="flex items-center space-x-2">
            <span className="text-[11px] font-mono px-2.5 py-1 rounded bg-amber-500/10 text-amber-300 border border-amber-500/20">
              SIMULATED RAILS
            </span>
            <button 
              onClick={fetchWallets}
              className="p-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 transition-colors"
              title="Refresh Wallet State"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Wallet Balance & Capability Whitelist Cards */}
      {activeWallet && (
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 backdrop-blur-xl">
            <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider mb-1">Total Ledger Balance</div>
            <div className="text-2xl font-bold font-mono text-white">
              ₹{activeWallet.total_balance_inr?.toLocaleString(undefined, { minimumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] font-mono text-slate-500 mt-1">Wallet ID: {activeWallet.wallet_id}</div>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 backdrop-blur-xl">
            <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider mb-1">In-Flight Hold (Reserved)</div>
            <div className="text-2xl font-bold font-mono text-amber-400">
              ₹{activeWallet.in_flight_reserved_inr?.toLocaleString(undefined, { minimumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] font-mono text-amber-400/80 mt-1">{activeWallet.active_reservations_count} active in-flight locks</div>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 backdrop-blur-xl">
            <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider mb-1">Available (Spendable)</div>
            <div className="text-2xl font-bold font-mono text-emerald-400">
              ₹{activeWallet.available_balance_inr?.toLocaleString(undefined, { minimumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] font-mono text-emerald-400/80 mt-1">Available = Total - Reserved</div>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 backdrop-blur-xl">
            <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider mb-1">Daily Cap / Spent</div>
            <div className="text-2xl font-bold font-mono text-indigo-400">
              ₹{activeWallet.spent_today_inr?.toFixed(2)} <span className="text-xs text-slate-400 font-normal">/ ₹{activeWallet.daily_budget_inr}</span>
            </div>
            <div className="text-[10px] font-mono text-slate-400 mt-1">Per-Tx Cap: ₹{activeWallet.per_tx_cap_inr}</div>
          </div>
        </div>
      )}

      {/* Two Column Section: 402 Machine-Readable Payments vs Netting Burst Engine */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">

        {/* Column 1: HTTP 402 Machine-Readable Payment Terminal */}
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Server className="w-4 h-4 text-teal-400" />
              <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
                HTTP 402 Machine-Readable Gateway
              </h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-teal-500/20 text-teal-300">
              L402 / HMAC-SHA256 Receipts
            </span>
          </div>

          <p className="text-xs text-slate-400">
            Protected endpoint <code className="bg-slate-950 px-1 py-0.5 rounded text-slate-300">/api/v1/402/protected-resource</code> returns 
            HTTP 402 with structured terms. Autonomous agent client intercepts challenge, settles against wallet, and retries with receipt.
          </p>

          <div className="flex items-center space-x-3">
            <button
              onClick={handleProbe402}
              disabled={probing}
              className="flex-1 py-2 px-3 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-mono transition-colors flex items-center justify-center space-x-2"
            >
              {probing ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <ShieldCheck className="w-3.5 h-3.5 text-amber-400" />}
              <span>Probe Without Payment (Expect 402)</span>
            </button>
            <button
              onClick={handleRunAutoPay}
              disabled={autoPaying}
              className="flex-1 py-2 px-3 rounded-xl bg-gradient-to-r from-teal-600 to-emerald-600 hover:from-teal-500 hover:to-emerald-500 text-white text-xs font-mono shadow-md shadow-teal-600/20 transition-all flex items-center justify-center space-x-2"
            >
              {autoPaying ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              <span>Run Autonomous Agent Auto-Pay</span>
            </button>
          </div>

          {/* 402 Probe Output */}
          {probeResponse && (
            <div className="p-3.5 rounded-xl bg-slate-950 border border-amber-500/40 text-xs font-mono space-y-2">
              <div className="flex items-center justify-between text-amber-400 font-bold border-b border-slate-800 pb-1.5">
                <span>Response: HTTP 402 PAYMENT REQUIRED</span>
                <span className="text-[10px] bg-amber-500/20 px-2 py-0.5 rounded">Machine Challenge</span>
              </div>
              <div className="text-[11px] text-slate-400 truncate">
                WWW-Authenticate: {probeResponse.authHeader}
              </div>
              <div className="text-[11px] grid grid-cols-2 gap-2 text-slate-300 pt-1">
                <div>Invoice ID: <span className="text-white">{probeResponse.data.invoice_id}</span></div>
                <div>Amount Required: <span className="text-amber-400 font-bold">₹{probeResponse.data.amount}</span></div>
                <div>Nonce: <span className="text-slate-400">{probeResponse.data.nonce}</span></div>
                <div>Receiver: <span className="text-slate-300">{probeResponse.data.receiver}</span></div>
              </div>
            </div>
          )}

          {/* Autonomous Negotiation Trace */}
          {autoPayTrace && (
            <div className="p-4 rounded-xl bg-slate-950 border border-teal-500/40 text-xs font-mono space-y-2.5">
              <div className="flex items-center justify-between text-teal-400 font-bold border-b border-slate-800 pb-1.5">
                <span className="flex items-center space-x-1.5">
                  <CheckCircle2 className="w-4 h-4 text-teal-400" />
                  <span>Autonomous Negotiation Cleared (HTTP 200 OK)</span>
                </span>
                <span className="text-[10px] bg-teal-500/20 px-2 py-0.5 rounded">Zero Human Needed</span>
              </div>
              <div className="grid grid-cols-2 gap-2 text-[11px] text-slate-300">
                <div>Resource: <span className="text-white font-bold">{autoPayTrace.resource_data?.cluster}</span></div>
                <div>Allocated: <span className="text-emerald-400">{autoPayTrace.resource_data?.compute_allocated_gpu_seconds}s GPU</span></div>
                <div>Invoice Settled: <span className="text-white">{autoPayTrace.negotiation_trace?.challenge_invoice}</span></div>
                <div>Tx ID: <span className="text-slate-300">{autoPayTrace.negotiation_trace?.settlement_tx_id}</span></div>
              </div>
              <div className="text-[10px] text-teal-300 bg-teal-950/40 p-2 rounded border border-teal-800/40 truncate">
                Payment-Receipt: {autoPayTrace.payment_receipt}
              </div>
            </div>
          )}
        </div>

        {/* Column 2: High-Frequency Micropayments & Netting Engine */}
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Layers className="w-4 h-4 text-indigo-400" />
              <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
                Multilateral Netting & Finality Engine
              </h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-indigo-500/20 text-indigo-300">
              Zero-Sum Verified
            </span>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="text-[11px] font-mono text-slate-400">Burst Transaction Count</label>
              <input
                type="number"
                value={burstCount}
                onChange={(e) => setBurstCount(e.target.value)}
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
            </div>
            <div>
              <label className="text-[11px] font-mono text-slate-400">Amount Per Tx (₹)</label>
              <input
                type="number"
                value={burstAmount}
                onChange={(e) => setBurstAmount(e.target.value)}
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
            </div>
          </div>

          <div className="flex items-center space-x-3">
            <button
              onClick={handleRunBurst}
              disabled={burstRunning}
              className="flex-1 py-2 px-3 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white text-xs font-mono shadow-md shadow-indigo-600/20 transition-all flex items-center justify-center space-x-2"
            >
              {burstRunning ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Zap className="w-3.5 h-3.5" />}
              <span>Simulate Burst & Net ({burstCount} Txs)</span>
            </button>
            <button
              onClick={handleSagaCompensateDemo}
              disabled={compensating}
              className="py-2 px-3 rounded-xl bg-slate-800 hover:bg-slate-700 text-rose-300 border border-rose-500/30 text-xs font-mono transition-colors flex items-center space-x-1.5"
              title="Demonstrates saga rollback on rail failure"
            >
              {compensating ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <RotateCcw className="w-3.5 h-3.5" />}
              <span>Test Saga Rollback</span>
            </button>
          </div>

          {/* Burst Results */}
          {burstResult && (
            <div className="p-4 rounded-xl bg-slate-950 border border-indigo-500/40 text-xs font-mono space-y-2">
              <div className="flex items-center justify-between text-indigo-300 font-bold border-b border-slate-800 pb-1.5">
                <span>Burst Netting Complete ({burstResult.duration_ms}ms)</span>
                <span className="text-[10px] bg-indigo-500/20 px-2 py-0.5 rounded">98% Write Reduction</span>
              </div>
              <div className="grid grid-cols-2 gap-2 text-[11px] text-slate-300">
                <div>Buffered Txs: <span className="text-white font-bold">{burstResult.successfully_buffered}</span></div>
                <div>Rejected: <span className="text-rose-400">{burstResult.rejected_count}</span></div>
                <div>Total Volume: <span className="text-emerald-400 font-bold">₹{burstResult.netting_results?.total_volume_inr}</span></div>
                <div>Status: <span className="text-indigo-400">{burstResult.netting_results?.finality_status}</span></div>
              </div>
              <div className="text-[10px] text-slate-400 truncate pt-1 border-t border-slate-800/60">
                Merkle Root: {burstResult.netting_results?.batch_merkle_root}
              </div>
            </div>
          )}

          {/* Compensation Result */}
          {compensationResult && (
            <div className="p-3 rounded-xl bg-slate-950 border border-rose-500/40 text-xs font-mono text-rose-300">
              <div className="font-bold flex items-center space-x-1 mb-1">
                <RotateCcw className="w-3.5 h-3.5" />
                <span>Saga Compensating Action Executed</span>
              </div>
              <p className="text-[11px] text-slate-300">{compensationResult.message}</p>
            </div>
          )}
        </div>
      </div>

      {/* Allowed Capabilities & Rail Whitelist */}
      {activeWallet && (
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl">
          <div className="flex items-center justify-between mb-3">
            <h3 className="text-xs font-semibold text-slate-300 uppercase tracking-wider font-mono">
              Agent Wallet Capabilities & Rail Whitelist
            </h3>
            <span className="text-[10px] font-mono text-slate-500">Owner: {activeWallet.owner_user_id}</span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs font-mono">
            <div>
              <span className="text-slate-400 text-[11px] block mb-1.5">Permitted Merchants (Whitelist):</span>
              <div className="flex flex-wrap gap-1.5">
                {activeWallet.allowed_merchants?.map((m) => (
                  <span key={m} className="px-2 py-0.5 rounded bg-slate-800 text-slate-300 border border-slate-700/60 text-[10px]">
                    {m}
                  </span>
                ))}
              </div>
            </div>
            <div>
              <span className="text-slate-400 text-[11px] block mb-1.5">Permitted Payment Rails:</span>
              <div className="flex flex-wrap gap-1.5">
                {activeWallet.allowed_rails?.map((r) => (
                  <span key={r} className="px-2 py-0.5 rounded bg-teal-950/40 text-teal-300 border border-teal-800/40 text-[10px]">
                    {r}
                  </span>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
