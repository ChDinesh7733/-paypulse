import React, { useState } from 'react';
import { 
  Globe, Server, ShieldAlert, CheckCircle2, AlertTriangle, Zap, 
  RefreshCw, Network, Layers, Activity, Wifi, WifiOff, Terminal, Check
} from 'lucide-react';

export default function MultiRegionConsensusSimulator() {
  const [isPartitioned, setIsPartitioned] = useState(false);
  const [isOutage, setIsOutage] = useState(false);
  const [term, setTerm] = useState(42);
  const [isProcessing, setIsProcessing] = useState(false);
  const [activeLeader, setActiveLeader] = useState('us-east-1');
  const [logs, setLogs] = useState([
    '[11:34:02 UTC] Cluster initialized under Raft Term 42. Active leader: us-east-1 with 3/3 quorum.',
    '[11:34:05 UTC] Synchronous cross-region replication established between us-east-1 and eu-central-1 (18.2ms RTT).',
    '[11:34:08 UTC] ap-southeast-1 registered as active lightweight quorum witness tie-breaker node.',
    '[11:34:12 UTC] Raft heartbeat acknowledged across all 3 nodes. RPO=0.0s, RTO=2.8s.'
  ]);

  const addLog = (msg) => {
    const time = new Date().toLocaleTimeString();
    setLogs(prev => [`[${time} UTC] ${msg}`, ...prev.slice(0, 8)]);
  };

  // Sever Transatlantic Partition
  const handlePartition = () => {
    setIsProcessing(true);
    setTimeout(() => {
      setIsPartitioned(true);
      const newTerm = term + 1;
      setTerm(newTerm);
      setActiveLeader('eu-central-1');
      addLog(`NETWORK PARTITION: us-east-1 severed (1/3 votes < Quorum threshold 2). Minority partition fenced from writes (STONITH).`);
      addLog(`RAFT ELECTION: eu-central-1 secured majority quorum (2/3 votes) with ap-southeast-1. Term incremented to ${newTerm}. Leader promoted to eu-central-1.`);
      setIsProcessing(false);
    }, 600);
  };

  // Heal Transatlantic Partition
  const handleHeal = () => {
    setIsProcessing(true);
    setTimeout(() => {
      setIsPartitioned(false);
      setIsOutage(false);
      addLog(`PARTITION HEALED: Transatlantic fiber re-connected. us-east-1 observed higher Term ${term}, stepped down to synchronized follower.`);
      addLog(`Cluster re-converged: 3/3 quorum active with zero data loss (RPO=0s).`);
      setIsProcessing(false);
    }, 500);
  };

  // Simulate us-east-1 Outage
  const handleOutage = () => {
    setIsProcessing(true);
    setTimeout(() => {
      setIsOutage(true);
      const newTerm = term + 1;
      setTerm(newTerm);
      setActiveLeader('eu-central-1');
      addLog(`DISASTER RECOVERY: us-east-1 datacenter uncontactable. Automated Raft election completed in 2.8s.`);
      addLog(`LEADER PROMOTION: eu-central-1 promoted to Primary Leader with ap-southeast-1 witness quorum. RPO=0s achieved.`);
      setIsProcessing(false);
    }, 700);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-900 via-indigo-950/20 to-slate-900">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center space-x-2">
              <span className="px-2.5 py-0.5 rounded text-[11px] font-mono font-semibold bg-indigo-500/20 text-indigo-400 border border-indigo-500/30 flex items-center gap-1.5">
                <Network className="w-3 h-3" /> MULTI-REGION HIGH AVAILABILITY & DR
              </span>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-cyan-500/20 text-cyan-300 border border-cyan-500/30">
                RAFT TERM: {term}
              </span>
            </div>
            <h2 className="text-xl font-bold text-white flex items-center gap-2">
              Multi-Region Active-Active DR Consensus & Raft Quorum Fencing
            </h2>
            <p className="text-xs text-slate-400 max-w-3xl leading-relaxed">
              Synchronous cross-region replication (RPO=0s, RTO &lt; 3s), majority quorum consensus ($N/2 + 1$ votes), 
              automated split-brain network partition simulator, and STONITH minority fencing.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {!isPartitioned && !isOutage && (
              <>
                <button
                  onClick={handlePartition}
                  disabled={isProcessing}
                  className="px-3.5 py-2 bg-rose-500/20 hover:bg-rose-500/30 text-rose-300 border border-rose-500/40 rounded-lg text-xs font-semibold flex items-center gap-1.5 cursor-pointer transition-all"
                >
                  <WifiOff className="w-3.5 h-3.5" /> Sever Transatlantic Link
                </button>
                <button
                  onClick={handleOutage}
                  disabled={isProcessing}
                  className="px-3 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                >
                  <AlertTriangle className="w-3.5 h-3.5 text-amber-400" /> Simulate us-east-1 Outage
                </button>
              </>
            )}

            {(isPartitioned || isOutage) && (
              <button
                onClick={handleHeal}
                disabled={isProcessing}
                className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-semibold flex items-center gap-1.5 shadow-lg shadow-emerald-600/20 cursor-pointer animate-pulse transition-all"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${isProcessing ? 'animate-spin' : ''}`} />
                Heal Network Partition & Re-converge
              </button>
            )}
          </div>
        </div>
      </div>

      <div className="p-6 space-y-6">
        {/* Status Callout Banner */}
        <div className={`p-4 rounded-lg border flex flex-col md:flex-row items-start md:items-center justify-between gap-3 ${
          isPartitioned
            ? 'bg-amber-950/20 border-amber-500/40'
            : isOutage
            ? 'bg-rose-950/20 border-rose-500/40'
            : 'bg-emerald-950/20 border-emerald-500/40'
        }`}>
          <div className="flex items-center gap-3">
            <div className={`p-2 rounded-lg ${
              isPartitioned ? 'bg-amber-500/20' : isOutage ? 'bg-rose-500/20' : 'bg-emerald-500/20'
            }`}>
              {isPartitioned ? (
                <WifiOff className="w-5 h-5 text-amber-400" />
              ) : isOutage ? (
                <AlertTriangle className="w-5 h-5 text-rose-400" />
              ) : (
                <CheckCircle2 className="w-5 h-5 text-emerald-400" />
              )}
            </div>
            <div>
              <div className={`text-xs font-bold font-mono ${
                isPartitioned ? 'text-amber-400' : isOutage ? 'text-rose-400' : 'text-emerald-400'
              }`}>
                {isPartitioned
                  ? 'NETWORK PARTITION ACTIVE: Transatlantic Link Severed (Minority Fenced)'
                  : isOutage
                  ? 'CATASTROPHIC OUTAGE: us-east-1 Offline (Automated Failover to eu-central-1)'
                  : 'GLOBAL CLUSTER HEALTHY: 3/3 Quorum Votes Achieved (Zero Split-Brain)'}
              </div>
              <div className="text-[11px] text-slate-300 font-sans mt-0.5">
                {isPartitioned
                  ? 'us-east-1 isolated in minority partition (1 vote < 2 threshold). STONITH fencing applied to prevent split-brain writes. Active leader promoted to eu-central-1 (2/3 majority).'
                  : isOutage
                  ? 'Raft election succeeded in 2.8s. All client traffic re-routed to Frankfurt standby cluster with zero committed data loss (RPO=0s).'
                  : 'Synchronous cross-region replication active across N. Virginia, Frankfurt, and Singapore tie-breaker witness node.'}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-4 text-xs font-mono">
            <div><span className="text-slate-400">RPO:</span> <span className="text-emerald-400 font-bold">0.0s (Zero Loss)</span></div>
            <div><span className="text-slate-400">RTO:</span> <span className="text-indigo-400 font-bold">&lt; 2.8s</span></div>
            <div><span className="text-slate-400">Quorum:</span> <span className="text-emerald-400 font-bold">{isPartitioned || isOutage ? '2/3 Majority' : '3/3 Full'}</span></div>
          </div>
        </div>

        {/* 3 Regional Nodes Cards */}
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {/* Node 1: US East */}
          <div className={`border rounded-lg p-5 space-y-3 transition-all ${
            isOutage 
              ? 'bg-rose-950/20 border-rose-500/50' 
              : isPartitioned 
              ? 'bg-amber-950/20 border-amber-500/50 shadow-lg shadow-amber-500/10' 
              : activeLeader === 'us-east-1' 
              ? 'bg-indigo-950/20 border-indigo-500/50 shadow-lg shadow-indigo-500/10' 
              : 'bg-slate-950/60 border-slate-800'
          }`}>
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="text-lg">🇺🇸</span>
                <div>
                  <div className="text-xs font-bold text-white">N. Virginia (US East)</div>
                  <div className="text-[10px] font-mono text-slate-400">us-east-1 &bull; 5 Pods</div>
                </div>
              </div>
              <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                isOutage
                  ? 'bg-rose-500/20 text-rose-400 border border-rose-500/40'
                  : isPartitioned
                  ? 'bg-amber-500/20 text-amber-400 border border-amber-500/40'
                  : activeLeader === 'us-east-1'
                  ? 'bg-indigo-500/20 text-indigo-300 border border-indigo-500/40'
                  : 'bg-slate-800 text-slate-400'
              }`}>
                {isOutage ? 'OFFLINE' : isPartitioned ? 'FENCED (READ-ONLY)' : activeLeader === 'us-east-1' ? 'ACTIVE LEADER' : 'FOLLOWER'}
              </span>
            </div>

            <div className="space-y-1.5 font-mono text-xs pt-2 border-t border-slate-800/60">
              <div className="flex items-center justify-between text-slate-400">
                <span>Raft Role:</span>
                <span className="text-white font-bold">{isOutage ? 'FAILED' : isPartitioned ? 'MINORITY FOLLOWER' : activeLeader === 'us-east-1' ? 'LEADER (PRIMARY)' : 'FOLLOWER'}</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Replication Lag:</span>
                <span className={isOutage ? 'text-rose-400' : isPartitioned ? 'text-amber-400' : 'text-emerald-400'}>
                  {isOutage ? 'INF (Unreachable)' : isPartitioned ? 'SEVERED (18ms frozen)' : '0ms (Primary Master)'}
                </span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Quorum Status:</span>
                <span className={isPartitioned || isOutage ? 'text-rose-400' : 'text-emerald-400'}>
                  {isOutage ? '0/3 (No Vote)' : isPartitioned ? '1/3 (Minority Isolated)' : '1/3 Active Vote'}
                </span>
              </div>
            </div>
          </div>

          {/* Node 2: EU Central */}
          <div className={`border rounded-lg p-5 space-y-3 transition-all ${
            activeLeader === 'eu-central-1'
              ? 'bg-emerald-950/20 border-emerald-500/50 shadow-lg shadow-emerald-500/10'
              : 'bg-slate-950/60 border-slate-800'
          }`}>
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="text-lg">🇩🇪</span>
                <div>
                  <div className="text-xs font-bold text-white">Frankfurt (EU Central)</div>
                  <div className="text-[10px] font-mono text-slate-400">eu-central-1 &bull; 5 Pods</div>
                </div>
              </div>
              <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                activeLeader === 'eu-central-1'
                  ? 'bg-emerald-500/20 text-emerald-400 border border-emerald-500/40 animate-pulse'
                  : 'bg-slate-800 text-slate-400'
              }`}>
                {activeLeader === 'eu-central-1' ? 'PROMOTED LEADER' : 'SYNC FOLLOWER'}
              </span>
            </div>

            <div className="space-y-1.5 font-mono text-xs pt-2 border-t border-slate-800/60">
              <div className="flex items-center justify-between text-slate-400">
                <span>Raft Role:</span>
                <span className="text-white font-bold">{activeLeader === 'eu-central-1' ? 'LEADER (ACTIVE WRITE)' : 'FOLLOWER (HOT STANDBY)'}</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Replication Lag:</span>
                <span className="text-emerald-400 font-bold">{activeLeader === 'eu-central-1' ? '0ms (New Master)' : '18.2ms RTT'}</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Quorum Status:</span>
                <span className="text-emerald-400 font-bold">1/3 Active Vote (Part of Majority)</span>
              </div>
            </div>
          </div>

          {/* Node 3: AP Southeast */}
          <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-5 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="text-lg">🇸🇬</span>
                <div>
                  <div className="text-xs font-bold text-white">Singapore (AP Witness)</div>
                  <div className="text-[10px] font-mono text-slate-400">ap-southeast-1 &bull; 1 Pod</div>
                </div>
              </div>
              <span className="px-2 py-0.5 rounded bg-cyan-500/20 text-cyan-300 font-mono text-[10px] font-bold border border-cyan-500/40">
                WITNESS NODE
              </span>
            </div>

            <div className="space-y-1.5 font-mono text-xs pt-2 border-t border-slate-800/60">
              <div className="flex items-center justify-between text-slate-400">
                <span>Raft Role:</span>
                <span className="text-white font-bold">VOTING WITNESS (TIE-BREAKER)</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Replication Lag:</span>
                <span className="text-slate-300">64.5ms RTT</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Quorum Status:</span>
                <span className="text-emerald-400 font-bold">1/3 Active Vote (Casts Tie-Breaker)</span>
              </div>
            </div>
          </div>
        </div>

        {/* Live Raft Consensus Audit Feed */}
        <div className="bg-slate-950 border border-slate-800 rounded-lg p-4 font-mono text-xs space-y-2">
          <div className="flex items-center justify-between text-slate-400 text-[11px] border-b border-slate-800 pb-1.5">
            <span className="flex items-center gap-2 text-indigo-400 font-bold">
              <Terminal className="w-3.5 h-3.5" />
              Live Raft Consensus & STONITH Fencing Audit Log
            </span>
            <span className="text-slate-500">Heartbeat: 150ms Interval</span>
          </div>

          <div className="space-y-1 text-slate-300 max-h-48 overflow-y-auto scrollbar-thin leading-relaxed">
            {logs.map((log, idx) => (
              <div key={idx} className={idx === 0 ? 'text-indigo-300 font-bold' : 'text-slate-400'}>
                {log}
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
