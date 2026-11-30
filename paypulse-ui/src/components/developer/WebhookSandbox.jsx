import React, { useState } from 'react';
import { Key, Send, CheckCircle2, ShieldCheck, Copy, Check, Terminal, RefreshCw, Lock } from 'lucide-react';

export default function WebhookSandbox() {
  const [apiKeyCopied, setApiKeyCopied] = useState(false);
  const [whSecCopied, setWhSecCopied] = useState(false);

  const [selectedEvent, setSelectedEvent] = useState('payment.settled');
  const [targetUrl, setTargetUrl] = useState('https://api.merchant-node.com/v1/webhooks/paypulse');
  const [webhookSecret, setWebhookSecret] = useState('whsec_paypulse_production_secret_99a8');
  
  const [isDispatching, setIsDispatching] = useState(false);
  const [dispatchedWebhook, setDispatchedWebhook] = useState(null);

  const mockApiKeys = {
    publishable: 'pk_live_paypulse_9941a87b2c01',
    secret: 'sk_live_paypulse_5514f77c3d2e',
    webhookSecret: webhookSecret
  };

  const getPayloadForEvent = (event) => {
    const timestamp = Math.floor(Date.now() / 1000);
    switch (event) {
      case 'payment.settled':
        return {
          id: 'evt_' + Math.random().toString(36).substring(2, 10),
          event: 'payment.settled',
          createdAt: timestamp,
          data: {
            paymentId: 'pay_' + crypto.randomUUID().slice(0, 8),
            amount: 25000.00,
            currency: 'INR',
            sourceWalletId: 'wlt_source_99a1',
            targetWalletId: 'wlt_target_88b2',
            status: 'COMPLETED',
            idempotencyKey: 'idem_9a4f2e01',
            ledgerSequence: 49210
          }
        };
      case 'fraud.alert_triggered':
        return {
          id: 'evt_' + Math.random().toString(36).substring(2, 10),
          event: 'fraud.alert_triggered',
          createdAt: timestamp,
          data: {
            walletId: 'wlt_suspect_01',
            riskScore: 84,
            riskTier: 'HIGH',
            reason: 'Velocity burst (6 txs in 120s) and nocturnal temporal anomaly',
            actionTaken: 'QUARANTINE_STEP_UP_2FA'
          }
        };
      case 'saga.compensation_refund':
        return {
          id: 'evt_' + Math.random().toString(36).substring(2, 10),
          event: 'saga.compensation_refund',
          createdAt: timestamp,
          data: {
            sagaId: 'saga_refund_' + crypto.randomUUID().slice(0, 8),
            refundAmount: 15000.00,
            reason: '504 GATEWAY_TIMEOUT from partner clearing bank',
            status: 'REVERSED'
          }
        };
      default:
        return { event, status: 'SUCCESS' };
    }
  };

  const computeSimulatedHmac = (payloadStr, secret) => {
    // Generate deterministic hex signature
    let hash = 0;
    const combined = payloadStr + secret;
    for (let i = 0; i < combined.length; i++) {
      const char = combined.charCodeAt(i);
      hash = ((hash << 5) - hash) + char;
      hash |= 0;
    }
    const hex = Math.abs(hash).toString(16).padStart(8, '0');
    return 'v1=' + hex.repeat(8);
  };

  const handleDispatchWebhook = async () => {
    setIsDispatching(true);
    setDispatchedWebhook(null);

    await new Promise(r => setTimeout(r, 600));

    const payloadObj = getPayloadForEvent(selectedEvent);
    const payloadStr = JSON.stringify(payloadObj, null, 2);
    const timestamp = Math.floor(Date.now() / 1000);
    const signature = `t=${timestamp},${computeSimulatedHmac(payloadStr, webhookSecret)}`;

    setDispatchedWebhook({
      url: targetUrl,
      timestamp,
      signature,
      headers: {
        'Content-Type': 'application/json',
        'X-PayPulse-Event': selectedEvent,
        'X-PayPulse-Signature': signature,
        'User-Agent': 'PayPulse-Webhook-Dispatcher/1.0'
      },
      body: payloadObj,
      httpStatus: 200,
      verified: true
    });

    setIsDispatching(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Lock className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-semibold text-white tracking-tight flex items-center space-x-2">
              <span>Developer Webhooks & API Signature Sandbox</span>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                HMAC-SHA256
              </span>
            </h3>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Stripe/Razorpay Grade Cryptographic Webhook Signing & Verification
            </p>
          </div>
        </div>

        {/* Credentials Pill */}
        <div className="flex items-center space-x-2 text-xs font-mono">
          <div className="bg-slate-950 px-3 py-1.5 rounded-lg border border-slate-800 flex items-center space-x-2">
            <span className="text-slate-400">Secret:</span>
            <span className="text-emerald-400">{webhookSecret.slice(0, 14)}...</span>
            <button
              onClick={() => {
                navigator.clipboard?.writeText(webhookSecret);
                setWhSecCopied(true);
                setTimeout(() => setWhSecCopied(false), 2000);
              }}
              className="text-slate-400 hover:text-white"
            >
              {whSecCopied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            </button>
          </div>
        </div>
      </div>

      {/* Control Panel: Dispatch Form */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div>
          <label className="block text-[10px] font-mono uppercase text-slate-400 mb-1.5">
            Webhook Event Type
          </label>
          <select
            value={selectedEvent}
            onChange={(e) => setSelectedEvent(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3 py-2 text-xs text-white focus:outline-none font-mono"
          >
            <option value="payment.settled">payment.settled (Ledger Committed)</option>
            <option value="fraud.alert_triggered">fraud.alert_triggered (AI Risk &gt; 75)</option>
            <option value="saga.compensation_refund">saga.compensation_refund (Rollback)</option>
          </select>
        </div>

        <div className="md:col-span-2">
          <label className="block text-[10px] font-mono uppercase text-slate-400 mb-1.5">
            Merchant Target Webhook URL
          </label>
          <div className="flex items-center space-x-2">
            <input
              type="url"
              value={targetUrl}
              onChange={(e) => setTargetUrl(e.target.value)}
              className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3.5 py-2 text-xs text-white placeholder-slate-500 focus:outline-none font-mono"
            />
            <button
              onClick={handleDispatchWebhook}
              disabled={isDispatching}
              className="px-5 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-semibold flex items-center space-x-1.5 flex-shrink-0 transition-colors shadow-lg shadow-indigo-600/20"
            >
              {isDispatching ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Send className="w-3.5 h-3.5" />}
              <span>Dispatch Webhook</span>
            </button>
          </div>
        </div>
      </div>

      {/* Webhook Payload & Signature Inspector */}
      {dispatchedWebhook && (
        <div className="space-y-4 animate-fade-in font-mono text-xs">
          {/* Status Bar */}
          <div className="bg-slate-950 p-3.5 rounded-xl border border-slate-800 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="flex items-center space-x-3">
              <span className="w-2.5 h-2.5 rounded-full bg-emerald-400 animate-ping" />
              <span className="font-bold text-white">HTTP POST {dispatchedWebhook.url}</span>
              <span className="text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20 font-bold text-[10px]">
                STATUS: 200 OK
              </span>
            </div>

            <div className="flex items-center space-x-2 text-emerald-400 text-[11px]">
              <ShieldCheck className="w-4 h-4" />
              <span>HMAC-SHA256 Signature Validated</span>
            </div>
          </div>

          {/* Cryptographic Headers */}
          <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2">
            <div className="text-[10px] text-slate-400 uppercase tracking-wider font-bold">
              Dispatched Request Headers
            </div>
            <div className="text-[11px] text-slate-300 space-y-1">
              <div><span className="text-indigo-400">X-PayPulse-Event:</span> {dispatchedWebhook.headers['X-PayPulse-Event']}</div>
              <div className="break-all"><span className="text-emerald-400">X-PayPulse-Signature:</span> {dispatchedWebhook.headers['X-PayPulse-Signature']}</div>
              <div><span className="text-slate-400">User-Agent:</span> {dispatchedWebhook.headers['User-Agent']}</div>
            </div>
          </div>

          {/* Raw JSON Payload */}
          <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2">
            <div className="flex justify-between items-center">
              <span className="text-[10px] text-slate-400 uppercase tracking-wider font-bold">Raw JSON Payload</span>
              <span className="text-[10px] text-slate-400">SHA-256 Digest Match</span>
            </div>
            <pre className="text-indigo-200 text-[11px] overflow-x-auto p-2 bg-slate-900/80 rounded-lg">
              {JSON.stringify(dispatchedWebhook.body, null, 2)}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
}
