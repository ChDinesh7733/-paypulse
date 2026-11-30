import React, { useState } from 'react';
import { 
  Network, Search, CheckCircle2, AlertTriangle, XCircle, Clock, 
  Copy, Check, Layers, ArrowRight, CornerDownRight, Tag, Database, Activity, ShieldAlert
} from 'lucide-react';

const TRACE_PRESETS = [
  {
    id: 'trc_nom_8912',
    name: 'Nominal P2P Settlement (Happy Path)',
    status: '200 OK',
    totalDurationMs: 18.4,
    serviceCount: 4,
    spanCount: 10,
    traceparent: '00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01',
    description: 'Instant settlement passing ingress, Redis token bucket, Redlock fair mutex, balance update, outbox commit, and asynchronous Kafka receipt generation.',
    spans: [
      {
        id: 'sp_gw_01',
        name: 'api-gateway: HTTP POST /api/v1/payments',
        service: 'api-gateway',
        serviceColor: 'bg-indigo-500',
        offsetMs: 0.0,
        durationMs: 18.4,
        status: 'OK',
        tags: {
          'http.method': 'POST',
          'http.target': '/api/v1/payments',
          'http.status_code': 200,
          'net.peer.ip': '192.168.1.104',
          'component': 'SpringCloudGateway/Netty'
        }
      },
      {
        id: 'sp_gw_02',
        name: 'api-gateway: redis.ratelimit.token_bucket',
        service: 'api-gateway',
        serviceColor: 'bg-indigo-500',
        offsetMs: 0.3,
        durationMs: 1.2,
        status: 'OK',
        tags: {
          'rate_limit.key': 'tenant:usr_99',
          'rate_limit.tokens_remaining': 98,
          'rate_limit.burst_capacity': 100
        }
      },
      {
        id: 'sp_pay_01',
        name: 'payment-service: idempotency.setnx.check',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 1.6,
        durationMs: 0.9,
        status: 'OK',
        tags: {
          'idempotency.key': 'idem_9081a2f',
          'idempotency.state': 'ACQUIRED_LOCK',
          'redis.ttl_seconds': 120
        }
      },
      {
        id: 'sp_pay_02',
        name: 'payment-service: redlock.fairlock.acquire',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 2.6,
        durationMs: 3.8,
        status: 'OK',
        tags: {
          'redlock.resource': 'wallet:lock:usr_99',
          'redlock.algorithm': 'RedissonFairLock',
          'redlock.wait_ms': 3.8,
          'redlock.lease_ms': 30000
        }
      },
      {
        id: 'sp_pay_03',
        name: 'payment-service: fraud.heuristics.evaluate',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 6.5,
        durationMs: 1.8,
        status: 'OK',
        tags: {
          'fraud.risk_score': 12,
          'fraud.risk_tier': 'LOW',
          'fraud.decision': 'AUTO_APPROVE',
          'temporal.window': '14:00 UTC'
        }
      },
      {
        id: 'sp_wal_01',
        name: 'wallet-service: postgres.tx.double_entry',
        service: 'wallet-service',
        serviceColor: 'bg-emerald-500',
        offsetMs: 8.4,
        durationMs: 5.4,
        status: 'OK',
        tags: {
          'db.system': 'postgresql',
          'db.name': 'wallet_db',
          'db.statement': 'INSERT INTO ledger_entries (id, dr_account, cr_account, amount, version) VALUES (...)',
          'tx.isolation': 'READ_COMMITTED',
          'zero_sum_invariant': '0.00'
        }
      },
      {
        id: 'sp_pay_04',
        name: 'payment-service: redlock.fairlock.release',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 13.9,
        durationMs: 1.2,
        status: 'OK',
        tags: {
          'redlock.resource': 'wallet:lock:usr_99',
          'redlock.status': 'RELEASED'
        }
      },
      {
        id: 'sp_pay_05',
        name: 'payment-service: outbox.event.commit',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 15.2,
        durationMs: 1.4,
        status: 'OK',
        tags: {
          'outbox.status': 'PENDING',
          'event.type': 'PAYMENT_SETTLED'
        }
      },
      {
        id: 'sp_kaf_01',
        name: 'kafka-broker: produce.ack_all.partition_2',
        service: 'kafka',
        serviceColor: 'bg-rose-500',
        offsetMs: 16.7,
        durationMs: 1.7,
        status: 'OK',
        tags: {
          'kafka.topic': 'payment-events',
          'kafka.partition': 2,
          'kafka.offset': 48912,
          'kafka.acks': 'all'
        }
      },
      {
        id: 'sp_not_01',
        name: 'notification-service: openpdf.sha256.receipt',
        service: 'notification-service',
        serviceColor: 'bg-purple-500',
        offsetMs: 18.0,
        durationMs: 14.2,
        status: 'OK (ASYNC)',
        tags: {
          'pdf.format': 'A4 Electronic Settlement Receipt',
          'pdf.sha256': '7f83b1657ff1fc53b92dc18148a1d65d...',
          'consumer.group': 'notification-service-cg'
        }
      }
    ]
  },
  {
    id: 'trc_race_4401',
    name: 'Redlock Mutex Contention (Double-Spend Blocked)',
    status: '409 Conflict',
    totalDurationMs: 34.2,
    serviceCount: 2,
    spanCount: 6,
    traceparent: '00-99c1482001a4e9b7a3ce929d0e0e4736-11f067aa0ba902c8-01',
    description: 'Worker thread attempted withdrawal while mutex was locked by competing thread; Redisson Fair queue rejected request after 32ms contention.',
    spans: [
      {
        id: 'sp_gw_10',
        name: 'api-gateway: HTTP POST /api/v1/payments',
        service: 'api-gateway',
        serviceColor: 'bg-indigo-500',
        offsetMs: 0.0,
        durationMs: 34.2,
        status: '409 CONFLICT',
        tags: {
          'http.method': 'POST',
          'http.status_code': 409,
          'error': 'Double-Spending Invariant Protected'
        }
      },
      {
        id: 'sp_pay_10',
        name: 'payment-service: redlock.fairlock.acquire',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 1.2,
        durationMs: 32.1,
        status: 'WAIT_EXCEEDED',
        tags: {
          'redlock.resource': 'wallet:lock:usr_99',
          'redlock.contending_threads': 19,
          'redlock.queue_position': 18,
          'redlock.error': 'LockWaitTimeoutException'
        }
      },
      {
        id: 'sp_pay_11',
        name: 'payment-service: rollback.circuit_break',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 33.4,
        durationMs: 0.7,
        status: 'ABORTED',
        tags: {
          'balance.protected': '₹19,000.00',
          'ledger.mutation': 'BLOCKED'
        }
      }
    ]
  },
  {
    id: 'trc_saga_5040',
    name: 'Saga Compensating Backward Rollback (Bank 504)',
    status: '504 Timeout -> Compensated',
    totalDurationMs: 164.8,
    serviceCount: 4,
    spanCount: 8,
    traceparent: '00-77a83d09a2e411b7a3ce929d0e0e4736-22e067aa0ba902d9-01',
    description: 'Step 4 Partner Bank Settlement timed out (504 Gateway Timeout); Saga Orchestrator triggered backward compensating refund to source wallet with zero drift.',
    spans: [
      {
        id: 'sp_gw_20',
        name: 'api-gateway: HTTP POST /api/v1/payments',
        service: 'api-gateway',
        serviceColor: 'bg-indigo-500',
        offsetMs: 0.0,
        durationMs: 164.8,
        status: 'SAGA_COMPENSATED',
        tags: { 'http.status_code': 504, 'saga.state': 'ROLLED_BACK' }
      },
      {
        id: 'sp_pay_20',
        name: 'payment-service: saga.step1.source_debit',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 2.1,
        durationMs: 4.8,
        status: 'OK',
        tags: { 'step': '1/4', 'amount': '₹5,000.00' }
      },
      {
        id: 'sp_pay_21',
        name: 'payment-service: saga.step2.escrow_hold',
        service: 'payment-service',
        serviceColor: 'bg-cyan-500',
        offsetMs: 7.2,
        durationMs: 3.4,
        status: 'OK',
        tags: { 'step': '2/4', 'escrow_id': 'esc_nostro_01' }
      },
      {
        id: 'sp_pay_22',
        name: 'payment-service: saga.step3.partner_bank_clearing',
        service: 'payment-service',
        serviceColor: 'bg-rose-500',
        offsetMs: 11.0,
        durationMs: 120.0,
        status: '504 GATEWAY_TIMEOUT',
        tags: { 'step': '3/4', 'error': 'SocketTimeoutException', 'retry_attempts': 3 }
      },
      {
        id: 'sp_pay_23',
        name: 'payment-service: saga.compensate.reverse_refund',
        service: 'payment-service',
        serviceColor: 'bg-emerald-500',
        offsetMs: 132.0,
        durationMs: 6.2,
        status: 'COMPENSATED',
        tags: { 'step': 'COMPENSATE_1R', 'refund_status': 'CREDITED_BACK', 'drift': '₹0.00' }
      }
    ]
  }
];

export default function DistributedTracer() {
  const [selectedTraceId, setSelectedTraceId] = useState('trc_nom_8912');
  const [selectedSpanId, setSelectedSpanId] = useState('sp_wal_01');
  const [copied, setCopied] = useState(false);

  const activeTrace = TRACE_PRESETS.find(t => t.id === selectedTraceId) || TRACE_PRESETS[0];
  const activeSpan = activeTrace.spans.find(s => s.id === selectedSpanId) || activeTrace.spans[0];

  const handleCopyTraceparent = () => {
    navigator.clipboard?.writeText(activeTrace.traceparent);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const getStatusBadge = (status) => {
    if (status.includes('200') || status.includes('OK')) {
      return 'bg-emerald-950/70 border-emerald-500/50 text-emerald-400';
    }
    if (status.includes('409') || status.includes('CONFLICT')) {
      return 'bg-amber-950/70 border-amber-500/50 text-amber-400';
    }
    return 'bg-rose-950/70 border-rose-500/50 text-rose-400';
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 shadow-xl relative font-sans">
      {/* Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-gradient-to-tr from-cyan-600 to-blue-600 text-white rounded-xl shadow-lg">
            <Network className="w-6 h-6 text-white" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">OpenTelemetry Distributed Trace Waterfall</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-cyan-950 text-cyan-300 border border-cyan-700/50">
                W3C TraceContext
              </span>
            </div>
            <p className="text-xs text-slate-400">
              End-to-end span timeline across Spring Cloud Gateway, Redlock DLM, PostgreSQL ACID, and Kafka brokers
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2">
          <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
          <span className="text-xs font-mono text-slate-400">OTel Collector:</span>
          <span className="text-xs font-mono text-emerald-400 font-semibold">ONLINE (:4317)</span>
        </div>
      </div>

      {/* Preset Trace Selector Toolbar */}
      <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-4 flex flex-col md:flex-row items-start md:items-center justify-between gap-3">
        <div className="flex items-center space-x-2 text-xs text-slate-300">
          <Search className="w-4 h-4 text-cyan-400" />
          <span className="font-semibold text-white">Select Trace Vector:</span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {TRACE_PRESETS.map((preset) => (
            <button
              key={preset.id}
              onClick={() => {
                setSelectedTraceId(preset.id);
                setSelectedSpanId(preset.spans[0]?.id);
              }}
              className={`px-3 py-1.5 rounded-lg border text-xs font-mono transition-all ${
                selectedTraceId === preset.id
                  ? 'bg-cyan-950/80 border-cyan-500 text-cyan-200 font-bold shadow-md shadow-cyan-500/20'
                  : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-white hover:border-slate-700'
              }`}
            >
              <span>{preset.name}</span>
            </button>
          ))}
        </div>
      </div>

      {/* Trace Overview Metadata Ribbon */}
      <div className="bg-slate-950/40 border border-slate-800/80 rounded-xl p-4 grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs font-mono">
        <div>
          <div className="text-slate-500 text-[10px] uppercase">Total Latency:</div>
          <div className="text-base font-extrabold text-white mt-0.5">{activeTrace.totalDurationMs} ms</div>
        </div>
        <div>
          <div className="text-slate-500 text-[10px] uppercase">Spans Emitted:</div>
          <div className="text-base font-extrabold text-cyan-400 mt-0.5">{activeTrace.spans.length} Spans</div>
        </div>
        <div>
          <div className="text-slate-500 text-[10px] uppercase">Microservices:</div>
          <div className="text-base font-extrabold text-indigo-400 mt-0.5">{activeTrace.serviceCount} Nodes</div>
        </div>
        <div>
          <div className="text-slate-500 text-[10px] uppercase">Execution Verdict:</div>
          <div className="mt-0.5">
            <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${getStatusBadge(activeTrace.status)}`}>
              {activeTrace.status}
            </span>
          </div>
        </div>
      </div>

      {/* W3C Traceparent Header Bar */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-lg p-3 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 text-xs font-mono">
        <div className="flex items-center space-x-2 truncate">
          <Tag className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
          <span className="text-slate-400 text-[11px]">W3C traceparent:</span>
          <span className="text-indigo-300 text-[11px] truncate">{activeTrace.traceparent}</span>
        </div>
        <button
          onClick={handleCopyTraceparent}
          className="flex items-center space-x-1 px-2 py-1 rounded bg-slate-800 hover:bg-slate-700 text-slate-300 text-[10px] transition-all shrink-0"
        >
          {copied ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3 text-slate-400" />}
          <span>{copied ? 'Copied' : 'Copy'}</span>
        </button>
      </div>

      {/* Main Gantt Waterfall & Span Detail Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Gantt Waterfall Chart (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-3">
          <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Span Execution Timeline
            </span>
            <span className="text-[10px] text-slate-400 font-mono">Click span to inspect metadata</span>
          </div>

          <div className="space-y-2">
            {activeTrace.spans.map((span) => {
              const isSelected = span.id === activeSpan.id;
              // Compute bar positioning percentage relative to totalDurationMs
              const leftPct = (span.offsetMs / activeTrace.totalDurationMs) * 100;
              const widthPct = Math.max(3, (span.durationMs / activeTrace.totalDurationMs) * 100);

              return (
                <div
                  key={span.id}
                  onClick={() => setSelectedSpanId(span.id)}
                  className={`p-2 rounded-lg border cursor-pointer transition-all ${
                    isSelected
                      ? 'bg-slate-800/90 border-cyan-500 shadow-md shadow-cyan-500/10'
                      : 'bg-slate-900/40 border-slate-800/60 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center justify-between text-[11px] font-mono mb-1">
                    <span className={`font-semibold truncate max-w-[280px] ${isSelected ? 'text-white' : 'text-slate-300'}`}>
                      {span.name}
                    </span>
                    <span className="text-cyan-400 font-bold shrink-0">{span.durationMs}ms</span>
                  </div>

                  {/* Waterfall Bar Track */}
                  <div className="w-full bg-slate-950/80 h-2 rounded-full overflow-hidden relative">
                    <div
                      className={`h-full rounded-full transition-all duration-300 ${span.serviceColor}`}
                      style={{
                        marginLeft: `${Math.min(95, leftPct)}%`,
                        width: `${Math.min(100 - leftPct, widthPct)}%`
                      }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Right: Span Detail Inspector (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 flex flex-col justify-between space-y-4 font-mono text-xs">
          <div className="space-y-3">
            <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
              <div className="flex items-center space-x-2">
                <Layers className="w-4 h-4 text-cyan-400" />
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-300 font-sans">
                  Span Inspector
                </span>
              </div>
              <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${getStatusBadge(activeSpan.status)}`}>
                {activeSpan.status}
              </span>
            </div>

            {/* Span Overview */}
            <div className="space-y-1.5">
              <div className="text-white font-bold text-xs">{activeSpan.name}</div>
              <div className="flex justify-between text-slate-400 text-[11px]">
                <span>Span ID:</span>
                <span className="text-indigo-300">{activeSpan.id}</span>
              </div>
              <div className="flex justify-between text-slate-400 text-[11px]">
                <span>Target Service:</span>
                <span className="text-cyan-300">{activeSpan.service}</span>
              </div>
              <div className="flex justify-between text-slate-400 text-[11px]">
                <span>Self Duration:</span>
                <span className="text-emerald-400 font-bold">{activeSpan.durationMs} ms</span>
              </div>
              <div className="flex justify-between text-slate-400 text-[11px]">
                <span>Trace Start Offset:</span>
                <span className="text-slate-300">+{activeSpan.offsetMs} ms</span>
              </div>
            </div>

            {/* Structured Tags / Attributes */}
            <div className="space-y-1.5 pt-2 border-t border-slate-800">
              <div className="text-[10px] uppercase text-slate-500 font-bold">Span Attributes & Tags:</div>
              <div className="bg-slate-900/90 rounded-lg p-3 border border-slate-800 space-y-1.5 overflow-x-auto max-h-48">
                {Object.entries(activeSpan.tags).map(([k, v]) => (
                  <div key={k} className="text-[11px] flex justify-between gap-2">
                    <span className="text-slate-400 shrink-0">{k}:</span>
                    <span className="text-indigo-300 font-semibold truncate text-right">{String(v)}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>

          <div className="p-3 rounded-lg bg-slate-900/50 border border-slate-800 text-[11px] text-slate-400 font-sans">
            W3C trace context enables continuous distributed telemetry across synchronous reactive gateway hops and asynchronous Kafka consumers.
          </div>
        </div>
      </div>
    </div>
  );
}
