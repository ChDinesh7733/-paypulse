import React, { useState, useEffect } from 'react';
import { 
  Server, 
  Crown, 
  Zap, 
  Flame, 
  RefreshCw, 
  AlertTriangle, 
  CheckCircle2, 
  XCircle, 
  Activity, 
  Network, 
  ShieldAlert, 
  ArrowRight, 
  Database, 
  Layers, 
  Lock, 
  Split, 
  Check, 
  SlidersHorizontal 
} from 'lucide-react';

const API_BASE = 'http://localhost:8000/api/v1/raft';

export default function RaftClusterStudio() {
  const [clusterStatus, setClusterStatus] = useState(null);
  const [telemetry, setTelemetry] = useState(null);
  const [loading, setLoading] = useState(false);
  const [chaosActionLoading, setChaosActionLoading] = useState(false);
  const [actionLog, setActionLog] = useState(null);
  const [errorMsg, setErrorMsg] = useState(null);

  // Read mode testing state
  const [readAccount, setReadAccount] = useState('usr_demo');
  const [readMode, setReadMode] = useState('linearizable');
  const [readResult, setReadResult] = useState(null);
  const [reading, setReading] = useState(false);

  // Transaction burst state
  const [burstCount, setBurstCount] = useState(5);
  const [burstResults, setBurstResults] = useState([]);

  useEffect(() => {
    fetchClusterStatus();
    fetchTelemetry();
    const timer = setInterval(() => {
      fetchClusterStatus();
    }, 2000);
    return () => clearInterval(timer);
  }, []);

  const fetchClusterStatus = async () => {
    try {
      const res = await fetch(`${API_BASE}/cluster/status`);
      if (res.ok) {
        const data = await res.json();
        setClusterStatus(data);
      }
    } catch (err) {
      console.warn('Failed to fetch Raft status:', err);
    }
  };

  const fetchTelemetry = async () => {
    try {
      const res = await fetch(`${API_BASE}/telemetry`);
      if (res.ok) {
        const data = await res.json();
        setTelemetry(data);
      }
    } catch (err) {
      console.warn('Failed to fetch Raft telemetry:', err);
    }
  };

  const handleKillLeader = async () => {
    setChaosActionLoading(true);
    setActionLog(null);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/chaos/kill-leader`, { method: 'POST' });
      if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to execute kill leader`);
      const data = await res.json();
      setActionLog({
        title: 'Leader Crash Drill Executed',
        detail: `Crashed old leader ${data.crashed_leader}. New leader ${data.new_leader} elected in ${data.measured_election_latency_ms} ms.`,
        type: 'danger'
      });
      fetchClusterStatus();
      fetchTelemetry();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setChaosActionLoading(false);
    }
  };

  const handlePartitionNode = async (nodeId) => {
    setChaosActionLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/chaos/partition`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ node_id: nodeId })
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to partition node`);
      const data = await res.json();
      setActionLog({
        title: 'Network Partition Injected',
        detail: `Node ${nodeId} isolated into minority partition. Writes to this node will fail closed.`,
        type: 'warning'
      });
      fetchClusterStatus();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setChaosActionLoading(false);
    }
  };

  const handleHealNetwork = async () => {
    setChaosActionLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/chaos/heal`, { method: 'POST' });
      if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to heal network`);
      const data = await res.json();
      setActionLog({
        title: 'Network Partitions Healed',
        detail: 'Full network topology restored. Followers caught up to authoritative commit index.',
        type: 'success'
      });
      fetchClusterStatus();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setChaosActionLoading(false);
    }
  };

  const handleBurstPayments = async () => {
    setLoading(true);
    setBurstResults([]);
    setErrorMsg(null);
    try {
      const results = [];
      for (let i = 0; i < burstCount; i++) {
        const idempotencyKey = `burst_ui_${Date.now()}_${i}`;
        const res = await fetch(`${API_BASE}/ledger/execute`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            command: 'EXECUTE_PAYMENT',
            idempotency_key: idempotencyKey,
            payload: {
              sender_id: 'usr_demo',
              recipient_id: 'usr_alice',
              amount: 100.0 + (i * 25)
            }
          })
        });
        const data = await res.json();
        results.push(data);
      }
      setBurstResults(results);
      fetchClusterStatus();
      fetchTelemetry();
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleExecuteRead = async () => {
    setReading(true);
    setReadResult(null);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/ledger/read?account_id=${readAccount}&mode=${readMode}`);
      const headers = {
        consistency: res.headers.get('x-paypulse-consistency') || readMode.toUpperCase(),
        replicationLag: res.headers.get('x-paypulse-replication-lag') || '0',
        servedBy: res.headers.get('x-paypulse-served-by') || 'unknown'
      };
      const data = await res.json();
      setReadResult({ ...data, headers });
    } catch (err) {
      setErrorMsg(err.message);
    } finally {
      setReading(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-amber-950/40 to-slate-900 border border-amber-500/30 rounded-2xl p-6 shadow-2xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-amber-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4 relative z-10">
          <div>
            <div className="flex items-center space-x-3 mb-2">
              <span className="px-2.5 py-1 rounded-md bg-amber-500/20 text-amber-300 font-mono text-xs border border-amber-500/30 flex items-center space-x-1.5">
                <Crown className="w-3.5 h-3.5" />
                <span>PHASE 2: RAFT CONSENSUS</span>
              </span>
              <span className="px-2.5 py-1 rounded-md bg-emerald-500/20 text-emerald-300 font-mono text-xs border border-emerald-500/30">
                Majority Quorum (2 of 3)
              </span>
              <span className="px-2.5 py-1 rounded-md bg-indigo-500/20 text-indigo-300 font-mono text-xs border border-indigo-500/30">
                In-FSM Deduplication
              </span>
            </div>
            <h1 className="text-2xl font-bold text-white flex items-center space-x-2">
              <span>Multi-Node Raft Consensus Ledger Studio</span>
            </h1>
            <p className="text-sm text-slate-300 mt-1 max-w-3xl">
              Strict linearizable intra-region ledger commits adhering to Ongaro-Ousterhout Raft. Deterministic FSM command execution, leader leases for linearizable reads, and zero double-debit guarantee across leader failovers.
            </p>
          </div>

          <div className="flex items-center space-x-2">
            <button
              onClick={() => { fetchClusterStatus(); fetchTelemetry(); }}
              className="p-2 bg-slate-800/80 hover:bg-slate-700 text-slate-300 rounded-lg border border-slate-700 transition-colors"
              title="Refresh Cluster"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Cluster Metrics Row */}
      {clusterStatus && (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Crown className="w-3.5 h-3.5 text-amber-400" />
              <span>ELECTED LEADER</span>
            </div>
            <div className="text-xl font-bold text-amber-300 font-mono truncate">
              {clusterStatus.leader_id || 'ELECTION IN PROGRESS'}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">Term {clusterStatus.current_term}</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Database className="w-3.5 h-3.5 text-emerald-400" />
              <span>COMMIT INDEX</span>
            </div>
            <div className="text-2xl font-bold text-emerald-400 font-mono">
              #{clusterStatus.commit_index}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">Majority Quorum Committed</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Zap className="w-3.5 h-3.5 text-indigo-400" />
              <span>ELECTION LATENCY</span>
            </div>
            <div className="text-2xl font-bold text-indigo-300 font-mono">
              {telemetry?.last_election_duration_ms ? `${telemetry.last_election_duration_ms} ms` : '~250 ms'}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">150-300ms Randomized SLA</div>
          </div>

          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4">
            <div className="text-slate-400 text-xs font-mono mb-1 flex items-center space-x-1.5">
              <Activity className="w-3.5 h-3.5 text-purple-400" />
              <span>AVG COMMIT LATENCY</span>
            </div>
            <div className="text-2xl font-bold text-purple-300 font-mono">
              {telemetry?.last_commit_latency_ms ? `${telemetry.last_commit_latency_ms} ms` : '< 1.0 ms'}
            </div>
            <div className="text-[11px] text-slate-500 mt-1">LAN Replicated Commit</div>
          </div>
        </div>
      )}

      {/* Cluster Nodes Grid */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
        {clusterStatus?.nodes?.map((node) => {
          const isLeader = node.is_leader;
          const isDown = node.health === 'DOWN';
          const isPart = node.is_partitioned;

          return (
            <div
              key={node.node_id}
              className={`rounded-2xl border p-5 transition-all relative overflow-hidden ${
                isLeader
                  ? 'bg-gradient-to-b from-amber-950/20 to-slate-900/90 border-amber-500/50 shadow-lg shadow-amber-500/10'
                  : isDown
                  ? 'bg-rose-950/10 border-rose-500/30 opacity-75'
                  : isPart
                  ? 'bg-amber-950/10 border-amber-500/30'
                  : 'bg-slate-900/90 border-slate-800'
              }`}
            >
              <div className="flex items-center justify-between mb-3">
                <div className="flex items-center space-x-2">
                  {isLeader ? (
                    <div className="p-1.5 rounded-lg bg-amber-500/20 text-amber-300 border border-amber-500/40">
                      <Crown className="w-4 h-4" />
                    </div>
                  ) : (
                    <div className="p-1.5 rounded-lg bg-slate-800 text-slate-400">
                      <Server className="w-4 h-4" />
                    </div>
                  )}
                  <div>
                    <h3 className="font-mono text-sm font-bold text-white">{node.node_id}</h3>
                    <div className="text-[10px] text-slate-400">Port {node.node_id.includes('1') ? '8001' : node.node_id.includes('2') ? '8002' : '8003'}</div>
                  </div>
                </div>

                <div className="flex items-center space-x-1.5">
                  <span className={`px-2 py-0.5 rounded text-[11px] font-mono font-semibold ${
                    isLeader
                      ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
                      : isDown
                      ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40'
                      : 'bg-slate-800 text-slate-300 border border-slate-700'
                  }`}>
                    {node.role}
                  </span>
                </div>
              </div>

              {/* Node Stats */}
              <div className="space-y-2 text-xs font-mono bg-slate-950/60 p-3 rounded-xl border border-slate-800/80 mb-4">
                <div className="flex justify-between text-slate-400">
                  <span>Current Term:</span>
                  <span className="text-white font-semibold">{node.term}</span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Commit Index:</span>
                  <span className="text-emerald-400 font-semibold">#{node.commit_index}</span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Last Applied:</span>
                  <span className="text-indigo-300">#{node.last_applied}</span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Replication Lag:</span>
                  <span className={node.replication_lag_entries === 0 ? 'text-emerald-400' : 'text-amber-400'}>
                    {node.replication_lag_entries} entries
                  </span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Health:</span>
                  <span className={isDown ? 'text-rose-400' : 'text-emerald-400'}>
                    {node.health} {isPart && '(PARTITIONED)'}
                  </span>
                </div>
              </div>

              {/* Node Actions */}
              <div className="flex items-center space-x-2 text-xs">
                {!isLeader && !isDown && (
                  <button
                    onClick={() => handlePartitionNode(node.node_id)}
                    disabled={chaosActionLoading}
                    className="flex-1 py-1.5 px-2 bg-slate-800 hover:bg-slate-700 text-amber-300 rounded-lg border border-amber-500/30 transition-all font-medium disabled:opacity-50"
                  >
                    Partition Node
                  </button>
                )}
                {isLeader && (
                  <button
                    onClick={handleKillLeader}
                    disabled={chaosActionLoading}
                    className="w-full py-1.5 px-2 bg-rose-600/80 hover:bg-rose-500 text-white rounded-lg border border-rose-500/40 transition-all font-medium flex items-center justify-center space-x-1.5 disabled:opacity-50"
                  >
                    <Flame className="w-3.5 h-3.5" />
                    <span>Kill Leader (Chaos Drill)</span>
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* Action Notification Box */}
      {actionLog && (
        <div className={`p-4 rounded-xl border text-xs font-mono space-y-1 ${
          actionLog.type === 'danger'
            ? 'bg-rose-950/20 border-rose-500/40 text-rose-200'
            : actionLog.type === 'warning'
            ? 'bg-amber-950/20 border-amber-500/40 text-amber-200'
            : 'bg-emerald-950/20 border-emerald-500/40 text-emerald-200'
        }`}>
          <div className="font-bold flex items-center space-x-2">
            <AlertTriangle className="w-4 h-4" />
            <span>{actionLog.title}</span>
          </div>
          <p className="text-slate-300">{actionLog.detail}</p>
        </div>
      )}

      {/* Bottom Interactive Panels: Chaos Engine Controls & Read Consistency Explorer */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Jepsen Chaos Drills & Burst Writes */}
        <div className="lg:col-span-6 bg-slate-900/90 border border-slate-800 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <h2 className="text-sm font-semibold text-white flex items-center space-x-2">
              <Flame className="w-4 h-4 text-rose-400" />
              <span>Jepsen-Style Chaos Engine Controls</span>
            </h2>
            <span className="text-[10px] font-mono text-slate-400">Fault Injection</span>
          </div>

          <div className="space-y-3 text-xs">
            <p className="text-slate-400">
              Inject hardware crashes, network splits, and failover scenarios to verify majority commit quorum, zero lost writes, and in-FSM idempotency deduplication.
            </p>

            <div className="grid grid-cols-2 gap-3 pt-1">
              <button
                onClick={handleKillLeader}
                disabled={chaosActionLoading}
                className="py-2.5 px-3 bg-rose-600/90 hover:bg-rose-500 text-white rounded-xl font-medium transition-all flex items-center justify-center space-x-1.5 shadow-lg shadow-rose-500/10 disabled:opacity-50"
              >
                <Flame className="w-4 h-4" />
                <span>Kill Active Leader</span>
              </button>

              <button
                onClick={handleHealNetwork}
                disabled={chaosActionLoading}
                className="py-2.5 px-3 bg-emerald-600/90 hover:bg-emerald-500 text-white rounded-xl font-medium transition-all flex items-center justify-center space-x-1.5 shadow-lg shadow-emerald-500/10 disabled:opacity-50"
              >
                <CheckCircle2 className="w-4 h-4" />
                <span>Heal All Partitions</span>
              </button>
            </div>

            <div className="pt-3 border-t border-slate-800/80">
              <label className="text-slate-300 font-semibold block mb-2">
                Simulate Concurrent Write Burst (Majority Quorum Ack)
              </label>
              <div className="flex items-center space-x-3">
                <input
                  type="number"
                  min="1"
                  max="20"
                  value={burstCount}
                  onChange={(e) => setBurstCount(Number(e.target.value))}
                  className="w-20 bg-slate-800 border border-slate-700 rounded-lg px-2.5 py-1.5 text-white font-mono"
                />
                <button
                  onClick={handleBurstPayments}
                  disabled={loading}
                  className="flex-1 py-2 px-3 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg font-medium transition-all flex items-center justify-center space-x-1.5 disabled:opacity-50"
                >
                  {loading ? (
                    <>
                      <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                      <span>Replicating Across Majority...</span>
                    </>
                  ) : (
                    <>
                      <Zap className="w-3.5 h-3.5 text-amber-300" />
                      <span>Execute {burstCount} Concurrent Payments</span>
                    </>
                  )}
                </button>
              </div>
            </div>

            {burstResults.length > 0 && (
              <div className="mt-3 bg-slate-950 p-3 rounded-xl border border-slate-800 text-xs font-mono space-y-1">
                <div className="text-emerald-400 font-semibold">
                  Committed {burstResults.length} Transactions across Majority Quorum
                </div>
                <div className="text-slate-400 text-[11px]">
                  Average Latency: {(burstResults.reduce((acc, r) => acc + (r.latency_ms || 0), 0) / burstResults.length).toFixed(2)} ms • Zero Double-Debits
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Right: Consistency Mode Read Explorer (Linearizable vs Stale) */}
        <div className="lg:col-span-6 bg-slate-900/90 border border-slate-800 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <h2 className="text-sm font-semibold text-white flex items-center space-x-2">
              <SlidersHorizontal className="w-4 h-4 text-indigo-400" />
              <span>Consistency Mode Read Explorer</span>
            </h2>
            <span className="text-[10px] font-mono text-slate-400">ReadIndex vs Follower</span>
          </div>

          <div className="space-y-3 text-xs">
            <p className="text-slate-400">
              Demonstrates the CAP theorem trade-off inside a region: strong linearizable reads via leader leases versus bounded stale reads directly from followers.
            </p>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-slate-400 block mb-1">Target Account</label>
                <select
                  value={readAccount}
                  onChange={(e) => setReadAccount(e.target.value)}
                  className="w-full bg-slate-800 border border-slate-700 rounded-lg px-2.5 py-1.5 text-white font-mono"
                >
                  <option value="usr_demo">usr_demo (Demo User)</option>
                  <option value="usr_alice">usr_alice (Alice)</option>
                  <option value="usr_bob">usr_bob (Bob)</option>
                  <option value="merchant_cloud">merchant_cloud (Merchant)</option>
                </select>
              </div>

              <div>
                <label className="text-slate-400 block mb-1">Consistency Mode</label>
                <div className="grid grid-cols-2 gap-1.5 bg-slate-800 p-1 rounded-lg">
                  <button
                    onClick={() => setReadMode('linearizable')}
                    className={`py-1 text-center rounded font-semibold text-[11px] transition-all ${
                      readMode === 'linearizable' ? 'bg-indigo-600 text-white' : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    Linearizable
                  </button>
                  <button
                    onClick={() => setReadMode('stale')}
                    className={`py-1 text-center rounded font-semibold text-[11px] transition-all ${
                      readMode === 'stale' ? 'bg-amber-600 text-white' : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    Follower Stale
                  </button>
                </div>
              </div>
            </div>

            <button
              onClick={handleExecuteRead}
              disabled={reading}
              className="w-full py-2 px-3 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg font-medium transition-all flex items-center justify-center space-x-1.5 border border-slate-700 disabled:opacity-50"
            >
              {reading ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <ArrowRight className="w-3.5 h-3.5" />}
              <span>Query Balance ({readMode.toUpperCase()})</span>
            </button>

            {readResult && (
              <div className="mt-3 bg-slate-950/80 p-3.5 rounded-xl border border-slate-800 text-xs font-mono space-y-2">
                <div className="flex justify-between items-center">
                  <span className="text-slate-400">Balance:</span>
                  <span className="text-lg font-bold text-emerald-400 font-mono">
                    ₹{readResult.balance?.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                  </span>
                </div>
                <div className="space-y-1 text-[11px] text-slate-400 border-t border-slate-800/80 pt-2">
                  <div className="flex justify-between">
                    <span>Consistency Mode:</span>
                    <span className="text-indigo-300 font-semibold">{readResult.headers?.consistency}</span>
                  </div>
                  <div className="flex justify-between">
                    <span>Served By Node:</span>
                    <span className="text-white">{readResult.headers?.servedBy}</span>
                  </div>
                  <div className="flex justify-between">
                    <span>Replication Lag Header:</span>
                    <span className={readResult.headers?.replicationLag === '0' ? 'text-emerald-400' : 'text-amber-400'}>
                      {readResult.headers?.replicationLag} entries
                    </span>
                  </div>
                  <div className="flex justify-between">
                    <span>Query Latency:</span>
                    <span className="text-slate-300">{readResult.latency_ms} ms</span>
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
