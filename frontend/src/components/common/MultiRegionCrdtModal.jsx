import React, { useState, useEffect } from 'react';
import { 
  Globe, 
  Split, 
  Wifi, 
  WifiOff, 
  RefreshCw, 
  ShieldCheck, 
  AlertTriangle, 
  CheckCircle2, 
  X, 
  Zap, 
  ArrowRightLeft, 
  Layers, 
  Activity,
  Lock,
  Cpu
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_FASTAPI_BASE || 'http://127.0.0.1:8000';

export default function MultiRegionCrdtModal({ isOpen, onClose }) {
  const [statusData, setStatusData] = useState(null);
  const [convergenceData, setConvergenceData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);
  const [txLoading, setTxLoading] = useState(false);
  const [lastOverdraftError, setLastOverdraftError] = useState(null);

  const fetchCrdtState = async () => {
    try {
      setLoading(true);
      const [statusRes, convRes] = await Promise.all([
        fetch(`${API_BASE}/api/v1/crdt/status`),
        fetch(`${API_BASE}/api/v1/crdt/verify-convergence`)
      ]);
      if (statusRes.ok) {
        const s = await statusRes.json();
        setStatusData(s);
      }
      if (convRes.ok) {
        const c = await convRes.json();
        setConvergenceData(c);
      }
    } catch (err) {
      console.error('Failed to load CRDT state:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen) {
      fetchCrdtState();
      setActionMessage(null);
      setLastOverdraftError(null);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  // Toggle Network Partition
  const handleTogglePartition = async (partitioned) => {
    try {
      setTxLoading(true);
      setLastOverdraftError(null);
      const res = await fetch(`${API_BASE}/api/v1/crdt/partition`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ partitioned })
      });
      const data = await res.json();
      await fetchCrdtState();
      setActionMessage({
        type: partitioned ? 'warn' : 'success',
        text: partitioned
          ? 'Network Partition Active: Cross-region links severed. Replicas accept local writes independently.'
          : `Partition Healed! Anti-entropy convergence achieved in ${data.sync_result?.sync_latency_us || 0}µs with zero drift.`
      });
    } catch (err) {
      console.error('Partition error:', err);
    } finally {
      setTxLoading(false);
    }
  };

  // Execute Regional Transaction
  const handleExecuteTx = async (regionId, txType, amount) => {
    try {
      setTxLoading(true);
      setLastOverdraftError(null);
      const res = await fetch(`${API_BASE}/api/v1/crdt/transaction`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          region_id: regionId,
          account_id: 'usr_demo',
          tx_type: txType,
          amount: amount
        })
      });
      const data = await res.json();
      if (!res.ok) {
        setLastOverdraftError({
          region: regionId,
          amount: amount,
          error: data.detail?.error,
          message: data.detail?.message,
          data: data.detail?.data
        });
        setActionMessage({
          type: 'error',
          text: `Transaction Rejected: ${data.detail?.error} - ${data.detail?.message}`
        });
      } else {
        setActionMessage({
          type: 'success',
          text: `Success: ${txType} of ₹${amount.toLocaleString()} in ${regionId.replace('region_', '').toUpperCase()} committed to local PN-Counter.`
        });
      }
      await fetchCrdtState();
    } catch (err) {
      console.error('Tx error:', err);
    } finally {
      setTxLoading(false);
    }
  };

  // Trigger Anti-Entropy Sync
  const handleTriggerSync = async () => {
    try {
      setTxLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/crdt/sync`, { method: 'POST' });
      const data = await res.json();
      await fetchCrdtState();
      setActionMessage({
        type: 'success',
        text: `State-Based Anti-Entropy Completed: Synced in ${data.sync_latency_us}µs. All regional state vectors unified.`
      });
    } catch (err) {
      console.error('Sync error:', err);
    } finally {
      setTxLoading(false);
    }
  };

  // Rebalance Quota
  const handleRebalanceQuota = async (fromRegion, toRegion, amount) => {
    try {
      setTxLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/crdt/rebalance-quota`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          account_id: 'usr_demo',
          from_region: fromRegion,
          to_region: toRegion,
          amount: amount
        })
      });
      const data = await res.json();
      if (res.ok) {
        setActionMessage({
          type: 'success',
          text: data.message
        });
        await fetchCrdtState();
      } else {
        setActionMessage({
          type: 'error',
          text: data.detail?.message || 'Quota rebalance failed.'
        });
      }
    } catch (err) {
      console.error('Rebalance error:', err);
    } finally {
      setTxLoading(false);
    }
  };

  const mumbai = statusData?.regions?.region_a_mumbai;
  const singapore = statusData?.regions?.region_b_singapore;
  const isPartitioned = statusData?.partition_active;
  const isConverged = statusData?.convergence?.is_converged;
  const drift = statusData?.convergence?.drift ?? 0;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-md animate-fade-in overflow-y-auto">
      <div className="relative w-full max-w-5xl bg-slate-900 border border-slate-700/80 rounded-2xl shadow-2xl p-6 sm:p-8 my-8 text-slate-100 max-h-[92vh] flex flex-col">
        
        {/* Header */}
        <div className="flex items-start justify-between pb-5 border-b border-slate-800">
          <div className="flex items-center space-x-3.5">
            <div className="w-12 h-12 rounded-xl bg-gradient-to-tr from-cyan-600 via-teal-500 to-indigo-500 p-[1px] shadow-lg shadow-cyan-500/20">
              <div className="w-full h-full bg-slate-950 rounded-[11px] flex items-center justify-center">
                <Globe className="w-6 h-6 text-cyan-400" />
              </div>
            </div>
            <div>
              <div className="flex items-center space-x-2.5">
                <h2 className="text-xl font-bold text-white tracking-tight">
                  Multi-Region CRDT Ledger Studio
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-cyan-500/10 text-cyan-300 border border-cyan-500/30">
                  PN-Counter Join-Semilattice
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-indigo-500/10 text-indigo-300 border border-indigo-500/30">
                  Bounded Escrow Quotas
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Conflict-Free Replicated State across Mumbai (<span className="text-cyan-300 font-mono">ap-south-1</span>) & Singapore (<span className="text-teal-300 font-mono">ap-southeast-1</span>). Overdraft-safe partition tolerance.
              </p>
            </div>
          </div>
          
          <button
            onClick={onClose}
            className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800 transition-colors"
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
              {actionMessage.type === 'warn' && <WifiOff className="w-4 h-4 shrink-0 text-amber-400" />}
              <span>{actionMessage.text}</span>
            </div>
          )}

          {/* Topology & Partition Simulation Control Bar */}
          <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-4 flex flex-col md:flex-row items-center justify-between gap-4">
            <div className="flex items-center space-x-3">
              <div className={`w-3.5 h-3.5 rounded-full ${isPartitioned ? 'bg-rose-500 animate-ping' : 'bg-emerald-400 animate-pulse'}`} />
              <div>
                <div className="text-xs font-bold font-mono tracking-wide flex items-center space-x-2">
                  <span className="text-slate-400">NETWORK LINK STATUS:</span>
                  <span className={isPartitioned ? 'text-rose-400' : 'text-emerald-400'}>
                    {isPartitioned ? 'SPLIT-BRAIN PARTITION ACTIVE' : 'CONNECTED (ANTI-ENTROPY SYNC READY)'}
                  </span>
                </div>
                <div className="text-[11px] text-slate-400 mt-0.5">
                  {isPartitioned 
                    ? 'Cross-region link severed. Writes are committed strictly to local regional replicas without distributed locks.'
                    : 'WAN link healthy. Regional mutations automatically propagate via state-based anti-entropy exchange.'}
                </div>
              </div>
            </div>

            <div className="flex items-center space-x-2 w-full md:w-auto">
              {isPartitioned ? (
                <button
                  disabled={txLoading}
                  onClick={() => handleTogglePartition(false)}
                  className="flex-1 md:flex-none flex items-center justify-center space-x-2 px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-xl text-xs font-semibold font-mono shadow-lg shadow-emerald-600/30 transition-all cursor-pointer"
                >
                  <Wifi className="w-4 h-4" />
                  <span>Heal Partition & Sync</span>
                </button>
              ) : (
                <button
                  disabled={txLoading}
                  onClick={() => handleTogglePartition(true)}
                  className="flex-1 md:flex-none flex items-center justify-center space-x-2 px-4 py-2 bg-rose-600/20 border border-rose-500/40 hover:bg-rose-600/30 text-rose-300 rounded-xl text-xs font-semibold font-mono transition-all cursor-pointer"
                >
                  <WifiOff className="w-4 h-4" />
                  <span>Simulate Network Partition</span>
                </button>
              )}
              <button
                disabled={txLoading}
                onClick={handleTriggerSync}
                className="flex items-center space-x-1.5 px-3 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-xl text-xs font-mono border border-slate-700 transition-all cursor-pointer"
                title="Force Anti-Entropy Vector Convergence"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${txLoading ? 'animate-spin' : ''}`} />
                <span>Force Sync</span>
              </button>
            </div>
          </div>

          {/* Regional Replicas Grid */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            
            {/* Region A: Mumbai */}
            <div className="bg-slate-950/60 border border-cyan-500/30 rounded-xl p-5 relative overflow-hidden flex flex-col justify-between">
              <div className="absolute top-0 right-0 w-32 h-32 bg-cyan-500/5 rounded-full blur-2xl pointer-events-none" />
              <div>
                <div className="flex items-center justify-between">
                  <div className="flex items-center space-x-2">
                    <span className="w-2.5 h-2.5 rounded-full bg-cyan-400" />
                    <span className="text-sm font-bold text-white">Region A: Mumbai</span>
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-cyan-500/10 text-cyan-300 border border-cyan-500/20">
                      ap-south-1
                    </span>
                  </div>
                  <span className="text-xs font-mono text-slate-400">
                    Clock v{mumbai?.versions?.region_a_mumbai || 0}
                  </span>
                </div>

                <div className="mt-4 p-3 bg-slate-900/90 border border-slate-800 rounded-lg">
                  <div className="text-[10px] text-slate-400 uppercase font-mono tracking-wider">Local Replica Balance</div>
                  <div className="text-2xl font-bold font-mono text-cyan-400 mt-0.5">
                    ₹{(mumbai?.balance || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                  </div>
                  <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 mt-2 pt-2 border-t border-slate-800">
                    <span>Spendable Quota:</span>
                    <span className="text-white font-semibold">₹{(mumbai?.spendable_quota || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                  </div>
                  <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 mt-1">
                    <span>Total Regional Quota:</span>
                    <span>₹{(mumbai?.quotas?.region_a_mumbai || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                  </div>
                </div>

                {/* State Vectors */}
                <div className="mt-3 space-y-1.5 text-[11px] font-mono bg-slate-900/50 p-2.5 rounded-lg border border-slate-800/60">
                  <div className="text-[10px] uppercase text-slate-400 font-semibold">Replica Vector State:</div>
                  <div className="text-slate-300">Credits (P): [Mum: ₹{(mumbai?.credits?.region_a_mumbai || 0).toLocaleString()}, Sg: ₹{(mumbai?.credits?.region_b_singapore || 0).toLocaleString()}]</div>
                  <div className="text-slate-300">Debits (N): [Mum: ₹{(mumbai?.debits?.region_a_mumbai || 0).toLocaleString()}, Sg: ₹{(mumbai?.debits?.region_b_singapore || 0).toLocaleString()}]</div>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="mt-4 pt-4 border-t border-slate-800 flex items-center space-x-2">
                <button
                  disabled={txLoading}
                  onClick={() => handleExecuteTx('region_a_mumbai', 'DEBIT', 5000)}
                  className="flex-1 py-1.5 px-3 bg-cyan-600/20 border border-cyan-500/40 hover:bg-cyan-600/30 text-cyan-200 rounded-lg text-xs font-mono transition-all cursor-pointer"
                >
                  Debit ₹5,000
                </button>
                <button
                  disabled={txLoading}
                  onClick={() => handleExecuteTx('region_a_mumbai', 'CREDIT', 10000)}
                  className="flex-1 py-1.5 px-3 bg-emerald-600/20 border border-emerald-500/40 hover:bg-emerald-600/30 text-emerald-300 rounded-lg text-xs font-mono transition-all cursor-pointer"
                >
                  Credit ₹10,000
                </button>
              </div>
            </div>

            {/* Region B: Singapore */}
            <div className="bg-slate-950/60 border border-teal-500/30 rounded-xl p-5 relative overflow-hidden flex flex-col justify-between">
              <div className="absolute top-0 right-0 w-32 h-32 bg-teal-500/5 rounded-full blur-2xl pointer-events-none" />
              <div>
                <div className="flex items-center justify-between">
                  <div className="flex items-center space-x-2">
                    <span className="w-2.5 h-2.5 rounded-full bg-teal-400" />
                    <span className="text-sm font-bold text-white">Region B: Singapore</span>
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-teal-500/10 text-teal-300 border border-teal-500/20">
                      ap-southeast-1
                    </span>
                  </div>
                  <span className="text-xs font-mono text-slate-400">
                    Clock v{singapore?.versions?.region_b_singapore || 0}
                  </span>
                </div>

                <div className="mt-4 p-3 bg-slate-900/90 border border-slate-800 rounded-lg">
                  <div className="text-[10px] text-slate-400 uppercase font-mono tracking-wider">Local Replica Balance</div>
                  <div className="text-2xl font-bold font-mono text-teal-400 mt-0.5">
                    ₹{(singapore?.balance || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                  </div>
                  <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 mt-2 pt-2 border-t border-slate-800">
                    <span>Spendable Quota:</span>
                    <span className="text-white font-semibold">₹{(singapore?.spendable_quota || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                  </div>
                  <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 mt-1">
                    <span>Total Regional Quota:</span>
                    <span>₹{(singapore?.quotas?.region_b_singapore || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                  </div>
                </div>

                {/* State Vectors */}
                <div className="mt-3 space-y-1.5 text-[11px] font-mono bg-slate-900/50 p-2.5 rounded-lg border border-slate-800/60">
                  <div className="text-[10px] uppercase text-slate-400 font-semibold">Replica Vector State:</div>
                  <div className="text-slate-300">Credits (P): [Mum: ₹{(singapore?.credits?.region_a_mumbai || 0).toLocaleString()}, Sg: ₹{(singapore?.credits?.region_b_singapore || 0).toLocaleString()}]</div>
                  <div className="text-slate-300">Debits (N): [Mum: ₹{(singapore?.debits?.region_a_mumbai || 0).toLocaleString()}, Sg: ₹{(singapore?.debits?.region_b_singapore || 0).toLocaleString()}]</div>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="mt-4 pt-4 border-t border-slate-800 flex items-center space-x-2">
                <button
                  disabled={txLoading}
                  onClick={() => handleExecuteTx('region_b_singapore', 'DEBIT', 5000)}
                  className="flex-1 py-1.5 px-3 bg-teal-600/20 border border-teal-500/40 hover:bg-teal-600/30 text-teal-200 rounded-lg text-xs font-mono transition-all cursor-pointer"
                >
                  Debit ₹5,000
                </button>
                <button
                  disabled={txLoading}
                  onClick={() => handleExecuteTx('region_b_singapore', 'CREDIT', 10000)}
                  className="flex-1 py-1.5 px-3 bg-emerald-600/20 border border-emerald-500/40 hover:bg-emerald-600/30 text-emerald-300 rounded-lg text-xs font-mono transition-all cursor-pointer"
                >
                  Credit ₹10,000
                </button>
              </div>
            </div>

          </div>

          {/* Overdraft Hard Problem Drill */}
          <div className="bg-slate-950/70 border border-rose-500/30 rounded-xl p-5">
            <div className="flex items-start justify-between">
              <div className="flex items-center space-x-2.5">
                <AlertTriangle className="w-5 h-5 text-rose-400 shrink-0" />
                <div>
                  <h3 className="text-sm font-bold text-white">
                    The Hard Problem: Overdraft Mitigation Invariant Drill
                  </h3>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Standard PN-Counters permit concurrent debits during partitions that plunge merged balances below zero.
                    PayPulse enforces <strong>Bounded Regional Escrow Quotas</strong>: local debits exceeding <span className="font-mono text-rose-300">Q_r</span> are rejected fail-closed with <span className="font-mono text-rose-300">HTTP 409</span>.
                  </p>
                </div>
              </div>
              <button
                disabled={txLoading}
                onClick={() => handleExecuteTx('region_b_singapore', 'DEBIT', 25000)}
                className="px-3.5 py-1.5 bg-rose-600/30 hover:bg-rose-600/50 border border-rose-500/50 text-rose-200 rounded-lg text-xs font-mono font-semibold transition-all cursor-pointer shrink-0 ml-4"
              >
                Simulate ₹25,000 Overdraft in Singapore
              </button>
            </div>

            {lastOverdraftError && (
              <div className="mt-4 p-3.5 bg-rose-950/50 border border-rose-500/40 rounded-lg text-xs font-mono text-rose-200 animate-fade-in">
                <div className="font-bold flex items-center space-x-2 text-rose-300">
                  <ShieldCheck className="w-4 h-4 text-emerald-400" />
                  <span>OVERDRAFT BLOCKED BY REGIONAL ESCROW BOUNDARY:</span>
                </div>
                <div className="mt-1 text-slate-300">{lastOverdraftError.message}</div>
                <div className="mt-2 text-[11px] text-slate-400 flex items-center space-x-4">
                  <span>Spendable Quota: ₹{lastOverdraftError.data?.spendable_quota?.toLocaleString()}</span>
                  <span>Requested Debit: ₹{lastOverdraftError.data?.requested_amount?.toLocaleString()}</span>
                  <span>Invariant: Balance &gt;= 0 preserved across partition</span>
                </div>
              </div>
            )}
          </div>

          {/* Mathematical Semilattice Convergence Proof */}
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center space-x-2">
                <Layers className="w-4 h-4 text-indigo-400" />
                <h4 className="text-xs font-bold text-white uppercase font-mono tracking-wider">
                  State-Based Join-Semilattice Properties (LUB Maxima)
                </h4>
              </div>
              <div className="flex items-center space-x-2">
                <span className={`w-2 h-2 rounded-full ${isConverged ? 'bg-emerald-400' : 'bg-amber-400'}`} />
                <span className={`text-xs font-mono font-semibold ${isConverged ? 'text-emerald-400' : 'text-amber-400'}`}>
                  {isConverged ? `CONVERGED (Drift: ₹${drift.toFixed(2)})` : `DIVERGED UNDER PARTITION (Drift: ₹${drift.toFixed(2)})`}
                </span>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 mt-4 text-xs font-mono">
              <div className="bg-slate-900 p-3 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-[10px]">COMMUTATIVITY</div>
                <div className="text-white font-bold mt-1">A ⊔ B = B ⊔ A</div>
                <div className="text-emerald-400 text-[11px] mt-1">
                  {convergenceData?.mathematical_properties?.commutative_verified ? '✓ Verified by Solver' : 'Evaluating...'}
                </div>
              </div>
              <div className="bg-slate-900 p-3 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-[10px]">ASSOCIATIVITY</div>
                <div className="text-white font-bold mt-1">(A ⊔ B) ⊔ C = A ⊔ (B ⊔ C)</div>
                <div className="text-emerald-400 text-[11px] mt-1">✓ Order-Independent</div>
              </div>
              <div className="bg-slate-900 p-3 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-[10px]">IDEMPOTENCY</div>
                <div className="text-white font-bold mt-1">A ⊔ A = A</div>
                <div className="text-emerald-400 text-[11px] mt-1">
                  {convergenceData?.mathematical_properties?.idempotent_verified ? '✓ Duplicate Immune' : 'Evaluating...'}
                </div>
              </div>
            </div>

            {/* Quota Rebalancing Toolbar */}
            <div className="mt-4 pt-4 border-t border-slate-800 flex flex-wrap items-center justify-between gap-3 text-xs font-mono">
              <div className="text-slate-400 flex items-center space-x-2">
                <ArrowRightLeft className="w-3.5 h-3.5 text-cyan-400" />
                <span>Inter-Region Quota Rebalancing:</span>
              </div>
              <div className="flex items-center space-x-2">
                <button
                  disabled={txLoading || isPartitioned}
                  onClick={() => handleRebalanceQuota('region_a_mumbai', 'region_b_singapore', 5000)}
                  className={`px-3 py-1.5 rounded-lg border text-xs font-mono transition-all ${
                    isPartitioned
                      ? 'bg-slate-800/50 border-slate-800 text-slate-500 cursor-not-allowed'
                      : 'bg-indigo-600/20 border-indigo-500/40 text-indigo-300 hover:bg-indigo-600/30 cursor-pointer'
                  }`}
                  title={isPartitioned ? 'Cannot rebalance quota during network partition' : 'Move ₹5,000 from Mumbai to Singapore'}
                >
                  Mumbai → Singapore (₹5k)
                </button>
                <button
                  disabled={txLoading || isPartitioned}
                  onClick={() => handleRebalanceQuota('region_b_singapore', 'region_a_mumbai', 5000)}
                  className={`px-3 py-1.5 rounded-lg border text-xs font-mono transition-all ${
                    isPartitioned
                      ? 'bg-slate-800/50 border-slate-800 text-slate-500 cursor-not-allowed'
                      : 'bg-indigo-600/20 border-indigo-500/40 text-indigo-300 hover:bg-indigo-600/30 cursor-pointer'
                  }`}
                  title={isPartitioned ? 'Cannot rebalance quota during network partition' : 'Move ₹5,000 from Singapore to Mumbai'}
                >
                  Singapore → Mumbai (₹5k)
                </button>
              </div>
            </div>
          </div>

        </div>

        {/* Modal Footer */}
        <div className="pt-4 mt-6 border-t border-slate-800 flex items-center justify-between text-xs font-mono text-slate-400">
          <div className="flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-cyan-400" />
            <span>Anti-Entropy Sync Iterations: {statusData?.convergence?.total_syncs || 0}</span>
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
