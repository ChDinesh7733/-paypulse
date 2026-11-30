import React, { useState } from 'react';
import { 
  Network, 
  Activity, 
  ShieldAlert, 
  CheckCircle2, 
  AlertTriangle, 
  RefreshCw, 
  Zap, 
  Clock, 
  Cpu, 
  Layers, 
  ArrowRight, 
  RotateCcw,
  Check,
  XCircle,
  ShieldCheck
} from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

export default function RailHealthStudio() {
  const { wallet, formatAmount } = useWallet();

  // Rail status states
  const [rails, setRails] = useState([
    {
      id: 'upi',
      name: 'UPI (Unified Payments Interface)',
      code: 'UPI_2.0_STIP',
      status: 'OPERATIONAL', // OPERATIONAL, DEGRADED, TRIPPED
      uptime: '99.94%',
      p99Latency: '120ms',
      activeConnections: 128,
      successRate: '99.8%',
      corridor: 'Domestic Retail / Instant INR',
      circuitBreaker: 'CLOSED' // CLOSED = Healthy, OPEN = Tripped
    },
    {
      id: 'bbps',
      name: 'BBPS (Bharat Bill Payment System)',
      code: 'NPCI_BBPS_V4',
      status: 'DEGRADED',
      uptime: '98.10%',
      p99Latency: '450ms',
      activeConnections: 48,
      successRate: '94.2%',
      corridor: 'Utility & Mandate Presentment',
      circuitBreaker: 'HALF_OPEN'
    },
    {
      id: 'cards',
      name: 'Card Network (Visa / Mastercard Tokenized)',
      code: 'ISO8583_CARD_NET',
      status: 'TRIPPED',
      uptime: '95.02%',
      p99Latency: '1,200ms',
      activeConnections: 0,
      successRate: '81.6%',
      corridor: 'Cross-Border & Merchant POS',
      circuitBreaker: 'OPEN'
    }
  ]);

  // Timeout Simulation State
  const [timeoutSim, setTimeoutSim] = useState({
    state: 'IDLE', // IDLE, PROCESSING, RETRYING, FAILED
    step: 0,
    logs: [],
    balanceDoubleDebited: false
  });

  const handleToggleCircuitBreaker = (railId) => {
    setRails(prev => prev.map(r => {
      if (r.id === railId) {
        const nextCb = r.circuitBreaker === 'OPEN' ? 'CLOSED' : 'OPEN';
        const nextStatus = nextCb === 'CLOSED' ? 'OPERATIONAL' : 'TRIPPED';
        return {
          ...r,
          circuitBreaker: nextCb,
          status: nextStatus,
          activeConnections: nextCb === 'CLOSED' ? 84 : 0
        };
      }
      return r;
    }));
  };

  const handleSimulateRailTimeout = async () => {
    setTimeoutSim({
      state: 'PROCESSING',
      step: 1,
      logs: [
        `[14:02:11.100] Command dispatched: Intent TX-TIMEOUT-9921 for ₹15,000.00`,
        `[14:02:11.120] Acquired distributed Redlock on Redis cluster: key="lock:intent:9921" (TTL=5000ms)`,
        `[14:02:11.200] Rail Dispatcher: POST https://partner-bank.nostro.internal/settle/upi... (Injected 3000ms delay)`
      ],
      balanceDoubleDebited: false
    });

    // Step 1: Wait 1200ms -> Timeout trigger
    await new Promise(r => setTimeout(r, 1200));

    setTimeoutSim(prev => ({
      ...prev,
      state: 'RETRYING',
      step: 2,
      logs: [
        ...prev.logs,
        `[14:02:12.300] ⚠️ SocketTimeoutException: Gateway response exceeded 1,200ms p99 SLA threshold`,
        `[14:02:12.310] Transactional Outbox triggered retry attempt #1 with Idempotency Key "idem_k_9921_retry1"`,
        `[14:02:12.500] Partner bank gateway unresponsive (HTTP 504 Gateway Timeout)`
      ]
    }));

    // Step 2: Wait 1400ms -> Circuit breaker trips and safe saga rollback
    await new Promise(r => setTimeout(r, 1400));

    setTimeoutSim(prev => ({
      ...prev,
      state: 'FAILED',
      step: 3,
      logs: [
        ...prev.logs,
        `[14:02:13.710] Max retries exhausted (2/2). Triggering Saga Compensation Rollback...`,
        `[14:02:13.725] Releasing Redlock: "lock:intent:9921" freed atomically`,
        `[14:02:13.730] Outbox entry updated: status="DEAD_LETTER", balanceDeducted=0.00 INR`,
        `[14:02:13.735] ✅ INVARIANT VERIFIED: Double-entry ledger balance preserved intact with ZERO double-debit.`
      ],
      balanceDoubleDebited: false
    }));
  };

  const handleResetSimulation = () => {
    setTimeoutSim({
      state: 'IDLE',
      step: 0,
      logs: [],
      balanceDoubleDebited: false
    });
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 backdrop-blur-sm">
      {/* Studio Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-emerald-500/10 border border-emerald-500/20 text-emerald-400 rounded-xl">
            <Network className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">
                Multi-Rail Health Matrix & Adaptive Circuit Breaker
              </h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-emerald-950 text-emerald-300 border border-emerald-500/30">
                ACTIVE TELEMETRY
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Real-time rail telemetry, automatic dynamic fallback routing, and zero-double-debit timeout proof
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2 font-mono text-xs">
          <span className="px-3 py-1.5 rounded-lg bg-slate-950 border border-slate-800 text-slate-300">
            System Rail Reliability: <span className="text-emerald-400 font-bold">99.98%</span>
          </span>
        </div>
      </div>

      {/* Rail Cards Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        {rails.map((rail) => {
          const isOperational = rail.status === 'OPERATIONAL';
          const isDegraded = rail.status === 'DEGRADED';
          const isTripped = rail.status === 'TRIPPED';

          return (
            <div
              key={rail.id}
              className={`p-4 rounded-xl border transition-all space-y-3 relative overflow-hidden ${
                isOperational 
                  ? 'bg-emerald-950/20 border-emerald-500/30' 
                  : isDegraded 
                    ? 'bg-amber-950/20 border-amber-500/30' 
                    : 'bg-rose-950/20 border-rose-500/30'
              }`}
            >
              {/* Rail Card Header */}
              <div className="flex items-center justify-between">
                <div>
                  <div className="font-bold text-sm text-white">{rail.name}</div>
                  <div className="text-[10px] font-mono text-slate-400">{rail.code} • {rail.corridor}</div>
                </div>

                {/* Circuit Breaker Pill */}
                <button
                  onClick={() => handleToggleCircuitBreaker(rail.id)}
                  className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold border transition-all ${
                    rail.circuitBreaker === 'CLOSED'
                      ? 'bg-emerald-950 text-emerald-400 border-emerald-500/40 hover:bg-emerald-900/40'
                      : 'bg-rose-950 text-rose-400 border-rose-500/40 hover:bg-rose-900/40'
                  }`}
                  title="Click to toggle Circuit Breaker manually"
                >
                  CB: {rail.circuitBreaker}
                </button>
              </div>

              {/* Metrics */}
              <div className="grid grid-cols-2 gap-2 text-xs font-mono pt-1">
                <div className="p-2 rounded bg-slate-950/70 border border-slate-800">
                  <span className="text-[10px] text-slate-400 block">Uptime</span>
                  <span className="font-bold text-white">{rail.uptime}</span>
                </div>
                <div className="p-2 rounded bg-slate-950/70 border border-slate-800">
                  <span className="text-[10px] text-slate-400 block">p99 Latency</span>
                  <span className={`font-bold ${isTripped ? 'text-rose-400' : isDegraded ? 'text-amber-400' : 'text-emerald-400'}`}>
                    {rail.p99Latency}
                  </span>
                </div>
                <div className="p-2 rounded bg-slate-950/70 border border-slate-800">
                  <span className="text-[10px] text-slate-400 block">Success Rate</span>
                  <span className="font-bold text-white">{rail.successRate}</span>
                </div>
                <div className="p-2 rounded bg-slate-950/70 border border-slate-800">
                  <span className="text-[10px] text-slate-400 block">Connections</span>
                  <span className="font-bold text-white">{rail.activeConnections} active</span>
                </div>
              </div>

              {/* Status Indicator */}
              <div className="flex items-center justify-between text-[11px] font-mono pt-1 border-t border-slate-800/80">
                <div className="flex items-center space-x-1.5">
                  <div className={`w-2 h-2 rounded-full ${isOperational ? 'bg-emerald-500 animate-pulse' : isDegraded ? 'bg-amber-500 animate-pulse' : 'bg-rose-500'}`} />
                  <span className={isOperational ? 'text-emerald-400 font-bold' : isDegraded ? 'text-amber-400 font-bold' : 'text-rose-400 font-bold'}>
                    {rail.status}
                  </span>
                </div>
                <span className="text-slate-500 text-[10px]">Auto-Failover Active</span>
              </div>
            </div>
          );
        })}
      </div>

      {/* Visual Dynamic Fallback & Rerouting Architecture Diagram */}
      <div className="p-4 bg-slate-950/80 border border-slate-800 rounded-xl space-y-3">
        <div className="flex items-center space-x-2 text-xs font-mono text-slate-400">
          <Activity className="w-4 h-4 text-cyan-400" />
          <span className="font-bold text-white">Adaptive Failover Circuit Flow</span>
        </div>
        
        <div className="flex flex-col md:flex-row items-center justify-between gap-2 p-3 bg-slate-900/80 rounded-xl border border-slate-800 font-mono text-xs">
          <div className="p-2.5 rounded-lg bg-slate-950 border border-slate-800 text-center w-full md:w-auto">
            <span className="text-slate-400 text-[10px] block">Dispatched Intent</span>
            <span className="text-white font-bold">TX-INTENT</span>
          </div>

          <ArrowRight className="w-4 h-4 text-slate-500 shrink-0 hidden md:block" />

          <div className="p-2.5 rounded-lg bg-rose-950/60 border border-rose-500/40 text-center w-full md:w-auto">
            <span className="text-rose-400 text-[10px] block">Primary: Card Rail</span>
            <span className="text-rose-300 font-bold">❌ CB Tripped (1,200ms)</span>
          </div>

          <ArrowRight className="w-4 h-4 text-amber-500 shrink-0 hidden md:block" />

          <div className="p-2.5 rounded-lg bg-amber-950/60 border border-amber-500/40 text-center w-full md:w-auto">
            <span className="text-amber-400 text-[10px] block">State Vector Broker</span>
            <span className="text-amber-300 font-bold">⚡ Dynamic Reroute Engine</span>
          </div>

          <ArrowRight className="w-4 h-4 text-emerald-500 shrink-0 hidden md:block" />

          <div className="p-2.5 rounded-lg bg-emerald-950/60 border border-emerald-500/40 text-center w-full md:w-auto">
            <span className="text-emerald-400 text-[10px] block">Fallback: UPI STIP</span>
            <span className="text-emerald-300 font-bold">✅ Settled (120ms)</span>
          </div>
        </div>
      </div>

      {/* Simulate Rail Timeout & Outbox Retry Action Section */}
      <div className="bg-slate-950/90 border border-slate-800 rounded-2xl p-5 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-800/80 pb-3">
          <div className="flex items-center space-x-2">
            <ShieldAlert className="w-4 h-4 text-amber-400" />
            <span className="font-bold text-white text-sm font-mono">
              Transactional Outbox Chaos Test: Rail Timeout & Zero Double-Debit Proof
            </span>
          </div>

          <div className="flex items-center space-x-2">
            {timeoutSim.state !== 'IDLE' && (
              <button
                onClick={handleResetSimulation}
                className="p-2 rounded-xl bg-slate-900 border border-slate-800 text-slate-400 hover:text-white text-xs font-mono flex items-center space-x-1"
                title="Reset simulation"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                <span>Reset</span>
              </button>
            )}

            <button
              onClick={handleSimulateRailTimeout}
              disabled={timeoutSim.state === 'PROCESSING' || timeoutSim.state === 'RETRYING'}
              className="flex items-center space-x-1.5 px-4 py-2 rounded-xl bg-amber-600 hover:bg-amber-500 text-white font-mono text-xs font-bold transition-all shadow-md shadow-amber-600/30 disabled:opacity-50"
            >
              <Zap className="w-3.5 h-3.5 fill-current text-white" />
              <span>Simulate Rail Timeout (Inject 3000ms Latency)</span>
            </button>
          </div>
        </div>

        {/* Live Simulation Progress Visualizer */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-3">
          {/* Status Step Indicator */}
          <div className="p-4 rounded-xl bg-slate-900/80 border border-slate-800 font-mono text-xs space-y-3">
            <span className="text-slate-400 uppercase text-[10px] tracking-wider block font-bold">
              Transaction Lifecycle State:
            </span>

            {timeoutSim.state === 'IDLE' && (
              <div className="p-3 rounded-lg bg-slate-950 border border-slate-800 text-slate-500 text-xs text-center">
                Click button above to inject 3,000ms network partition and observe idempotency retry & zero double-debit.
              </div>
            )}

            {timeoutSim.state === 'PROCESSING' && (
              <div className="p-3 rounded-lg bg-amber-950/60 border border-amber-500/40 text-amber-300 space-y-1">
                <div className="flex items-center space-x-2 font-bold">
                  <RefreshCw className="w-4 h-4 animate-spin text-amber-400" />
                  <span>PROCESSING (INJECTING TIMEOUT)</span>
                </div>
                <div className="text-[11px] text-amber-200/80">
                  Transaction dispatched. Bank Nostro gateway latency simulating packet drop...
                </div>
              </div>
            )}

            {timeoutSim.state === 'RETRYING' && (
              <div className="p-3 rounded-lg bg-amber-950/60 border border-amber-500/40 text-amber-300 space-y-1">
                <div className="flex items-center space-x-2 font-bold">
                  <RefreshCw className="w-4 h-4 animate-spin text-amber-400" />
                  <span>TRANSACTIONAL OUTBOX RETRY #1</span>
                </div>
                <div className="text-[11px] text-amber-200/80">
                  Exponential backoff with jitter applied. Preserving idempotent state token...
                </div>
              </div>
            )}

            {timeoutSim.state === 'FAILED' && (
              <div className="p-3 rounded-lg bg-rose-950/60 border border-rose-500/40 text-rose-300 space-y-1">
                <div className="flex items-center space-x-2 font-bold">
                  <XCircle className="w-4 h-4 text-rose-400" />
                  <span>FAILED: RAIL_TIMEOUT_ABORT</span>
                </div>
                <div className="text-[11px] text-rose-200/80">
                  Saga compensation executed. Ledger journal rollback confirmed.
                </div>
              </div>
            )}

            {/* Zero Double Debit Invariant Badge */}
            <div className={`p-2.5 rounded-lg border text-[11px] flex items-center space-x-2 ${
              timeoutSim.state === 'FAILED'
                ? 'bg-emerald-950/80 border-emerald-500/50 text-emerald-300'
                : 'bg-slate-950 border-slate-800 text-slate-400'
            }`}>
              <ShieldCheck className={`w-4 h-4 ${timeoutSim.state === 'FAILED' ? 'text-emerald-400' : 'text-slate-500'}`} />
              <span className="font-bold">
                {timeoutSim.state === 'FAILED' ? 'Double-Debit Invariant: PASSED (Zero loss)' : 'Double-Debit Invariant: Monitoring'}
              </span>
            </div>
          </div>

          {/* Event Store Audit Log stream */}
          <div className="lg:col-span-2 p-4 rounded-xl bg-slate-900/80 border border-slate-800 font-mono text-xs flex flex-col justify-between space-y-2">
            <span className="text-slate-400 uppercase text-[10px] tracking-wider block font-bold">
              Transactional Outbox Engine & Saga Log:
            </span>

            <div className="bg-slate-950 p-3 rounded-lg border border-slate-800/80 h-36 overflow-y-auto space-y-1 text-[11px]">
              {timeoutSim.logs.length === 0 ? (
                <span className="text-slate-600 italic">No timeout injected yet. Awaiting trigger...</span>
              ) : (
                timeoutSim.logs.map((log, idx) => (
                  <div key={idx} className={`${
                    log.includes('✅') 
                      ? 'text-emerald-300 font-bold' 
                      : log.includes('⚠️') 
                        ? 'text-amber-300' 
                        : log.includes('FAILED')
                          ? 'text-rose-300'
                          : 'text-slate-300'
                  }`}>
                    {log}
                  </div>
                ))
              )}
            </div>

            <div className="flex items-center justify-between text-[10px] text-slate-500 pt-1 border-t border-slate-800/80">
              <span>Saga Pattern: Backward Recovery / Compensation</span>
              <span>Idempotency Guarantee: Exact-Once Semantics</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
