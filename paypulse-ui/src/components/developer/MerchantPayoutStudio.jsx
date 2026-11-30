import React, { useState } from 'react';
import { 
  Building2, ArrowDownToLine, Zap, CheckCircle2, Clock, 
  DollarSign, ShieldCheck, RefreshCw, CreditCard, Layers, Sparkles 
} from 'lucide-react';

export default function MerchantPayoutStudio() {
  const [merchants, setMerchants] = useState([
    {
      id: 'acct_merch_shopify_01',
      name: 'Shopify Premier Merchant Hub',
      grossBalance: 142500.00,
      availableBalance: 128250.00,
      rollingReserveBalance: 14250.00,
      reservePercent: 10.0,
      currency: 'USD',
      payoutSchedule: 'DAILY_AUTOMATIC'
    },
    {
      id: 'acct_merch_uber_eats_02',
      name: 'Uber Eats Regional Delivery Fleet',
      grossBalance: 84000.00,
      availableBalance: 79800.00,
      rollingReserveBalance: 4200.00,
      reservePercent: 5.0,
      currency: 'USD',
      payoutSchedule: 'INSTANT_ON_DEMAND'
    },
    {
      id: 'acct_merch_techcorp_03',
      name: 'TechCorp Global Cloud SaaS',
      grossBalance: 320000.00,
      availableBalance: 288000.00,
      rollingReserveBalance: 32000.00,
      reservePercent: 10.0,
      currency: 'USD',
      payoutSchedule: 'WEEKLY_FRIDAY'
    }
  ]);

  const [selectedMerchantId, setSelectedMerchantId] = useState('acct_merch_shopify_01');
  const selectedMerchant = merchants.find(m => m.id === selectedMerchantId) || merchants[0];

  const [payoutAmount, setPayoutAmount] = useState('25000');
  const [selectedRail, setSelectedRail] = useState('VISA_DIRECT_OCT');
  const [destinationAccount, setDestinationAccount] = useState('Visa Debit •••• 9011');
  const [isDispatching, setIsDispatching] = useState(false);
  const [latestPayout, setLatestPayout] = useState(null);

  const [payoutLogs, setPayoutLogs] = useState([
    {
      id: 'po_pay_b97f9f8d',
      merchantName: 'Shopify Premier Merchant Hub',
      rail: 'VISA_DIRECT_OCT',
      grossAmount: 1000.00,
      fee: 15.00,
      netAmount: 985.00,
      networkRef: 'OCT-REF-28335795',
      batchHash: '0x3a4b912c0192e8fa440184b2',
      status: 'SETTLED',
      latencyMs: 18,
      timestamp: '12 mins ago'
    },
    {
      id: 'po_pay_2b4c22eb',
      merchantName: 'Shopify Premier Merchant Hub',
      rail: 'FEDNOW_RTP',
      grossAmount: 2000.00,
      fee: 0.25,
      netAmount: 1999.75,
      networkRef: 'FED-RTP-60680151',
      batchHash: '0x99214710ab98124efac09121',
      status: 'SETTLED',
      latencyMs: 4,
      timestamp: '35 mins ago'
    },
    {
      id: 'po_pay_44375d43',
      merchantName: 'TechCorp Global Cloud SaaS',
      rail: 'STANDARD_ACH_T1',
      grossAmount: 5000.00,
      fee: 0.00,
      netAmount: 5000.00,
      networkRef: 'ACH-BAT-45757442',
      batchHash: '0x882a991823101902bbff4812',
      status: 'SETTLED',
      latencyMs: 81,
      timestamp: '2 hours ago'
    }
  ]);

  const railsConfig = {
    VISA_DIRECT_OCT: {
      name: 'Visa Direct Push-to-Card (OCT)',
      sla: 'Instant (< 30 sec)',
      feeText: '1.5% fee ($15.00 cap)',
      calcFee: (amt) => Math.min(15.00, Math.max(0.50, +(amt * 0.015).toFixed(2))),
      badge: 'OCT MTI 0200'
    },
    FEDNOW_RTP: {
      name: 'FedNow Real-Time Rail',
      sla: 'Instant (< 5 sec)',
      feeText: '$0.25 flat fee',
      calcFee: () => 0.25,
      badge: 'pacs.008 RTP'
    },
    STANDARD_ACH_T1: {
      name: 'Standard NACHA ACH Batch',
      sla: 'Next Day (T+1)',
      feeText: 'Free ($0.00)',
      calcFee: () => 0.00,
      badge: 'ACH Batch T+1'
    }
  };

  const amountNum = parseFloat(payoutAmount) || 0;
  const currentFee = railsConfig[selectedRail].calcFee(amountNum);
  const netDispatched = Math.max(0, amountNum - currentFee);

  const handleDispatchPayout = () => {
    if (amountNum <= 0 || amountNum > selectedMerchant.availableBalance) return;
    setIsDispatching(true);
    setLatestPayout(null);

    setTimeout(() => {
      const payoutId = `po_pay_${Math.random().toString(36).substring(2, 10)}`;
      const prefix = selectedRail === 'VISA_DIRECT_OCT' ? 'OCT-REF-' : selectedRail === 'FEDNOW_RTP' ? 'FED-RTP-' : 'ACH-BAT-';
      const networkRef = prefix + Math.floor(10000000 + Math.random() * 90000000);
      const batchHash = `0x${Math.random().toString(16).substring(2, 14)}882a`;

      // Deduct balance
      setMerchants(prev => prev.map(m => {
        if (m.id === selectedMerchant.id) {
          return {
            ...m,
            availableBalance: +(m.availableBalance - amountNum).toFixed(2),
            grossBalance: +(m.grossBalance - amountNum).toFixed(2)
          };
        }
        return m;
      }));

      const res = {
        id: payoutId,
        merchantName: selectedMerchant.name,
        rail: selectedRail,
        grossAmount: amountNum,
        fee: currentFee,
        netAmount: netDispatched,
        networkRef,
        batchHash,
        status: 'SETTLED',
        latencyMs: selectedRail === 'FEDNOW_RTP' ? 4 : selectedRail === 'VISA_DIRECT_OCT' ? 14 : 75,
        timestamp: 'Just now'
      };

      setLatestPayout(res);
      setPayoutLogs([res, ...payoutLogs]);
      setIsDispatching(false);
    }, 380);
  };

  const handleReleaseReserves = () => {
    const sweepAmt = +(selectedMerchant.rollingReserveBalance * 0.50).toFixed(2);
    setMerchants(prev => prev.map(m => {
      if (m.id === selectedMerchant.id) {
        return {
          ...m,
          availableBalance: +(m.availableBalance + sweepAmt).toFixed(2),
          rollingReserveBalance: +(m.rollingReserveBalance - sweepAmt).toFixed(2)
        };
      }
      return m;
    }));
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800/80 rounded-2xl p-6 shadow-2xl backdrop-blur-xl relative overflow-hidden">
      {/* Background Accent Glows */}
      <div className="absolute top-0 right-1/4 w-96 h-96 bg-emerald-500/5 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-0 left-1/3 w-80 h-80 bg-blue-500/5 rounded-full blur-3xl pointer-events-none" />

      {/* Header Banner */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800/80">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-gradient-to-br from-emerald-500/20 to-teal-500/10 border border-emerald-500/30 text-emerald-400">
              <ArrowDownToLine className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Automated Merchant Settlement & Real-Time Multi-Rail Payouts</h2>
                <span className="px-2.5 py-0.5 text-[10px] font-mono font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/30 rounded-full uppercase tracking-wider">
                  STRIPE CONNECT / ADYEN PLATFORMS
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Instant Push-to-Card (OCT MTI 0200) & FedNow RTP clearing with automated 90-day rolling reserve escrow
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <div className="px-3 py-1.5 rounded-xl bg-slate-950/70 border border-slate-800 text-xs flex items-center gap-2 font-mono">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span className="text-slate-300">Schedule: <strong className="text-emerald-400">{selectedMerchant.payoutSchedule}</strong></span>
          </div>
        </div>
      </div>

      {/* Merchant Selector Tabs */}
      <div className="mt-6 flex flex-wrap gap-2">
        {merchants.map(m => (
          <button
            key={m.id}
            onClick={() => setSelectedMerchantId(m.id)}
            className={`px-3.5 py-2 rounded-xl text-xs font-semibold border transition flex items-center gap-2 ${
              m.id === selectedMerchantId
                ? 'bg-slate-800/90 border-emerald-500/50 text-white shadow-md shadow-emerald-500/10'
                : 'bg-slate-950/60 border-slate-800/80 text-slate-400 hover:text-slate-200'
            }`}
          >
            <Building2 className="w-3.5 h-3.5 text-emerald-400" />
            <span>{m.name}</span>
          </button>
        ))}
      </div>

      {/* Tri-Bucket Balance Cards */}
      <div className="mt-6 grid grid-cols-1 md:grid-cols-3 gap-4">
        {/* Gross Account Balance */}
        <div className="p-4 rounded-xl bg-slate-950/70 border border-slate-800/80 space-y-1">
          <span className="text-[10px] font-mono uppercase tracking-wider text-slate-400">Gross Platform Balance</span>
          <div className="text-2xl font-bold font-mono text-white mt-1">
            ${selectedMerchant.grossBalance.toLocaleString(undefined, { minimumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500">Cumulative unsettled + settled volume</div>
        </div>

        {/* Available Payout Balance */}
        <div className="p-4 rounded-xl bg-slate-950/80 border border-emerald-500/40 shadow-lg shadow-emerald-500/5 space-y-1">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-mono uppercase tracking-wider text-emerald-400 font-semibold">Available for Payout</span>
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
          </div>
          <div className="text-2xl font-bold font-mono text-emerald-300 mt-1">
            ${selectedMerchant.availableBalance.toLocaleString(undefined, { minimumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400">Liquid funds ready for instant multi-rail sweep</div>
        </div>

        {/* Rolling Reserve Escrow */}
        <div className="p-4 rounded-xl bg-slate-950/70 border border-amber-500/30 space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-mono uppercase tracking-wider text-amber-400 font-semibold">
              {selectedMerchant.reservePercent}% Rolling Reserve Escrow
            </span>
            <button
              onClick={handleReleaseReserves}
              className="text-[10px] font-mono font-bold text-amber-300 hover:text-white underline transition"
            >
              Release 50% Mature
            </button>
          </div>
          <div className="text-2xl font-bold font-mono text-amber-300">
            ${selectedMerchant.rollingReserveBalance.toLocaleString(undefined, { minimumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono">90-Day Dispute & Chargeback Buffer</div>
        </div>
      </div>

      {/* Payout Dispatcher Bench */}
      <div className="mt-8 grid grid-cols-1 lg:grid-cols-12 gap-6">
        
        {/* Left: Rail Selector & Ticket Form */}
        <div className="lg:col-span-7 bg-slate-950/70 border border-slate-800/80 rounded-2xl p-6 space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-400 font-medium">
            <span>SELECT PAYOUT CLEARING RAIL</span>
            <span className="font-mono text-cyan-400 text-[11px]">Real-Time Core Clearing</span>
          </div>

          {/* Rail Radio Cards */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
            {Object.entries(railsConfig).map(([railKey, cfg]) => (
              <button
                key={railKey}
                onClick={() => setSelectedRail(railKey)}
                className={`p-3 rounded-xl border text-left transition flex flex-col justify-between space-y-2 ${
                  selectedRail === railKey
                    ? 'bg-slate-800/90 border-emerald-500/50 shadow-md shadow-emerald-500/10'
                    : 'bg-slate-900/60 border-slate-800/80 hover:border-slate-700/80 text-slate-400'
                }`}
              >
                <div>
                  <div className="flex items-center justify-between">
                    <span className="text-[10px] font-mono font-bold px-1.5 py-0.5 rounded bg-white/10 text-slate-300">
                      {cfg.badge}
                    </span>
                    <span className="font-mono text-[10px] text-emerald-400 font-semibold">{cfg.sla}</span>
                  </div>
                  <div className="text-xs font-bold text-slate-200 mt-2">{cfg.name}</div>
                </div>
                <div className="text-[10px] font-mono text-slate-400">{cfg.feeText}</div>
              </button>
            ))}
          </div>

          {/* Amount & Destination Inputs */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-2">
            <div>
              <label className="text-[11px] text-slate-400 font-mono">Payout Amount (USD)</label>
              <div className="relative mt-1">
                <DollarSign className="absolute left-3 top-2.5 w-4 h-4 text-slate-500" />
                <input
                  type="number"
                  value={payoutAmount}
                  onChange={(e) => setPayoutAmount(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-800 rounded-lg pl-9 pr-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-emerald-500"
                />
              </div>
            </div>

            <div>
              <label className="text-[11px] text-slate-400 font-mono">Destination Account</label>
              <input
                type="text"
                value={destinationAccount}
                onChange={(e) => setDestinationAccount(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-emerald-500 mt-1 font-mono"
              />
            </div>
          </div>

          {/* Quick Preset Buttons */}
          <div className="flex items-center gap-2">
            <span className="text-[10px] font-mono text-slate-400">Presets:</span>
            <button
              onClick={() => setPayoutAmount('5000')}
              className="px-2.5 py-1 text-[11px] font-mono bg-slate-900 border border-slate-800 rounded-lg text-slate-300 hover:border-emerald-500 transition"
            >
              $5,000
            </button>
            <button
              onClick={() => setPayoutAmount('25000')}
              className="px-2.5 py-1 text-[11px] font-mono bg-slate-900 border border-slate-800 rounded-lg text-slate-300 hover:border-emerald-500 transition"
            >
              $25,000
            </button>
            <button
              onClick={() => setPayoutAmount(selectedMerchant.availableBalance.toString())}
              className="px-2.5 py-1 text-[11px] font-mono bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 rounded-lg hover:bg-emerald-500/20 transition font-bold"
            >
              Max Available
            </button>
          </div>

          <button
            onClick={handleDispatchPayout}
            disabled={isDispatching || amountNum <= 0 || amountNum > selectedMerchant.availableBalance}
            className="w-full py-3 bg-gradient-to-r from-emerald-500 to-teal-600 hover:from-emerald-400 hover:to-teal-500 text-slate-950 font-bold rounded-xl text-xs flex items-center justify-center gap-2 transition shadow-lg shadow-emerald-500/20 disabled:opacity-50"
          >
            {isDispatching ? (
              <>
                <RefreshCw className="w-4 h-4 animate-spin" />
                <span>Executing Push-to-Card (OCT) Packet Dispatch...</span>
              </>
            ) : (
              <>
                <Zap className="w-4 h-4" />
                <span>Dispatch Instant Merchant Payout (${amountNum.toLocaleString()})</span>
              </>
            )}
          </button>
        </div>

        {/* Right: Real-Time Fee Calculation & Settlement Result */}
        <div className="lg:col-span-5 flex flex-col justify-between space-y-4">
          
          {/* Fee & Net Calculation Breakdown */}
          <div className="bg-slate-950/70 border border-slate-800/80 rounded-2xl p-6 space-y-4">
            <span className="text-xs text-slate-300 font-bold tracking-wide">DOUBLE-ENTRY SETTLEMENT BREAKDOWN</span>

            <div className="space-y-3 font-mono text-xs">
              <div className="flex items-center justify-between text-slate-400">
                <span>Requested Gross Payout</span>
                <span className="text-white font-bold">${amountNum.toLocaleString(undefined, { minimumFractionDigits: 2 })}</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Clearing Rail Processing Fee</span>
                <span className="text-rose-400 font-bold">-${currentFee.toFixed(2)}</span>
              </div>
              <div className="flex items-center justify-between text-slate-400">
                <span>Rolling Reserve Withheld</span>
                <span className="text-amber-400 font-bold">$0.00 (Escrowed at Auth)</span>
              </div>
              <div className="pt-3 border-t border-slate-800 flex items-center justify-between text-sm">
                <span className="font-bold text-slate-200">Net Merchant Funds Received</span>
                <span className="font-bold text-emerald-400">${netDispatched.toLocaleString(undefined, { minimumFractionDigits: 2 })}</span>
              </div>
            </div>

            <div className="text-[10px] text-slate-500 font-mono pt-2 border-t border-slate-800/60">
              Invariant: Gross Debit = Net Transfer Credit + Platform Fee Credit
            </div>
          </div>

          {/* Latest Execution Card */}
          {latestPayout && (
            <div className="p-4 rounded-xl border bg-emerald-950/30 border-emerald-500/40 text-emerald-300 animate-fade-in space-y-2">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                  <span className="font-bold text-sm">PAYOUT DISPATCHED &amp; SETTLED</span>
                </div>
                <span className="font-mono text-xs px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
                  {latestPayout.latencyMs}ms SLA
                </span>
              </div>
              <div className="font-mono text-xs text-slate-300">
                Network Reference: <strong className="text-cyan-400">{latestPayout.networkRef}</strong>
              </div>
              <div className="text-[11px] font-mono text-slate-400 truncate">
                Batch Root: {latestPayout.batchHash}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Real-Time Payout Settlement Stream Tape */}
      <div className="mt-8 border-t border-slate-800/80 pt-6">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2">
            <Layers className="w-4 h-4 text-emerald-400" />
            <h3 className="text-sm font-bold text-white tracking-wide">Live Merchant Payout Settlement Stream</h3>
          </div>
          <span className="text-xs font-mono text-slate-400">Core Settlement Queue</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                <th className="pb-3">PAYOUT ID</th>
                <th className="pb-3">MERCHANT</th>
                <th className="pb-3">RAIL</th>
                <th className="pb-3">GROSS AMOUNT</th>
                <th className="pb-3">FEE</th>
                <th className="pb-3">NET DISPATCHED</th>
                <th className="pb-3">NETWORK REF</th>
                <th className="pb-3">STATUS</th>
                <th className="pb-3">TIME</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/50">
              {payoutLogs.map(po => (
                <tr key={po.id} className="hover:bg-slate-800/20 transition">
                  <td className="py-2.5 text-slate-300 font-bold">{po.id.slice(-9)}</td>
                  <td className="py-2.5 text-white font-medium">{po.merchantName}</td>
                  <td className="py-2.5">
                    <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-slate-800 border border-slate-700 text-cyan-300">
                      {po.rail.replace('_', ' ')}
                    </span>
                  </td>
                  <td className="py-2.5 text-slate-300">${po.grossAmount.toLocaleString(undefined, { minimumFractionDigits: 2 })}</td>
                  <td className="py-2.5 text-rose-400">${po.fee.toFixed(2)}</td>
                  <td className="py-2.5 text-emerald-400 font-bold">${po.netAmount.toLocaleString(undefined, { minimumFractionDigits: 2 })}</td>
                  <td className="py-2.5 text-slate-400">{po.networkRef}</td>
                  <td className="py-2.5">
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                      {po.status}
                    </span>
                  </td>
                  <td className="py-2.5 text-slate-500">{po.timestamp}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
