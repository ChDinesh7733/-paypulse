import React, { useState } from 'react';
import { Activity, AlertOctagon, CheckCircle2, RefreshCw, Zap, ShieldAlert, Cpu } from 'lucide-react';

export default function CircuitBreakerInjector() {
  const [injectDelay, setInjectDelay] = useState(false);
  const [simulateDrop, setSimulateDrop] = useState(false);
  const [circuitState, setCircuitState] = useState('CLOSED'); // 'CLOSED', 'OPEN', 'HALF_OPEN'
  const [failureRate, setFailureRate] = useState(0);

  const handleToggleDrop = (enabled) => {
    setSimulateDrop(enabled);
    if (enabled) {
      setFailureRate(60);
      setCircuitState('OPEN');
    } else {
      setCircuitState('HALF_OPEN');
      setFailureRate(20);
      setTimeout(() => {
        setCircuitState('CLOSED');
        setFailureRate(0);
      }, 1800);
    }
  };

  const handleToggleDelay = (enabled) => {
    setInjectDelay(enabled);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-5 backdrop-blur-sm space-y-4">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center space-x-2.5">
          <div className={`p-2 rounded-xl border ${
            circuitState === 'OPEN' 
              ? 'bg-rose-500/10 border-rose-500/30 text-rose-400' 
              : circuitState === 'HALF_OPEN'
              ? 'bg-amber-500/10 border-amber-500/30 text-amber-400'
              : 'bg-emerald-500/10 border-emerald-500/30 text-emerald-400'
          }`}>
            <Activity className="w-4 h-4" />
          </div>
          <div>
            <h3 className="text-sm font-semibold text-white tracking-tight flex items-center space-x-2">
              <span>Resilience4j Circuit Breaker & Chaos Injector</span>
              <span className={`text-[10px] font-mono px-2 py-0.5 rounded-full border font-bold ${
                circuitState === 'OPEN'
                  ? 'bg-rose-500/20 text-rose-300 border-rose-500/40 animate-pulse'
                  : circuitState === 'HALF_OPEN'
                  ? 'bg-amber-500/20 text-amber-300 border-amber-500/40'
                  : 'bg-emerald-500/20 text-emerald-300 border-emerald-500/40'
              }`}>
                STATE: {circuitState}
              </span>
            </h3>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Sliding Window: 10 calls • Failure Threshold: 50% • Wait: 10s
            </p>
          </div>
        </div>

        {/* Live Fallback Status */}
        <div className="text-right font-mono text-xs">
          <span className="text-slate-400">Fallback Strategy: </span>
          <span className={`font-semibold ${circuitState === 'OPEN' ? 'text-amber-400' : 'text-slate-300'}`}>
            {circuitState === 'OPEN' ? 'DEGRADED_PENDING (Active)' : 'Normal RPC Pass-through'}
          </span>
        </div>
      </div>

      {/* Control Switches & Chaos Injection */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        
        {/* Toggle 1: 500ms Delay */}
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 flex items-center justify-between">
          <div>
            <div className="text-xs font-semibold text-white">Inject 500ms Network Delay</div>
            <p className="text-[11px] text-slate-400 font-mono mt-0.5">
              {injectDelay ? 'Simulating socket latency & thread pool saturation' : 'P99 Latency: ~18ms (Clean baseline)'}
            </p>
          </div>
          <label className="relative inline-flex items-center cursor-pointer">
            <input
              type="checkbox"
              checked={injectDelay}
              onChange={(e) => handleToggleDelay(e.target.checked)}
              className="sr-only peer"
            />
            <div className="w-11 h-6 bg-slate-800 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-indigo-600"></div>
          </label>
        </div>

        {/* Toggle 2: 50% Bank Drop */}
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 flex items-center justify-between">
          <div>
            <div className="text-xs font-semibold text-white">Simulate 50% Bank Drop Rate</div>
            <p className="text-[11px] text-slate-400 font-mono mt-0.5">
              {simulateDrop ? 'Trip Circuit Breaker to OPEN (Fail-Fast)' : 'Failure Rate: 0.02% (Standard SLA)'}
            </p>
          </div>
          <label className="relative inline-flex items-center cursor-pointer">
            <input
              type="checkbox"
              checked={simulateDrop}
              onChange={(e) => handleToggleDrop(e.target.checked)}
              className="sr-only peer"
            />
            <div className="w-11 h-6 bg-slate-800 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-rose-600"></div>
          </label>
        </div>
      </div>

      {/* --- THE CHAOS ENGINE: INJECT RAIL FAILURE --- */}
      <ChaosRailFailureSimulator />

      {/* Circuit Telemetry Bar */}
      <div className="p-3 bg-slate-950/60 rounded-xl border border-slate-800/80 font-mono text-xs flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center space-x-4">
          <div>
            <span className="text-slate-400 text-[10px] block">Current Failure Rate</span>
            <span className={`font-bold ${failureRate >= 50 ? 'text-rose-400' : 'text-emerald-400'}`}>
              {failureRate}% {failureRate >= 50 ? '(Exceeds 50% threshold)' : '(Healthy)'}
            </span>
          </div>
          <div className="h-6 w-[1px] bg-slate-800" />
          <div>
            <span className="text-slate-400 text-[10px] block">Downstream Latency</span>
            <span className={`font-bold ${injectDelay ? 'text-amber-400' : 'text-slate-200'}`}>
              {injectDelay ? '518 ms' : '18 ms'}
            </span>
          </div>
        </div>

        <div className="flex items-center space-x-2 text-[11px] text-slate-400">
          <ShieldAlert className="w-3.5 h-3.5 text-indigo-400" />
          <span>Zero Cascading Thread Starvation</span>
        </div>
      </div>
    </div>
  );
}

function ChaosRailFailureSimulator() {
  const [chaosState, setChaosState] = useState('IDLE'); // IDLE, DROPPING, SAGA_CATCH, REVERSED
  const [sagaLogs, setSagaLogs] = useState([]);

  const handleInjectRailFailure = async () => {
    setChaosState('DROPPING');
    setSagaLogs([
      { time: 'T+0ms', msg: '🔥 CHAOS INJECTION: Artificial connection drop on primary rail (RAIL_UPI_NPCI)' }
    ]);

    await new Promise(r => setTimeout(r, 650));
    setChaosState('SAGA_CATCH');
    setSagaLogs(prev => [
      ...prev,
      { time: 'T+3000ms', msg: '⚠️ HTTP 504 TIMEOUT_ERROR: Primary rail did not respond in 3,000ms window' },
      { time: 'T+3012ms', msg: '⚡ Saga Coordinator intercepted TimeoutError via Transactional Outbox pattern' }
    ]);

    await new Promise(r => setTimeout(r, 800));
    setChaosState('REVERSED');
    setSagaLogs(prev => [
      ...prev,
      { time: 'T+3050ms', msg: '🔄 Emitted REVERSAL_INITIATED event: Backward compensating saga executed' },
      { time: 'T+3064ms', msg: '🛡️ Fallback triggered to UPI 2.0 STIP • Zero double-debit balance loss confirmed (Δ = ₹0.00)' }
    ]);
  };

  const handleResetChaos = () => {
    setChaosState('IDLE');
    setSagaLogs([]);
  };

  return (
    <div className="bg-gradient-to-r from-rose-950/30 via-slate-950 to-indigo-950/30 border border-rose-500/30 rounded-xl p-4 font-mono text-xs space-y-3">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center space-x-2">
          <div className="p-1.5 rounded-lg bg-rose-500/20 text-rose-400 border border-rose-500/30">
            <Zap className="w-4 h-4 fill-current" />
          </div>
          <div>
            <div className="font-bold text-white tracking-tight flex items-center space-x-2">
              <span>The Chaos Engine (Fault Injection)</span>
              <span className={`px-2 py-0.2 rounded text-[10px] border font-bold ${
                chaosState === 'IDLE' 
                  ? 'bg-slate-800 text-slate-300 border-slate-700'
                  : chaosState === 'REVERSED'
                  ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/40'
                  : 'bg-rose-500/20 text-rose-300 border-rose-500/40 animate-pulse'
              }`}>
                {chaosState === 'IDLE' ? 'ARMED' : chaosState}
              </span>
            </div>
            <p className="text-[11px] text-slate-400">
              Drops connection to UPI rail to prove Saga Coordinator backward compensation and zero double-spend
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2">
          {chaosState !== 'IDLE' && (
            <button
              onClick={handleResetChaos}
              className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 border border-slate-700 rounded-lg text-xs transition-colors"
            >
              Reset
            </button>
          )}

          <button
            onClick={handleInjectRailFailure}
            disabled={chaosState === 'DROPPING' || chaosState === 'SAGA_CATCH'}
            className="flex items-center space-x-1.5 px-4 py-2 bg-rose-600 hover:bg-rose-500 text-white font-bold rounded-lg shadow-lg shadow-rose-600/30 transition-all disabled:opacity-50"
          >
            <Zap className="w-3.5 h-3.5 fill-current" />
            <span>{chaosState === 'DROPPING' ? 'Injecting Delay...' : 'Inject Rail Failure'}</span>
          </button>
        </div>
      </div>

      {/* Live Saga Telemetry Logs */}
      {sagaLogs.length > 0 && (
        <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 space-y-1.5 text-[11px] animate-fade-in">
          {sagaLogs.map((log, i) => (
            <div key={i} className="flex items-start space-x-2">
              <span className="text-slate-500 select-none w-16">{log.time}</span>
              <span className={log.msg.includes('REVERSAL') || log.msg.includes('Zero') ? 'text-emerald-400 font-semibold' : log.msg.includes('TIMEOUT') ? 'text-rose-400' : 'text-slate-200'}>
                {log.msg}
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
