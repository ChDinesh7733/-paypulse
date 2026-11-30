import React, { useState, useEffect } from 'react';
import { Activity, Cpu, HardDrive, RefreshCw, Zap, Server, ShieldCheck, Terminal, AlertTriangle, Layers } from 'lucide-react';
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, CartesianGrid } from 'recharts';

const INITIAL_HEAP_DATA = [
  { time: '15:10', heapUsedMb: 620, gcPauseMs: 3.2, lockWaitMs: 18 },
  { time: '15:12', heapUsedMb: 680, gcPauseMs: 4.1, lockWaitMs: 22 },
  { time: '15:14', heapUsedMb: 740, gcPauseMs: 3.8, lockWaitMs: 20 },
  { time: '15:16', heapUsedMb: 890, gcPauseMs: 5.4, lockWaitMs: 34 },
  { time: '15:18', heapUsedMb: 640, gcPauseMs: 2.9, lockWaitMs: 19 }, // GC drop
  { time: '15:20', heapUsedMb: 710, gcPauseMs: 4.5, lockWaitMs: 25 },
  { time: '15:22', heapUsedMb: 760, gcPauseMs: 4.2, lockWaitMs: 28 },
  { time: '15:24', heapUsedMb: 820, gcPauseMs: 4.8, lockWaitMs: 31 }
];

export default function TelemetryHub() {
  const [heapData, setHeapData] = useState(INITIAL_HEAP_DATA);
  const [showPrometheusRaw, setShowPrometheusRaw] = useState(false);
  const [isInjectingLoad, setIsInjectingLoad] = useState(false);
  const [metrics, setMetrics] = useState({
    heapUsed: 820,
    heapMax: 4096,
    gcPauseAvg: 4.2,
    p99LockWait: 31,
    activeThreads: 24,
    redissonConnections: 64,
    kafkaLag: 0
  });

  const handleSimulateGcCycle = async () => {
    setIsInjectingLoad(true);

    // Spike heap
    setMetrics(prev => ({ ...prev, heapUsed: 1250, p99LockWait: 68, gcPauseAvg: 8.5 }));
    setHeapData(prev => [
      ...prev.slice(1),
      { time: new Date().toLocaleTimeString().slice(0, 5), heapUsedMb: 1250, gcPauseMs: 8.5, lockWaitMs: 68 }
    ]);

    await new Promise(r => setTimeout(r, 1200));

    // Minor GC recovery
    setMetrics(prev => ({ ...prev, heapUsed: 590, p99LockWait: 22, gcPauseAvg: 3.1 }));
    setHeapData(prev => [
      ...prev.slice(1),
      { time: new Date().toLocaleTimeString().slice(0, 5), heapUsedMb: 590, gcPauseMs: 3.1, lockWaitMs: 22 }
    ]);

    setIsInjectingLoad(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Activity className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Distributed APM & JVM Observability Center
              </h3>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                Prometheus • Micrometer
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Live runtime telemetry across Spring Boot 3.2 Actuator, Netty thread pools, and Redisson channels
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-3 text-xs font-mono">
          <button
            onClick={handleSimulateGcCycle}
            disabled={isInjectingLoad}
            className="flex items-center space-x-1.5 px-3 py-1.5 bg-slate-800 hover:bg-slate-750 text-indigo-300 border border-slate-700 rounded-xl transition-colors disabled:opacity-50"
          >
            {isInjectingLoad ? <RefreshCw className="w-3.5 h-3.5 animate-spin text-amber-400" /> : <Zap className="w-3.5 h-3.5" />}
            <span>{isInjectingLoad ? 'Triggering Minor GC...' : 'Simulate JVM Heap Pressure'}</span>
          </button>

          <button
            onClick={() => setShowPrometheusRaw(prev => !prev)}
            className="flex items-center space-x-1.5 px-3 py-1.5 bg-slate-950 hover:bg-slate-900 text-slate-300 border border-slate-800 rounded-xl transition-colors"
          >
            <Terminal className="w-3.5 h-3.5 text-emerald-400" />
            <span>{showPrometheusRaw ? 'Hide Raw Metrics' : '/actuator/prometheus'}</span>
          </button>
        </div>
      </div>

      {/* Raw Prometheus Metrics Inspector */}
      {showPrometheusRaw && (
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2 animate-fade-in font-mono text-xs">
          <div className="flex items-center justify-between text-slate-400 border-b border-slate-800/80 pb-2">
            <span className="text-emerald-400 font-semibold">GET /actuator/prometheus • Scraped by Prometheus Server</span>
            <span className="text-[10px] text-slate-400">Content-Type: text/plain; version=0.0.4</span>
          </div>
          <pre className="text-slate-300 text-[11px] overflow-x-auto p-2 bg-slate-900/60 rounded-lg max-h-48">
{`# HELP jvm_memory_used_bytes The amount of used memory
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Eden Space"} ${metrics.heapUsed * 1024 * 1024}
jvm_memory_used_bytes{area="heap",id="G1 Old Gen"} 1181116000
jvm_memory_max_bytes{area="heap"} 4294967296
# HELP jvm_gc_pause_seconds Time spent in GC pause
# TYPE jvm_gc_pause_seconds summary
jvm_gc_pause_seconds_count 148
jvm_gc_pause_seconds_sum 0.621
# HELP redisson_fair_lock_wait_seconds_max Maximum wait time for fair lock
# TYPE redisson_fair_lock_wait_seconds_max gauge
redisson_fair_lock_wait_seconds_max{lock="wallet:lock"} 0.0${metrics.p99LockWait}
# HELP kafka_consumer_fetch_manager_records_lag Current lag of consumer group
# TYPE kafka_consumer_fetch_manager_records_lag gauge
kafka_consumer_fetch_manager_records_lag{group="paypulse-audit-group",topic="payment-events",partition="0"} 0.0
kafka_consumer_fetch_manager_records_lag{group="paypulse-audit-group",topic="payment-events",partition="1"} 0.0`}
          </pre>
        </div>
      )}

      {/* Real-time Health Cards */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>JVM Heap Allocated</span>
            <HardDrive className="w-3.5 h-3.5 text-indigo-400" />
          </div>
          <div className="text-base font-bold text-white font-mono mt-1">
            {metrics.heapUsed} MB <span className="text-xs text-slate-500 font-normal">/ {metrics.heapMax} MB</span>
          </div>
          <div className="w-full bg-slate-800 h-1.5 rounded-full mt-2 overflow-hidden">
            <div
              className="bg-indigo-500 h-full rounded-full transition-all duration-500"
              style={{ width: `${(metrics.heapUsed / metrics.heapMax) * 100}%` }}
            />
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-1">
            {((metrics.heapUsed / metrics.heapMax) * 100).toFixed(1)}% Capacity
          </div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>G1GC Pause Time</span>
            <Cpu className="w-3.5 h-3.5 text-emerald-400" />
          </div>
          <div className="text-base font-bold text-emerald-400 font-mono mt-1">
            {metrics.gcPauseAvg} ms
          </div>
          <div className="text-[10px] text-emerald-400/80 font-mono mt-2">
            ✓ SLA: &lt; 10ms (Low-Latency)
          </div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>Redlock Contention p99</span>
            <ShieldCheck className="w-3.5 h-3.5 text-indigo-400" />
          </div>
          <div className="text-base font-bold text-indigo-300 font-mono mt-1">
            {metrics.p99LockWait} ms
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-2">
            64 Netty Channels Active
          </div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>Kafka Consumer Lag</span>
            <Server className="w-3.5 h-3.5 text-emerald-400" />
          </div>
          <div className="text-base font-bold text-emerald-400 font-mono mt-1">
            0 Records
          </div>
          <div className="text-[10px] text-emerald-400/80 font-mono mt-2">
            Zero Backlog Across 3 Partitions
          </div>
        </div>
      </div>

      {/* APM Telemetry Chart */}
      <div className="bg-slate-950/60 p-4 rounded-xl border border-slate-800/80 space-y-3">
        <div className="flex justify-between items-center text-xs">
          <span className="font-semibold text-white">JVM Heap Memory & Lock Wait Latency Timeline</span>
          <div className="flex items-center space-x-4 font-mono text-[11px]">
            <span className="flex items-center space-x-1.5 text-indigo-400">
              <span className="w-2 h-2 rounded-full bg-indigo-500" />
              <span>Heap Used (MB)</span>
            </span>
            <span className="flex items-center space-x-1.5 text-emerald-400">
              <span className="w-2 h-2 rounded-full bg-emerald-400" />
              <span>Lock Wait (ms)</span>
            </span>
          </div>
        </div>

        <div className="h-56 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={heapData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
              <defs>
                <linearGradient id="heapGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#6366f1" stopOpacity={0.4}/>
                  <stop offset="95%" stopColor="#6366f1" stopOpacity={0.0}/>
                </linearGradient>
                <linearGradient id="lockGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#10b981" stopOpacity={0.3}/>
                  <stop offset="95%" stopColor="#10b981" stopOpacity={0.0}/>
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" vertical={false} />
              <XAxis dataKey="time" stroke="#64748b" fontSize={11} tickLine={false} axisLine={false} />
              <YAxis stroke="#64748b" fontSize={11} tickLine={false} axisLine={false} />
              <Tooltip
                contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', borderRadius: '0.75rem', fontSize: '11px' }}
              />
              <Area type="monotone" dataKey="heapUsedMb" stroke="#6366f1" strokeWidth={2} fillOpacity={1} fill="url(#heapGrad)" />
              <Area type="monotone" dataKey="lockWaitMs" stroke="#10b981" strokeWidth={2} fillOpacity={1} fill="url(#lockGrad)" />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
