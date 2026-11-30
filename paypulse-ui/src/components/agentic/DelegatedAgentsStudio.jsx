import React, { useState, useEffect } from 'react';
import { 
  Bot, ShieldAlert, CheckCircle2, Clock, Zap, RefreshCw, AlertTriangle, 
  Key, ArrowRight, Lock, DollarSign, Activity, XCircle, FileCode, Check
} from 'lucide-react';

export default function DelegatedAgentsStudio() {
  const [mandates, setMandates] = useState([]);
  const [feeds, setFeeds] = useState([]);
  const [loading, setLoading] = useState(false);
  const [evaluating, setEvaluating] = useState(false);
  const [evalResult, setEvalResult] = useState(null);
  const [evalError, setEvalError] = useState(null);
  const [selectedMandateId, setSelectedMandateId] = useState('mnd_gold_auto_001');

  // Form State for creating mandate
  const [agentId, setAgentId] = useState('agent_gold_trader_01');
  const [targetAsset, setTargetAsset] = useState('GOLD_24K_INR');
  const [comparator, setComparator] = useState('LT');
  const [threshold, setThreshold] = useState(16000.0);
  const [orderAmount, setOrderAmount] = useState(4500.0);
  const [executionCap, setExecutionCap] = useState(5000.0);
  const [periodCap, setPeriodCap] = useState(20000.0);
  const [pinCode, setPinCode] = useState('1234');
  const [creationFeedback, setCreationFeedback] = useState(null);

  const fetchMandatesAndFeeds = async () => {
    try {
      const [mRes, fRes] = await Promise.all([
        fetch('/api/v1/agents/mandates'),
        fetch('/api/v1/agents/price-feed')
      ]);
      if (mRes.ok) {
        const mData = await mRes.json();
        setMandates(mData);
        if (mData.length > 0 && !selectedMandateId) {
          setSelectedMandateId(mData[0].mandate_id);
        }
      }
      if (fRes.ok) {
        const fData = await fRes.json();
        setFeeds(fData.feeds || []);
      }
    } catch (e) {
      console.error('Failed to load mandates/feeds:', e);
    }
  };

  useEffect(() => {
    fetchMandatesAndFeeds();
    const interval = setInterval(fetchMandatesAndFeeds, 5000);
    return () => clearInterval(interval);
  }, []);

  const handleCreateMandate = async (e) => {
    e.preventDefault();
    setLoading(true);
    setCreationFeedback(null);
    try {
      const res = await fetch('/api/v1/agents/mandates', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          user_id: 'usr_demo',
          agent_id: agentId,
          trigger_condition: {
            metric: 'commodity_price',
            target: targetAsset,
            comparator: comparator,
            threshold: parseFloat(threshold),
            order_amount_inr: parseFloat(orderAmount)
          },
          execution_cap_inr: parseFloat(executionCap),
          period_cap_inr: parseFloat(periodCap),
          duration_days: 30,
          pin_code: pinCode,
          payment_rail: 'SIMULATED_UPI_STIP',
          counterparty: 'merchant_mmtc_pamp_gold'
        })
      });
      const data = await res.json();
      if (!res.ok) {
        setCreationFeedback({ type: 'error', message: data.detail?.message || 'Creation failed' });
      } else {
        setCreationFeedback({ 
          type: 'success', 
          message: data.status === 'MANDATE_HELD_FOR_MAKER_CHECKER'
            ? 'Mandate created with Dual Control (Awaiting Checker approval due to > ₹50,000 cap).'
            : 'Pre-authorized Mandate cryptographically signed via ML-DSA-65 & Ed25519.' 
        });
        fetchMandatesAndFeeds();
      }
    } catch (err) {
      setCreationFeedback({ type: 'error', message: err.message });
    } finally {
      setLoading(false);
    }
  };

  const handleEvaluate = async () => {
    if (!selectedMandateId) return;
    setEvaluating(true);
    setEvalResult(null);
    setEvalError(null);
    try {
      const res = await fetch('/api/v1/agents/triggers/evaluate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          mandate_id: selectedMandateId,
          max_staleness_seconds: 60.0
        })
      });
      const data = await res.json();
      if (!res.ok) {
        setEvalError(data.detail?.message || 'Trigger evaluation failed');
      } else {
        setEvalResult(data);
        fetchMandatesAndFeeds();
      }
    } catch (err) {
      setEvalError(err.message);
    } finally {
      setEvaluating(false);
    }
  };

  const handleRevoke = async (mandateId) => {
    try {
      const res = await fetch(`/api/v1/agents/mandates/${mandateId}/revoke`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'USER_INSTANT_KILLSWITCH' })
      });
      if (res.ok) {
        fetchMandatesAndFeeds();
      }
    } catch (e) {
      console.error('Revoke failed:', e);
    }
  };

  const handleApprove = async (mandateId) => {
    try {
      const res = await fetch(`/api/v1/agents/mandates/${mandateId}/approve`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ checker_id: 'usr_admin_checker' })
      });
      if (res.ok) {
        fetchMandatesAndFeeds();
      }
    } catch (e) {
      console.error('Approval failed:', e);
    }
  };

  const handleInjectStaleness = async (asset) => {
    try {
      await fetch('/api/v1/agents/price-feed/update', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          asset: asset,
          price: 15400.0,
          force_staleness_seconds: 120.0
        })
      });
      fetchMandatesAndFeeds();
    } catch (e) {
      console.error('Failed to inject staleness:', e);
    }
  };

  const handleResetFeed = async (asset, price) => {
    try {
      await fetch('/api/v1/agents/price-feed/update', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ asset: asset, price: price })
      });
      fetchMandatesAndFeeds();
    } catch (e) {
      console.error('Failed to reset feed:', e);
    }
  };

  return (
    <div className="space-y-6">
      {/* Top Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-indigo-950/40 to-slate-900 border border-indigo-500/30 rounded-2xl p-6 shadow-xl">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
          <div className="flex items-center space-x-4">
            <div className="w-12 h-12 rounded-xl bg-indigo-600/20 border border-indigo-400/40 flex items-center justify-center">
              <Bot className="w-6 h-6 text-indigo-400 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center space-x-3">
                <h1 className="text-xl font-bold text-white font-mono">Delegated Agent & Autonomous Mandates</h1>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-indigo-500/20 text-indigo-300 border border-indigo-500/30">
                  Phase 1a • ML-DSA-65 Hybrid Signed
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1 max-w-2xl">
                Pre-authorized programmatic commerce with Step-Up PIN authentication, Maker-Checker dual control (&gt; ₹50k),
                instant cryptographic revocation, and strict fail-closed market feed staleness guards (&lt; 60s).
              </p>
            </div>
          </div>
          <div className="flex items-center space-x-2">
            <span className="text-[11px] font-mono px-2.5 py-1 rounded bg-amber-500/10 text-amber-300 border border-amber-500/20">
              SIMULATED RAILS & FEEDS
            </span>
            <button 
              onClick={fetchMandatesAndFeeds}
              className="p-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 transition-colors"
              title="Refresh Feeds & Mandates"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Real-time Market Feeds & Staleness Sentinel */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center space-x-2">
            <Activity className="w-4 h-4 text-emerald-400" />
            <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
              Live Market Feeds & Staleness Sentinel (Fail-Closed Guard &lt; 60s)
            </h2>
          </div>
          <span className="text-xs font-mono text-slate-400">Policy: Staleness &gt; 60s ABORTS execution with HTTP 422</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {feeds.map((f) => (
            <div 
              key={f.asset}
              className={`p-4 rounded-xl border transition-all ${
                f.is_stale 
                  ? 'bg-rose-950/20 border-rose-500/40 text-rose-300' 
                  : 'bg-slate-950/60 border-slate-800 text-slate-300'
              }`}
            >
              <div className="flex items-center justify-between mb-2">
                <span className="text-xs font-mono font-bold text-white">{f.asset}</span>
                <span className={`text-[10px] font-mono px-2 py-0.5 rounded font-semibold ${
                  f.is_stale ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40' : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
                }`}>
                  {f.is_stale ? 'STALE (>60s) FAIL-CLOSED' : 'FRESH (<60s)'}
                </span>
              </div>
              <div className="text-2xl font-bold font-mono text-white mb-1">
                ₹{f.price.toLocaleString(undefined, { minimumFractionDigits: 2 })}
              </div>
              <div className="text-[11px] font-mono text-slate-400 flex items-center justify-between mb-3">
                <span>Age: <strong className={f.is_stale ? 'text-rose-400' : 'text-emerald-400'}>{f.tick_age_seconds}s</strong></span>
                <span className="truncate max-w-[120px]">{f.tick_id}</span>
              </div>
              <div className="flex items-center space-x-2 pt-2 border-t border-slate-800/80">
                <button
                  onClick={() => handleResetFeed(f.asset, f.asset === 'GOLD_24K_INR' ? 15750.0 : f.price * 0.98)}
                  className="flex-1 py-1 px-2 rounded bg-indigo-600/30 hover:bg-indigo-600/50 text-indigo-300 text-[11px] font-mono transition-colors"
                >
                  Set Trigger Drop
                </button>
                <button
                  onClick={() => handleInjectStaleness(f.asset)}
                  className="flex-1 py-1 px-2 rounded bg-rose-600/20 hover:bg-rose-600/40 text-rose-300 text-[11px] font-mono transition-colors"
                >
                  Simulate Stale Attack
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Main Grid: Create Mandate vs Trigger Evaluation */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        
        {/* Form: Create Pre-Authorized Mandate */}
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Key className="w-4 h-4 text-indigo-400" />
              <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
                Delegate Pre-Authorized Mandate
              </h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-indigo-500/20 text-indigo-300">
              User Authorizes Once
            </span>
          </div>

          <form onSubmit={handleCreateMandate} className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-[11px] font-mono text-slate-400">Agent Identifier</label>
                <input
                  type="text"
                  value={agentId}
                  onChange={(e) => setAgentId(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="text-[11px] font-mono text-slate-400">Target Asset</label>
                <select
                  value={targetAsset}
                  onChange={(e) => setTargetAsset(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                >
                  <option value="GOLD_24K_INR">GOLD_24K_INR (Fine Gold)</option>
                  <option value="USD_INR">USD_INR (Forex Spot)</option>
                  <option value="COMPUTE_GPU_HOUR">COMPUTE_GPU_HOUR (GPU Cloud)</option>
                </select>
              </div>
            </div>

            <div className="grid grid-cols-3 gap-3">
              <div>
                <label className="text-[11px] font-mono text-slate-400">Condition</label>
                <select
                  value={comparator}
                  onChange={(e) => setComparator(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-2 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                >
                  <option value="LT">&lt; (Less Than)</option>
                  <option value="LTE">&le; (Less or Equal)</option>
                  <option value="GT">&gt; (Greater Than)</option>
                </select>
              </div>
              <div>
                <label className="text-[11px] font-mono text-slate-400">Threshold (₹)</label>
                <input
                  type="number"
                  value={threshold}
                  onChange={(e) => setThreshold(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="text-[11px] font-mono text-slate-400">Order Amount (₹)</label>
                <input
                  type="number"
                  value={orderAmount}
                  onChange={(e) => setOrderAmount(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            <div className="grid grid-cols-3 gap-3">
              <div>
                <label className="text-[11px] font-mono text-slate-400">Execution Cap (₹)</label>
                <input
                  type="number"
                  value={executionCap}
                  onChange={(e) => setExecutionCap(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="text-[11px] font-mono text-slate-400">Monthly Period Cap (₹)</label>
                <input
                  type="number"
                  value={periodCap}
                  onChange={(e) => setPeriodCap(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="text-[11px] font-mono text-slate-400">Step-Up PIN</label>
                <input
                  type="password"
                  value={pinCode}
                  placeholder="1234"
                  onChange={(e) => setPinCode(e.target.value)}
                  className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            {executionCap > 50000 || periodCap > 100000 ? (
              <div className="p-2.5 rounded-lg bg-amber-500/10 border border-amber-500/30 text-[11px] font-mono text-amber-300 flex items-center space-x-2">
                <AlertTriangle className="w-4 h-4 text-amber-400 flex-shrink-0" />
                <span>High Cap Triggered: Mandate will enter HELD_FOR_MAKER_CHECKER for independent Checker sign-off.</span>
              </div>
            ) : null}

            <button
              type="submit"
              disabled={loading}
              className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white font-medium text-xs font-mono shadow-lg shadow-indigo-600/30 transition-all flex items-center justify-center space-x-2"
            >
              {loading ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Lock className="w-4 h-4" />}
              <span>Authorize & Cryptographically Sign (ML-DSA-65)</span>
            </button>
          </form>

          {creationFeedback && (
            <div className={`p-3 rounded-lg text-xs font-mono border ${
              creationFeedback.type === 'success' 
                ? 'bg-emerald-950/30 border-emerald-500/40 text-emerald-300' 
                : 'bg-rose-950/30 border-rose-500/40 text-rose-300'
            }`}>
              {creationFeedback.message}
            </div>
          )}
        </div>

        {/* Autonomous Execution Dispatcher */}
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Zap className="w-4 h-4 text-amber-400" />
              <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
                Autonomous Execution Engine
              </h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300">
              EventJournal Linked
            </span>
          </div>

          <div className="space-y-3">
            <div>
              <label className="text-[11px] font-mono text-slate-400">Select Active Mandate</label>
              <select
                value={selectedMandateId}
                onChange={(e) => setSelectedMandateId(e.target.value)}
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              >
                {mandates.map((m) => (
                  <option key={m.mandate_id} value={m.mandate_id}>
                    {m.mandate_id} • {m.agent_id} • Status: {m.status} • Cap: ₹{m.execution_cap_inr}
                  </option>
                ))}
              </select>
            </div>

            <button
              onClick={handleEvaluate}
              disabled={evaluating || !selectedMandateId}
              className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-500 hover:to-teal-500 text-white font-medium text-xs font-mono shadow-lg shadow-emerald-600/30 transition-all flex items-center justify-center space-x-2"
            >
              {evaluating ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Zap className="w-4 h-4" />}
              <span>Evaluate Trigger & Autonomous Settle</span>
            </button>

            {evalError && (
              <div className="p-3 rounded-lg bg-rose-950/30 border border-rose-500/40 text-xs font-mono text-rose-300">
                <div className="font-bold flex items-center space-x-1 mb-1">
                  <XCircle className="w-4 h-4 text-rose-400" />
                  <span>Execution Aborted / Blocked</span>
                </div>
                <p>{evalError}</p>
              </div>
            )}

            {evalResult && (
              <div className="p-4 rounded-xl bg-slate-950 border border-emerald-500/40 text-xs font-mono space-y-2">
                <div className="flex items-center justify-between text-emerald-400 font-bold border-b border-slate-800 pb-2">
                  <span className="flex items-center space-x-1.5">
                    <CheckCircle2 className="w-4 h-4" />
                    <span>Autonomous Transaction Committed</span>
                  </span>
                  <span className="text-[10px] bg-emerald-500/20 px-2 py-0.5 rounded">Seq #{evalResult.sequence_num}</span>
                </div>
                <div className="grid grid-cols-2 gap-2 text-[11px] text-slate-300 pt-1">
                  <div>Tx ID: <span className="text-white font-bold">{evalResult.transaction_id}</span></div>
                  <div>Stream: <span className="text-white">{evalResult.stream_id}</span></div>
                  <div>Amount: <span className="text-emerald-400 font-bold">₹{evalResult.details?.order_amount_inr?.toFixed(2)}</span></div>
                  <div>Price: <span className="text-white">₹{evalResult.details?.current_price?.toFixed(2)}</span></div>
                  <div>Tick ID: <span className="text-slate-400">{evalResult.details?.tick_id}</span></div>
                  <div>Counterparty: <span className="text-white truncate">{evalResult.details?.counterparty}</span></div>
                </div>
                <div className="text-[10px] text-slate-500 truncate pt-1 border-t border-slate-800/60">
                  Event Hash: {evalResult.event_hash}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Mandate Registry Table */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-xl">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center space-x-2">
            <FileCode className="w-4 h-4 text-indigo-400" />
            <h2 className="text-sm font-semibold text-slate-200 uppercase tracking-wider font-mono">
              Active Delegated Mandates Registry
            </h2>
          </div>
          <span className="text-xs font-mono text-slate-400">{mandates.length} registered mandates</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                <th className="py-2.5 px-3">Mandate ID</th>
                <th className="py-2.5 px-3">Agent</th>
                <th className="py-2.5 px-3">Trigger Condition</th>
                <th className="py-2.5 px-3">Per-Tx / Period Cap</th>
                <th className="py-2.5 px-3">Spent / Budget</th>
                <th className="py-2.5 px-3">PQC Signature</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {mandates.map((m) => (
                <tr key={m.mandate_id} className="hover:bg-slate-800/30 transition-colors">
                  <td className="py-3 px-3 font-bold text-white">{m.mandate_id}</td>
                  <td className="py-3 px-3 text-slate-300">{m.agent_id}</td>
                  <td className="py-3 px-3">
                    <span className="text-indigo-300 font-semibold">
                      {m.trigger_condition.target} {m.trigger_condition.comparator} ₹{m.trigger_condition.threshold}
                    </span>
                    <div className="text-[10px] text-slate-500">Exec: ₹{m.trigger_condition.order_amount_inr}</div>
                  </td>
                  <td className="py-3 px-3">
                    <span className="text-white">₹{m.execution_cap_inr?.toLocaleString()}</span>
                    <div className="text-[10px] text-slate-400">Period: ₹{m.period_cap_inr?.toLocaleString()}</div>
                  </td>
                  <td className="py-3 px-3">
                    <span className="text-emerald-400 font-semibold">₹{m.spent_this_period_inr?.toFixed(2)}</span>
                    <div className="text-[10px] text-slate-400">Rem: ₹{m.remaining_period_budget_inr?.toFixed(2)}</div>
                  </td>
                  <td className="py-3 px-3">
                    <span className="px-1.5 py-0.5 rounded text-[10px] bg-purple-500/20 text-purple-300 border border-purple-500/30">
                      {m.signature_bundle?.pqc_algorithm || 'ML-DSA-65'}
                    </span>
                  </td>
                  <td className="py-3 px-3">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                      m.status === 'ACTIVE' 
                        ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
                        : m.status === 'HELD_FOR_MAKER_CHECKER'
                        ? 'bg-amber-500/20 text-amber-300 border border-amber-500/30'
                        : 'bg-rose-500/20 text-rose-300 border border-rose-500/30'
                    }`}>
                      {m.status}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-right space-x-2">
                    {m.status === 'HELD_FOR_MAKER_CHECKER' && (
                      <button
                        onClick={() => handleApprove(m.mandate_id)}
                        className="px-2 py-1 rounded bg-amber-600/30 hover:bg-amber-600/50 text-amber-300 text-[10px] transition-colors"
                      >
                        Checker Approve
                      </button>
                    )}
                    {m.status !== 'REVOKED' && (
                      <button
                        onClick={() => handleRevoke(m.mandate_id)}
                        className="px-2 py-1 rounded bg-rose-600/20 hover:bg-rose-600/40 text-rose-300 text-[10px] transition-colors"
                      >
                        Revoke
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
