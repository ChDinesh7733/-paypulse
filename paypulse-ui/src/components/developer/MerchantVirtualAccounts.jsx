import React, { useState } from 'react';
import { Key, Building2, QrCode, Copy, Check, Plus, RefreshCw, Shield, Globe, ArrowRight, Zap, CheckCircle2 } from 'lucide-react';

const INITIAL_VIRTUAL_ACCOUNTS = [
  {
    id: 'va_usr_flipkart_01',
    customerName: 'Flipkart Wholesale Collections',
    virtualAccountNo: 'PAYPULSE99410023',
    ifsc: 'ICIC0000011',
    vpa: 'flipkart.b2b@paypulse',
    currency: 'INR',
    balance: 845000.00,
    settlementCycle: 'T+0 (Instant)',
    status: 'ACTIVE',
    createdAt: '2026-11-01'
  },
  {
    id: 'va_usr_swiggy_02',
    customerName: 'Swiggy Merchant Rider Escrow',
    virtualAccountNo: 'PAYPULSE99410088',
    ifsc: 'ICIC0000011',
    vpa: 'swiggy.fleet@paypulse',
    currency: 'INR',
    balance: 312000.00,
    settlementCycle: 'T+0 (Instant)',
    status: 'ACTIVE',
    createdAt: '2026-11-04'
  },
  {
    id: 'va_usr_stripe_fx',
    customerName: 'Stripe Cross-Border Virtual IBAN',
    virtualAccountNo: 'GB82PAYP00994188234100',
    ifsc: 'BARCGB22',
    vpa: 'stripe.crossborder@paypulse',
    currency: 'EUR',
    balance: 14500.00,
    settlementCycle: 'T+1 (End of Day)',
    status: 'ACTIVE',
    createdAt: '2026-11-08'
  }
];

export default function MerchantVirtualAccounts() {
  const [virtualAccounts, setVirtualAccounts] = useState(INITIAL_VIRTUAL_ACCOUNTS);
  const [copiedKey, setCopiedKey] = useState(null);
  const [isGenerating, setIsGenerating] = useState(false);
  const [settlementMode, setSettlementMode] = useState('T+0');
  const [autoSweepActive, setAutoSweepActive] = useState(true);
  const [actionAlert, setActionAlert] = useState(null);

  const copyToClipboard = (text, id) => {
    navigator.clipboard?.writeText(text);
    setCopiedKey(id);
    setTimeout(() => setCopiedKey(null), 2000);
  };

  const handleGenerateVirtualAccount = async () => {
    setIsGenerating(true);
    await new Promise(r => setTimeout(r, 650));

    const randomSuffix = Math.floor(1000 + Math.random() * 9000);
    const newVA = {
      id: 'va_cust_' + randomSuffix,
      customerName: `Enterprise Client Corp #${randomSuffix}`,
      virtualAccountNo: `PAYPULSE9941${randomSuffix}`,
      ifsc: 'ICIC0000011',
      vpa: `client.${randomSuffix}@paypulse`,
      currency: 'INR',
      balance: 0.00,
      settlementCycle: settlementMode + ' (Instant)',
      status: 'ACTIVE',
      createdAt: new Date().toISOString().slice(0, 10)
    };

    setVirtualAccounts(prev => [newVA, ...prev]);
    setActionAlert({
      type: 'success',
      message: `Provisioned Dynamic Virtual Account ${newVA.virtualAccountNo} (VPA: ${newVA.vpa}) with auto-reconciliation webhook.`
    });
    setIsGenerating(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Building2 className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Multi-Tenant Merchant Portal & Virtual Accounts Studio
              </h3>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                Smart Inward Routing
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Programmatic generation of dedicated bank accounts and Virtual UPI VPAs for automated B2B customer reconciliation
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-2 text-xs font-mono">
          <button
            onClick={handleGenerateVirtualAccount}
            disabled={isGenerating}
            className="flex items-center space-x-1.5 px-3.5 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl transition-all shadow-md shadow-indigo-600/20 disabled:opacity-50"
          >
            {isGenerating ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Plus className="w-3.5 h-3.5" />}
            <span>Provision Dynamic Virtual Account</span>
          </button>
        </div>
      </div>

      {/* Action Notification Alert */}
      {actionAlert && (
        <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-xs text-emerald-300 flex items-center justify-between animate-fade-in font-mono">
          <div className="flex items-center space-x-2">
            <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" />
            <span>{actionAlert.message}</span>
          </div>
          <button onClick={() => setActionAlert(null)} className="text-slate-400 hover:text-white">✕</button>
        </div>
      )}

      {/* Merchant API Keys & Config Strip */}
      <div className="bg-slate-950/60 p-4 rounded-xl border border-slate-800/80 space-y-3 font-mono text-xs">
        <div className="flex justify-between items-center text-slate-400 border-b border-slate-800/80 pb-2">
          <span className="font-semibold text-white">Merchant API Credentials (Live Production)</span>
          <span className="text-[10px] text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20">
            IP Whitelist Active: 3 Allowed CIDRs
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-[11px]">
          <div className="bg-slate-900/80 p-2.5 rounded-lg border border-slate-800 flex items-center justify-between">
            <div>
              <span className="text-slate-500 text-[10px] block">PUBLISHABLE CLIENT KEY</span>
              <span className="text-slate-300">pk_live_paypulse_9941a87b2c01</span>
            </div>
            <button
              onClick={() => copyToClipboard('pk_live_paypulse_9941a87b2c01', 'pk')}
              className="text-slate-400 hover:text-white p-1"
            >
              {copiedKey === 'pk' ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            </button>
          </div>

          <div className="bg-slate-900/80 p-2.5 rounded-lg border border-slate-800 flex items-center justify-between">
            <div>
              <span className="text-slate-500 text-[10px] block">SECRET SERVER KEY</span>
              <span className="text-emerald-400">sk_live_paypulse_••••••••••••3d2e</span>
            </div>
            <button
              onClick={() => copyToClipboard('sk_live_paypulse_5514f77c3d2e', 'sk')}
              className="text-slate-400 hover:text-white p-1"
            >
              {copiedKey === 'sk' ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            </button>
          </div>
        </div>

        {/* Settlement Preferences */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between pt-2 border-t border-slate-800/80 gap-3 text-[11px]">
          <div className="flex items-center space-x-3">
            <span className="text-slate-400">Settlement Cadence:</span>
            <div className="flex bg-slate-900 rounded-lg p-0.5 border border-slate-800">
              <button
                onClick={() => setSettlementMode('T+0')}
                className={`px-2 py-0.5 rounded text-[10px] ${settlementMode === 'T+0' ? 'bg-indigo-600 text-white font-bold' : 'text-slate-400'}`}
              >
                T+0 Instant
              </button>
              <button
                onClick={() => setSettlementMode('T+1')}
                className={`px-2 py-0.5 rounded text-[10px] ${settlementMode === 'T+1' ? 'bg-indigo-600 text-white font-bold' : 'text-slate-400'}`}
              >
                T+1 Daily
              </button>
            </div>
          </div>

          <div className="flex items-center space-x-2">
            <span className="text-slate-400">Auto-Sweep to Primary Escrow:</span>
            <button
              onClick={() => setAutoSweepActive(prev => !prev)}
              className={`text-[10px] px-2 py-0.5 rounded border ${
                autoSweepActive ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30' : 'bg-slate-800 text-slate-400'
              }`}
            >
              {autoSweepActive ? 'Active (Sweep > ₹1L)' : 'Disabled'}
            </button>
          </div>
        </div>
      </div>

      {/* Virtual Accounts Grid */}
      <div className="space-y-3">
        <div className="flex justify-between items-center text-xs">
          <span className="font-semibold text-white">Active Virtual Inward Accounts & Smart VPAs</span>
          <span className="text-[11px] font-mono text-slate-400">Total Provisioned: {virtualAccounts.length}</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          {virtualAccounts.map((va) => (
            <div
              key={va.id}
              className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-3 text-xs font-mono"
            >
              <div className="flex justify-between items-start">
                <div>
                  <h4 className="font-semibold text-white text-sm tracking-tight truncate max-w-[180px]">
                    {va.customerName}
                  </h4>
                  <span className="text-[10px] text-indigo-400">{va.id}</span>
                </div>
                <span className="text-[10px] bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-1.5 py-0.5 rounded">
                  {va.status}
                </span>
              </div>

              <div className="bg-slate-900/80 p-2.5 rounded-lg border border-slate-800 space-y-1 text-[11px]">
                <div className="flex justify-between text-slate-400">
                  <span>Virtual A/C:</span>
                  <span className="text-white font-bold">{va.virtualAccountNo}</span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Routing IFSC:</span>
                  <span className="text-slate-200">{va.ifsc}</span>
                </div>
                <div className="flex justify-between text-slate-400">
                  <span>Inward VPA:</span>
                  <span className="text-indigo-300 truncate max-w-[140px]">{va.vpa}</span>
                </div>
              </div>

              <div className="flex justify-between items-center pt-1 border-t border-slate-800/80 text-[11px]">
                <div>
                  <span className="text-slate-500 text-[10px] block">COLLECTED BALANCE</span>
                  <span className="text-sm font-bold text-white">
                    {va.currency === 'INR' ? '₹' : '€'}{va.balance.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                  </span>
                </div>
                <span className="text-[10px] text-slate-400 bg-slate-900 px-2 py-0.5 rounded border border-slate-800">
                  {va.settlementCycle}
                </span>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
