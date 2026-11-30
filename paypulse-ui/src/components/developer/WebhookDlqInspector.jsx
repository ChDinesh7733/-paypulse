import React, { useState } from 'react';
import { AlertCircle, RotateCcw, CheckCircle2, Clock, Trash2, ShieldAlert, ArrowRight, RefreshCw, Send } from 'lucide-react';

const INITIAL_DLQ_ITEMS = [
  {
    id: 'dlq_msg_881a',
    event: 'payment.settled',
    merchantId: 'merch_shop_delhi_01',
    targetUrl: 'https://api.merchant-shop.com/v1/webhooks',
    lastHttpStatus: 504,
    lastError: '504 Gateway Timeout (Merchant Server Hang)',
    retriesExhausted: 5,
    timestamp: '2026-11-11T13:45:10Z',
    payload: {
      eventId: 'evt_9910a',
      type: 'payment.settled',
      amount: 48500.00,
      currency: 'INR',
      txRef: 'PAY-20261111-081'
    }
  },
  {
    id: 'dlq_msg_882b',
    event: 'fraud.alert_triggered',
    merchantId: 'merch_fintech_partner_02',
    targetUrl: 'https://webhook.fin-partner.org/ingest',
    lastHttpStatus: 502,
    lastError: '502 Bad Gateway (Cloudflare Ingress Dropped)',
    retriesExhausted: 5,
    timestamp: '2026-11-11T12:20:05Z',
    payload: {
      eventId: 'evt_9911b',
      type: 'fraud.alert_triggered',
      riskScore: 88,
      action: 'STEP_UP_2FA'
    }
  },
  {
    id: 'dlq_msg_883c',
    event: 'saga.compensation_refund',
    merchantId: 'merch_logistics_hub_03',
    targetUrl: 'https://erp.logistics-hub.io/hooks/paypulse',
    lastHttpStatus: 500,
    lastError: '500 Internal Server Error (Database Deadlock on Merchant Node)',
    retriesExhausted: 5,
    timestamp: '2026-11-11T10:10:45Z',
    payload: {
      eventId: 'evt_9912c',
      type: 'saga.compensation_refund',
      refundAmount: 12000.00
    }
  }
];

export default function WebhookDlqInspector() {
  const [dlqItems, setDlqItems] = useState(INITIAL_DLQ_ITEMS);
  const [redrivingId, setRedrivingId] = useState(null);
  const [actionAlert, setActionAlert] = useState(null);

  const handleRedriveWebhook = async (item) => {
    setRedrivingId(item.id);
    setActionAlert(null);

    await new Promise(r => setTimeout(r, 700));

    // Remove from DLQ
    setDlqItems(prev => prev.filter(d => d.id !== item.id));

    setActionAlert({
      type: 'success',
      message: `Manual Re-drive Successful: Event ${item.event} delivered to ${item.targetUrl} (HTTP 200 OK after merchant endpoint recovery).`
    });

    setRedrivingId(null);
  };

  const handlePurgeAll = () => {
    setDlqItems([]);
    setActionAlert({
      type: 'info',
      message: 'All stale dead-letter webhook deliveries purged from quarantine queue.'
    });
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-rose-500/10 border border-rose-500/20 text-rose-400 rounded-xl">
            <AlertCircle className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Webhook Exponential Retry & Dead Letter Queue (DLQ)
              </h3>
              <span className="text-[10px] font-mono bg-rose-500/10 text-rose-400 border border-rose-500/20 px-2 py-0.5 rounded-full">
                5x Backoff Exhausted
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Automated quarantine for failed merchant webhook endpoints with manual re-drive capabilities
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-2 text-xs font-mono">
          <button
            onClick={handlePurgeAll}
            disabled={dlqItems.length === 0}
            className="flex items-center space-x-1.5 px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 border border-slate-700 rounded-xl transition-colors disabled:opacity-50"
          >
            <Trash2 className="w-3.5 h-3.5" />
            <span>Purge DLQ</span>
          </button>
        </div>
      </div>

      {/* Action Notification Alert */}
      {actionAlert && (
        <div className={`p-3.5 rounded-xl border text-xs flex items-center justify-between animate-fade-in font-mono ${
          actionAlert.type === 'success'
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
            : 'bg-indigo-500/10 border-indigo-500/30 text-indigo-300'
        }`}>
          <div className="flex items-center space-x-2">
            <CheckCircle2 className="w-4 h-4 flex-shrink-0" />
            <span>{actionAlert.message}</span>
          </div>
          <button onClick={() => setActionAlert(null)} className="text-slate-400 hover:text-white">✕</button>
        </div>
      )}

      {/* Backoff Schedule Visualization Strip */}
      <div className="bg-slate-950/80 p-3.5 rounded-xl border border-slate-800 flex flex-col sm:flex-row sm:items-center justify-between text-xs font-mono text-slate-400 gap-3">
        <span className="text-white font-semibold">Exponential Backoff Cadence:</span>
        <div className="flex items-center space-x-2 text-[11px]">
          <span className="bg-slate-900 px-2 py-0.5 rounded border border-slate-800 text-indigo-300">1st: +15s</span>
          <span>→</span>
          <span className="bg-slate-900 px-2 py-0.5 rounded border border-slate-800 text-indigo-300">2nd: +1m</span>
          <span>→</span>
          <span className="bg-slate-900 px-2 py-0.5 rounded border border-slate-800 text-indigo-300">3rd: +5m</span>
          <span>→</span>
          <span className="bg-slate-900 px-2 py-0.5 rounded border border-slate-800 text-indigo-300">4th: +15m</span>
          <span>→</span>
          <span className="bg-slate-900 px-2 py-0.5 rounded border border-slate-800 text-indigo-300">5th: +1h</span>
          <span>→</span>
          <span className="bg-rose-500/10 px-2 py-0.5 rounded border border-rose-500/30 text-rose-400 font-bold">DLQ</span>
        </div>
      </div>

      {/* DLQ Messages List */}
      <div className="space-y-3">
        <div className="flex justify-between items-center text-xs">
          <span className="font-semibold text-white">Quarantined Dead Letter Messages ({dlqItems.length})</span>
          <span className="text-[11px] font-mono text-slate-400">Kafka Topic: payment-events.DLT</span>
        </div>

        {dlqItems.length === 0 ? (
          <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-8 text-center text-xs text-slate-400 font-mono">
            <CheckCircle2 className="w-6 h-6 text-emerald-400 mx-auto mb-2" />
            <span>All webhook queues healthy. Zero quarantined dead-letter messages.</span>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3">
            {dlqItems.map((item) => {
              const isRedriving = redrivingId === item.id;
              return (
                <div
                  key={item.id}
                  className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-2.5 text-xs font-mono"
                >
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div className="flex items-center space-x-2">
                      <span className="w-2.5 h-2.5 rounded-full bg-rose-400 animate-ping" />
                      <span className="font-bold text-white text-sm">{item.event}</span>
                      <span className="text-[10px] bg-rose-500/10 text-rose-400 border border-rose-500/20 px-2 py-0.5 rounded-full">
                        HTTP {item.lastHttpStatus}
                      </span>
                    </div>

                    <div className="flex items-center space-x-2 text-[11px]">
                      <span className="text-slate-400">{item.merchantId}</span>
                      <span className="text-slate-600">|</span>
                      <span className="text-amber-400">{item.retriesExhausted} Retries Failed</span>
                    </div>
                  </div>

                  <div className="bg-slate-900/80 p-2.5 rounded-lg border border-slate-800 space-y-1 text-[11px]">
                    <div className="text-slate-400">
                      Target: <span className="text-indigo-300">{item.targetUrl}</span>
                    </div>
                    <div className="text-rose-400">
                      Error: <span>{item.lastError}</span>
                    </div>
                  </div>

                  <div className="flex flex-col sm:flex-row sm:items-center justify-between text-[11px] text-slate-400 pt-1 border-t border-slate-800/80 gap-2">
                    <span>Message Ref: {item.id} • Last Attempt: {item.timestamp}</span>

                    <button
                      onClick={() => handleRedriveWebhook(item)}
                      disabled={isRedriving}
                      className="flex items-center space-x-1.5 px-3 py-1 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg transition-colors font-medium text-[11px] shadow-sm disabled:opacity-50"
                    >
                      {isRedriving ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <RotateCcw className="w-3.5 h-3.5" />}
                      <span>Re-drive Webhook Now</span>
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
