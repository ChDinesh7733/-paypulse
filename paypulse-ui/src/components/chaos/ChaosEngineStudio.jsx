import React, { useState } from 'react';
import { 
  Flame, 
  Activity, 
  AlertOctagon, 
  ShieldAlert, 
  CheckCircle2, 
  RefreshCw, 
  Zap, 
  Cpu, 
  Terminal, 
  SlidersHorizontal,
  RotateCcw,
  ServerOff
} from 'lucide-react';

export default function ChaosEngineStudio() {
  const [faults, setFaults] = useState({
    latencyInjection: false,
    lockContention: false,
    sagaStepFailure: false,
    nodeCrash: false,
    kafkaPoisonPill: false
  });

  const [logs, setLogs] = useState([
    { id: 1, time: '18:40:02', level: 'INFO', msg: 'Chaos Engine Daemon Initialized. 5 Fault Injectors Armed.' },
    { id: 2, time: '18:40:05', level: 'SYSTEM', msg: 'Baseline cluster telemetry healthy: 3 Kafka partitions, 2 Wallet replicas, Redis Redlock active.' }
  ]);

  const addLog = (level, msg) => {
    setLogs(prev => [
      { id: Date.now(), time: new Date().toLocaleTimeString(), level, msg },
      ...prev.slice(0, 30)
    ]);
  };

  const toggleFault = (key, name) => {
    const isEnabling = !faults[key];
    setFaults(prev => ({ ...prev, [key]: isEnabling }));

    if (isEnabling) {
      addLog('WARN', `CHAOS INJECTED [${name}]: Simulating failure condition...`);
      setTimeout(() => {
        if (key === 'latencyInjection') {
          addLog('RECOVERY', 'Resilience4j TimeLimiter activated: 850ms latency throttled. Fast-fail fallback invoked.');
        } else if (key === 'lockContention') {
          addLog('RECOVERY', 'Redlock Mutex Contention: Thread lock timeout handled. 409 Conflict returned. 0 deadlocks.');
        } else if (key === 'sagaStepFailure') {
          addLog('RECOVERY', 'SAGA STEP 3 FAILED: Orchestrator triggered automated compensating debit rollback. 100% funds restored.');
        } else if (key === 'nodeCrash') {
          addLog('RECOVERY', 'Node wallet-service-02 marked UNHEALTHY: Gateway rerouted 100% traffic to replica in 14ms.');
        } else if (key === 'kafkaPoisonPill') {
          addLog('RECOVERY', 'Dead Letter Queue (DLQ): Poison pill event diverted to payment-events-dlq. Consumer partition unblocked.');
        }
      }, 700);
    } else {
      addLog('INFO', `CHAOS DISARMED [${name}]: Returning to nominal state.`);
    }
  };

  const activeCount = Object.values(faults).filter(Boolean).length;

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-400">
            <Flame className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-bold text-white tracking-tight">Chaos Engine & Real-Time Fault Injection Console</h3>
              <span className={`text-[10px] font-mono px-2 py-0.5 rounded-full border font-bold ${
                activeCount > 0 
                  ? 'bg-rose-500/20 text-rose-300 border-rose-500/40 animate-pulse'
                  : 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30'
              }`}>
                {activeCount > 0 ? `${activeCount} FAULTS ACTIVE` : 'NOMINAL RECOVERY STATE'}
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Simulates Byzantine Failures, Latency Injections, Saga Aborts, and Partition Crashes in Real-Time
            </p>
          </div>
        </div>

        <button
          onClick={() => {
            setFaults({
              latencyInjection: false,
              lockContention: false,
              sagaStepFailure: false,
              nodeCrash: false,
              kafkaPoisonPill: false
            });
            addLog('SYSTEM', 'Emergency Reset: All chaos injectors disarmed. Full recovery confirmed.');
          }}
          className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white text-xs font-mono transition-all self-start sm:self-auto"
        >
          <RotateCcw className="w-3.5 h-3.5 text-emerald-400" />
          <span>Disarm All Faults</span>
        </button>
      </div>

      {/* 5 Fault Injection Cards Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        
        {/* Injector 1: Latency */}
        <div className={`p-4 rounded-xl border transition-all ${
          faults.latencyInjection 
            ? 'bg-rose-950/30 border-rose-500/50 shadow-lg shadow-rose-500/10' 
            : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
        }`}>
          <div className="flex items-center justify-between mb-2">
            <span className="text-xs font-bold text-white font-mono">1. Gateway Latency Injection</span>
            <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
              faults.latencyInjection ? 'bg-rose-500/20 text-rose-300 border-rose-500/40' : 'bg-slate-800 text-slate-400 border-slate-700'
            }`}>
              {faults.latencyInjection ? '+850ms LAG' : 'NOMINAL'}
            </span>
          </div>
          <p className="text-[11px] text-slate-400 mb-3">
            Injects artificial +850ms lag into Gateway routes to test circuit-breaker TimeLimiter timeouts.
          </p>
          <button
            onClick={() => toggleFault('latencyInjection', 'Gateway Latency')}
            className={`w-full py-2 px-3 rounded-lg text-xs font-mono font-medium transition-all ${
              faults.latencyInjection 
                ? 'bg-rose-600 text-white' 
                : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
            }`}
          >
            {faults.latencyInjection ? 'Disable Latency Injection' : 'Inject Latency (+850ms)'}
          </button>
        </div>

        {/* Injector 2: Mutex Contention */}
        <div className={`p-4 rounded-xl border transition-all ${
          faults.lockContention 
            ? 'bg-rose-950/30 border-rose-500/50 shadow-lg shadow-rose-500/10' 
            : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
        }`}>
          <div className="flex items-center justify-between mb-2">
            <span className="text-xs font-bold text-white font-mono">2. Redlock Mutex Timeout</span>
            <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
              faults.lockContention ? 'bg-rose-500/20 text-rose-300 border-rose-500/40' : 'bg-slate-800 text-slate-400 border-slate-700'
            }`}>
              {faults.lockContention ? 'LOCK CONTENDED' : 'ARMED'}
            </span>
          </div>
          <p className="text-[11px] text-slate-400 mb-3">
            Forces distributed Redlock lock acquisition timeout to prove zero deadlocks and 409 Conflict.
          </p>
          <button
            onClick={() => toggleFault('lockContention', 'Redlock Timeout')}
            className={`w-full py-2 px-3 rounded-lg text-xs font-mono font-medium transition-all ${
              faults.lockContention 
                ? 'bg-rose-600 text-white' 
                : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
            }`}
          >
            {faults.lockContention ? 'Disarm Lock Timeout' : 'Inject Mutex Contention'}
          </button>
        </div>

        {/* Injector 3: Saga Step Failure */}
        <div className={`p-4 rounded-xl border transition-all ${
          faults.sagaStepFailure 
            ? 'bg-rose-950/30 border-rose-500/50 shadow-lg shadow-rose-500/10' 
            : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
        }`}>
          <div className="flex items-center justify-between mb-2">
            <span className="text-xs font-bold text-white font-mono">3. Saga Payment Step Failure</span>
            <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
              faults.sagaStepFailure ? 'bg-rose-500/20 text-rose-300 border-rose-500/40' : 'bg-slate-800 text-slate-400 border-slate-700'
            }`}>
              {faults.sagaStepFailure ? 'ROLLBACK TRIGGERED' : 'READY'}
            </span>
          </div>
          <p className="text-[11px] text-slate-400 mb-3">
            Fails downstream banking step to prove Saga coordinator triggers automated compensating refund.
          </p>
          <button
            onClick={() => toggleFault('sagaStepFailure', 'Saga Step 3 Abort')}
            className={`w-full py-2 px-3 rounded-lg text-xs font-mono font-medium transition-all ${
              faults.sagaStepFailure 
                ? 'bg-rose-600 text-white' 
                : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
            }`}
          >
            {faults.sagaStepFailure ? 'Restore Saga Normal Flow' : 'Inject Step 3 Bank Decline'}
          </button>
        </div>

        {/* Injector 4: Node Partition */}
        <div className={`p-4 rounded-xl border transition-all ${
          faults.nodeCrash 
            ? 'bg-rose-950/30 border-rose-500/50 shadow-lg shadow-rose-500/10' 
            : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
        }`}>
          <div className="flex items-center justify-between mb-2">
            <span className="text-xs font-bold text-white font-mono">4. Pod Partition / Node Crash</span>
            <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
              faults.nodeCrash ? 'bg-rose-500/20 text-rose-300 border-rose-500/40' : 'bg-slate-800 text-slate-400 border-slate-700'
            }`}>
              {faults.nodeCrash ? 'NODE OFFLINE' : '2/2 HEALTHY'}
            </span>
          </div>
          <p className="text-[11px] text-slate-400 mb-3">
            Simulates instant crash of `wallet-service-02` pod. Tests gateway automated failover in &lt;18ms.
          </p>
          <button
            onClick={() => toggleFault('nodeCrash', 'Pod Crash')}
            className={`w-full py-2 px-3 rounded-lg text-xs font-mono font-medium transition-all ${
              faults.nodeCrash 
                ? 'bg-rose-600 text-white' 
                : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
            }`}
          >
            {faults.nodeCrash ? 'Relaunch Pod Replica' : 'Kill Pod Node (Crash 02)'}
          </button>
        </div>

        {/* Injector 5: Kafka Poison Pill */}
        <div className={`p-4 rounded-xl border transition-all md:col-span-2 lg:col-span-2 ${
          faults.kafkaPoisonPill 
            ? 'bg-rose-950/30 border-rose-500/50 shadow-lg shadow-rose-500/10' 
            : 'bg-slate-950/60 border-slate-800 hover:border-slate-700'
        }`}>
          <div className="flex items-center justify-between mb-2">
            <span className="text-xs font-bold text-white font-mono">5. Kafka DLQ Poison Pill Event</span>
            <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded border ${
              faults.kafkaPoisonPill ? 'bg-rose-500/20 text-rose-300 border-rose-500/40' : 'bg-slate-800 text-slate-400 border-slate-700'
            }`}>
              {faults.kafkaPoisonPill ? 'DLQ DIVERTED' : 'KRaft STREAM NORMAL'}
            </span>
          </div>
          <p className="text-[11px] text-slate-400 mb-3">
            Injects an invalid-schema payload into `payment-events` topic. Proves error handler diverts to Dead Letter Queue (`payment-events-dlq`) without blocking consumer offset progression.
          </p>
          <button
            onClick={() => toggleFault('kafkaPoisonPill', 'Kafka DLQ Poison Pill')}
            className={`w-full py-2 px-3 rounded-lg text-xs font-mono font-medium transition-all ${
              faults.kafkaPoisonPill 
                ? 'bg-rose-600 text-white' 
                : 'bg-slate-800 hover:bg-slate-700 text-slate-300'
            }`}
          >
            {faults.kafkaPoisonPill ? 'Clear DLQ Poison Pill' : 'Publish Malformed Poison Pill to Kafka'}
          </button>
        </div>

      </div>

      {/* Live Chaos Telemetry Gauge Bar */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 font-mono text-xs">
        <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 text-center">
          <div className="text-slate-500 text-[10px]">Cluster Resilience Score</div>
          <div className="text-base font-bold text-emerald-400">99.98%</div>
        </div>
        <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 text-center">
          <div className="text-slate-500 text-[10px]">Active Injected Faults</div>
          <div className={`text-base font-bold ${activeCount > 0 ? 'text-rose-400' : 'text-slate-300'}`}>{activeCount} / 5</div>
        </div>
        <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 text-center">
          <div className="text-slate-500 text-[10px]">Mean Time to Recover (MTTR)</div>
          <div className="text-base font-bold text-indigo-300">18.4 ms</div>
        </div>
        <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 text-center">
          <div className="text-slate-500 text-[10px]">Trapped Capital Deficit</div>
          <div className="text-base font-bold text-emerald-400">₹0.00 (Zero Deficit)</div>
        </div>
      </div>

      {/* Live Chaos Terminal Stream */}
      <div className="bg-slate-950 border border-slate-800 rounded-xl p-4 font-mono text-xs space-y-2">
        <div className="flex items-center justify-between pb-2 border-b border-slate-800 text-slate-400">
          <div className="flex items-center space-x-2">
            <Terminal className="w-3.5 h-3.5 text-indigo-400" />
            <span className="font-bold">Chaos Injection & Automated Recovery Terminal Log</span>
          </div>
          <span className="text-[10px] text-slate-500">Auto-scrolling</span>
        </div>

        <div className="space-y-1 max-h-48 overflow-y-auto pt-1 text-[11px]">
          {logs.map((log) => (
            <div key={log.id} className="flex items-start space-x-2">
              <span className="text-slate-500">[{log.time}]</span>
              <span className={`px-1.5 rounded text-[10px] font-bold ${
                log.level === 'WARN' 
                  ? 'bg-rose-500/20 text-rose-300' 
                  : log.level === 'RECOVERY'
                  ? 'bg-emerald-500/20 text-emerald-300'
                  : 'bg-indigo-500/20 text-indigo-300'
              }`}>
                {log.level}
              </span>
              <span className={log.level === 'RECOVERY' ? 'text-emerald-300' : log.level === 'WARN' ? 'text-rose-300' : 'text-slate-300'}>
                {log.msg}
              </span>
            </div>
          ))}
        </div>
      </div>

    </div>
  );
}
