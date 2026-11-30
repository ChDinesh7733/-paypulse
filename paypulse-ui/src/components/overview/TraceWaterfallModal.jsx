import React, { useState } from 'react';
import Modal from '../common/Modal';
import { Network, Copy, Check, Clock, Layers, ArrowRight, ShieldCheck, CheckCircle2 } from 'lucide-react';

export default function TraceWaterfallModal({ isOpen, onClose, transaction }) {
  const [copied, setCopied] = useState(false);

  if (!transaction) return null;

  const traceId = transaction.traceId || 'trc_' + Math.random().toString(36).substring(2, 10);
  const totalDuration = 50; // 50ms total

  const spans = [
    {
      id: 'span-01',
      service: 'api-gateway',
      name: 'GlobalLoggingFilter: Inbound Routing & Trace Propagation',
      startMs: 0,
      durationMs: 12,
      color: 'bg-emerald-500',
      badge: 'HTTP INGRESS',
      status: '200 OK'
    },
    {
      id: 'span-02',
      service: 'payment-service',
      name: 'IdempotencyService.tryAcquire() & AI Fraud Evaluation',
      startMs: 12,
      durationMs: 24,
      color: 'bg-indigo-500',
      badge: 'IDEMPOTENCY & FRAUD',
      status: 'RISK: LOW (18/100)'
    },
    {
      id: 'span-03',
      service: 'wallet-service',
      name: 'DistributedLockService: Redlock Fair Mutex & Double-Entry Ledger Commit',
      startMs: 28,
      durationMs: 14,
      color: 'bg-amber-500',
      badge: 'REDLOCK & JPA',
      status: 'COMMITTED'
    },
    {
      id: 'span-04',
      service: 'apache-kafka',
      name: 'KafkaProducer: Publish TransactionEvent to topic payment-events',
      startMs: 42,
      durationMs: 6,
      color: 'bg-purple-500',
      badge: 'KRAFT ACK_ALL',
      status: 'OFFSET: 14922'
    },
    {
      id: 'span-05',
      service: 'notification-service',
      name: 'PaymentEventListener: Asynchronous OpenPDF SHA-256 Receipt Generation',
      startMs: 44,
      durationMs: 8,
      color: 'bg-cyan-500',
      badge: 'ASYNC AUDIT',
      status: 'STAMP_GENERATED'
    }
  ];

  const handleCopyTrace = () => {
    navigator.clipboard?.writeText(traceId);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Distributed Trace Waterfall"
      subtitle={`OpenTelemetry Distributed Tracing • Span Inspection (${totalDuration}ms Total)`}
      maxWidth="max-w-2xl"
    >
      <div className="space-y-5">
        {/* Trace Metadata Pill */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-slate-950 p-3.5 rounded-xl border border-slate-800 font-mono text-xs">
          <div className="flex items-center space-x-2">
            <span className="text-slate-400">Trace ID:</span>
            <span className="text-indigo-400 font-bold">{traceId}</span>
            <button
              onClick={handleCopyTrace}
              className="p-1 hover:bg-slate-800 rounded text-slate-400 hover:text-white transition-colors"
              title="Copy Trace ID"
            >
              {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            </button>
          </div>

          <div className="flex items-center space-x-3 text-[11px]">
            <span className="text-slate-400">Ref: <span className="text-slate-200">{transaction.referenceId}</span></span>
            <span className="text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20 font-bold">
              5 Spans
            </span>
          </div>
        </div>

        {/* Timeline Header Ruler */}
        <div className="relative pt-2 pb-1 border-b border-slate-800/80 font-mono text-[10px] text-slate-400 flex justify-between">
          <span>0ms</span>
          <span>12ms</span>
          <span>24ms</span>
          <span>36ms</span>
          <span>50ms</span>
        </div>

        {/* Spans Waterfall */}
        <div className="space-y-3 font-mono text-xs">
          {spans.map((span) => {
            const leftPercent = (span.startMs / totalDuration) * 100;
            const widthPercent = Math.max((span.durationMs / totalDuration) * 100, 8);

            return (
              <div key={span.id} className="bg-slate-950/70 p-3 rounded-xl border border-slate-800/80 space-y-2 hover:border-slate-700 transition-colors">
                <div className="flex items-center justify-between text-[11px]">
                  <div className="flex items-center space-x-2">
                    <span className="font-bold text-white uppercase text-[10px] px-1.5 py-0.5 rounded bg-slate-800 text-slate-300">
                      {span.service}
                    </span>
                    <span className="text-slate-400 truncate max-w-xs">{span.name}</span>
                  </div>
                  <div className="flex items-center space-x-2">
                    <span className="text-slate-400 text-[10px]">{span.durationMs}ms</span>
                    <span className="text-[10px] text-emerald-400 font-bold">{span.status}</span>
                  </div>
                </div>

                {/* Waterfall Bar Canvas */}
                <div className="w-full bg-slate-900 h-2 rounded-full overflow-hidden relative">
                  <div
                    className={`h-full rounded-full ${span.color} opacity-90 shadow-sm transition-all duration-500`}
                    style={{
                      marginLeft: `${leftPercent}%`,
                      width: `${widthPercent}%`
                    }}
                  />
                </div>
              </div>
            );
          })}
        </div>

        {/* Summary Footer */}
        <div className="pt-2 border-t border-slate-800 text-[11px] font-mono text-slate-400 flex items-center justify-between">
          <div className="flex items-center space-x-1.5 text-emerald-400">
            <CheckCircle2 className="w-4 h-4" />
            <span>Distributed Context Propagated via W3C TraceContext</span>
          </div>
          <span className="text-slate-400">Zipkin / OTel Compliant</span>
        </div>
      </div>
    </Modal>
  );
}
