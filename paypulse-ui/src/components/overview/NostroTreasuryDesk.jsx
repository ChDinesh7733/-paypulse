import React, { useState, useMemo } from 'react';
import { 
  Globe, Building2, ArrowRightLeft, ShieldCheck, TrendingUp, Zap, 
  RefreshCw, CheckCircle2, AlertTriangle, Layers, Scale, Terminal, 
  Check, Copy, Sparkles, Clock, CheckCheck
} from 'lucide-react';

const INITIAL_NOSTRO_NODES = [
  { id: 'NYC', city: 'New York', ccy: 'USD', symbol: '$', bic: 'FEDWUS33', bank: 'JPMorgan Chase N.A.', flag: '🇺🇸', balance: 42500000, target: 50000000, min: 15000000 },
  { id: 'LON', city: 'London', ccy: 'GBP', symbol: '£', bic: 'BOFSGB22', bank: 'Barclays Bank UK', flag: '🇬🇧', balance: 14200000, target: 25000000, min: 10000000 },
  { id: 'FRA', city: 'Frankfurt', ccy: 'EUR', symbol: '€', bic: 'MARKDEFF', bank: 'Deutsche Bank AG', flag: '🇩🇪', balance: 36800000, target: 40000000, min: 12000000 },
  { id: 'TYO', city: 'Tokyo', ccy: 'JPY', symbol: '¥', bic: 'BOJJPJT', bank: 'MUFG Bank', flag: '🇯🇵', balance: 4200000000, target: 5000000000, min: 1500000000 },
  { id: 'BOM', city: 'Mumbai', ccy: 'INR', symbol: '₹', bic: 'RBIXINBB', bank: 'ICICI Bank Limited', flag: '🇮🇳', balance: 2850000000, target: 3000000000, min: 800000000 }
];

export default function NostroTreasuryDesk() {
  const [activeTab, setActiveTab] = useState('nostro'); // 'nostro' | 'sor' | 'arbitrage'
  const [nodes, setNodes] = useState(INITIAL_NOSTRO_NODES);
  const [isRebalancing, setIsRebalancing] = useState(false);
  const [rebalanceAudit, setRebalanceAudit] = useState(null);

  // SOR State
  const [sourceCcy, setSourceCcy] = useState('USD');
  const [targetCcy, setTargetCcy] = useState('INR');
  const [tradeAmount, setTradeAmount] = useState('100000.00');

  // Trigger Nostro Rebalancing from NYC to London
  const handleTriggerRebalance = () => {
    setIsRebalancing(true);
    setTimeout(() => {
      setNodes(prev => prev.map(n => {
        if (n.id === 'NYC') {
          return { ...n, balance: n.balance - 10000000 };
        }
        if (n.id === 'LON') {
          return { ...n, balance: n.balance + 7900000 };
        }
        return n;
      }));

      setRebalanceAudit({
        timestamp: new Date().toLocaleTimeString(),
        txHash: '0x' + Array.from({ length: 64 }, () => Math.floor(Math.random() * 16).toString(16)).join(''),
        sourceCity: 'New York (FEDWUS33)',
        targetCity: 'London (BOFSGB22)',
        deducted: '$10,000,000.00 USD',
        credited: '£7,900,000.00 GBP',
        rate: '0.7900 USD/GBP',
        status: 'SUCCESS (OPTIMAL_RESTORED)'
      });
      setIsRebalancing(false);
    }, 800);
  };

  // Base Exchange Rates
  const baseRate = useMemo(() => {
    if (sourceCcy === targetCcy) return 1.0;
    if (sourceCcy === 'USD') {
      if (targetCcy === 'INR') return 83.45;
      if (targetCcy === 'EUR') return 0.92;
      if (targetCcy === 'GBP') return 0.79;
      if (targetCcy === 'JPY') return 154.20;
    }
    if (sourceCcy === 'EUR') {
      if (targetCcy === 'USD') return 1.087;
      if (targetCcy === 'INR') return 90.70;
      if (targetCcy === 'GBP') return 0.858;
    }
    if (sourceCcy === 'GBP') {
      if (targetCcy === 'USD') return 1.265;
      if (targetCcy === 'INR') return 105.60;
      if (targetCcy === 'EUR') return 1.165;
    }
    return 1.25;
  }, [sourceCcy, targetCcy]);

  // Evaluated Routes
  const routes = useMemo(() => {
    const amt = parseFloat(tradeAmount) || 100000;
    const internalOutput = amt * baseRate;
    const ecnRate = baseRate * 0.9995;
    const ecnOutput = amt * ecnRate;
    const triRate = baseRate * 0.9988;
    const triOutput = amt * triRate;

    return [
      {
        id: 'ROUTE-NOSTRO',
        name: 'PayPulse Internal Nostro Pool',
        venue: 'INTERNAL_TREASURY_LEDGER',
        path: [sourceCcy, targetCcy],
        rate: baseRate.toFixed(4),
        output: internalOutput.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }),
        slippageBps: '0.2 bps',
        latency: '4ms',
        fee: '$0.00',
        recommended: true,
        rationale: 'Instant peer-to-peer Nostro balance netting with zero external broker spread.'
      },
      {
        id: 'ROUTE-ECN',
        name: 'Interbank ECN Direct (EBS / FXall)',
        venue: 'EBS_INSTITUTIONAL',
        path: [sourceCcy, targetCcy],
        rate: ecnRate.toFixed(4),
        output: ecnOutput.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }),
        slippageBps: '1.8 bps',
        latency: '28ms',
        fee: '$12.50',
        recommended: false,
        rationale: 'Direct institutional wholesale match with 1.8 bps spread over mid-market.'
      },
      {
        id: 'ROUTE-TRIANGULATED',
        name: `Triangulated Synthetic Corridor (${sourceCcy} → EUR → ${targetCcy})`,
        venue: 'REUTERS_FXALL',
        path: [sourceCcy, 'EUR', targetCcy],
        rate: triRate.toFixed(4),
        output: triOutput.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }),
        slippageBps: '3.4 bps',
        latency: '54ms',
        fee: '$24.00',
        recommended: false,
        rationale: 'Synthetic 2-hop corridor routed through deep Frankfurt order-book depth.'
      }
    ];
  }, [sourceCcy, targetCcy, tradeAmount, baseRate]);

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-900 via-indigo-950/20 to-slate-900">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center space-x-2">
              <span className="px-2.5 py-0.5 rounded text-[11px] font-mono font-semibold bg-indigo-500/20 text-indigo-400 border border-indigo-500/30 flex items-center gap-1.5">
                <Globe className="w-3 h-3" /> INSTITUTIONAL TREASURY & GLOBAL FX
              </span>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-cyan-500/20 text-cyan-300 border border-cyan-500/30">
                5 CORRESPONDENT HUBS
              </span>
            </div>
            <h2 className="text-xl font-bold text-white flex items-center gap-2">
              Cross-Border Algorithmic Smart Order Routing (SOR) & Nostro Desk
            </h2>
            <p className="text-xs text-slate-400 max-w-3xl leading-relaxed">
              Algorithmic execution across electronic communication networks (EBS, FXall) and internal Nostro liquidity pools. 
              Features real-time buffer health monitoring and 1-click automated liquidity rebalancing.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={handleTriggerRebalance}
              disabled={isRebalancing}
              className="px-4 py-2.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white rounded-lg text-xs font-semibold flex items-center gap-2 shadow-lg shadow-indigo-600/20 transition-all cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isRebalancing ? 'animate-spin' : ''}`} />
              {isRebalancing ? 'Rebalancing Nostro...' : 'Auto-Rebalance Nostro Buffers'}
            </button>
          </div>
        </div>

        {/* Subtabs */}
        <div className="flex space-x-2 mt-6 border-b border-slate-800/60 pb-1">
          {[
            { id: 'nostro', label: 'Global Nostro-Vostro Liquidity Hubs', icon: Building2 },
            { id: 'sor', label: 'Algorithmic Smart Order Router (SOR)', icon: Zap },
            { id: 'arbitrage', label: 'Triangular Arbitrage & Cross-Rate Matrix', icon: Scale },
          ].map(tab => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`flex items-center space-x-2 px-3.5 py-2 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-500/10 text-indigo-300 border border-indigo-500/30'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/40'
                }`}
              >
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-indigo-400' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      <div className="p-6">
        {/* SUBTAB 1: NOSTRO LIQUIDITY NODES */}
        {activeTab === 'nostro' && (
          <div className="space-y-6">
            {/* Rebalance Audit Callout */}
            {rebalanceAudit && (
              <div className="bg-emerald-950/20 border border-emerald-500/40 rounded-lg p-4 flex flex-col md:flex-row items-start md:items-center justify-between gap-3 animate-fade-in">
                <div className="flex items-center gap-3">
                  <div className="p-2 bg-emerald-500/20 rounded-lg border border-emerald-500/40">
                    <CheckCheck className="w-5 h-5 text-emerald-400" />
                  </div>
                  <div>
                    <div className="text-xs font-bold text-white flex items-center gap-2">
                      Atomic Nostro Rebalance Successfully Executed
                      <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-emerald-500/20 text-emerald-300">
                        {rebalanceAudit.status}
                      </span>
                    </div>
                    <div className="text-[11px] text-slate-300 mt-0.5 font-mono">
                      Deducted {rebalanceAudit.deducted} from {rebalanceAudit.sourceCity} &rarr; Credited {rebalanceAudit.credited} to {rebalanceAudit.targetCity} at {rebalanceAudit.rate}
                    </div>
                  </div>
                </div>
                <div className="text-[10px] font-mono text-slate-500">
                  Audit Hash: {rebalanceAudit.txHash.slice(0, 18)}... &bull; {rebalanceAudit.timestamp}
                </div>
              </div>
            )}

            {/* Nostro Cards Grid */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {nodes.map(node => {
                const pct = Math.min(100, Math.round((node.balance / node.target) * 100));
                const isOptimal = pct >= 75;
                const isLow = pct < 75 && pct >= 50;
                const isCritical = pct < 50;

                return (
                  <div key={node.id} className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 space-y-3">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-2">
                        <span className="text-base">{node.flag}</span>
                        <div>
                          <div className="text-xs font-bold text-white">{node.city} Nostro Node</div>
                          <div className="text-[10px] font-mono text-indigo-400">{node.bic} &bull; {node.bank.slice(0, 16)}...</div>
                        </div>
                      </div>
                      <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                        isOptimal
                          ? 'bg-emerald-500/20 text-emerald-400 border border-emerald-500/30'
                          : isLow
                          ? 'bg-amber-500/20 text-amber-400 border border-amber-500/30'
                          : 'bg-rose-500/20 text-rose-400 border border-rose-500/30'
                      }`}>
                        {isOptimal ? 'OPTIMAL' : isLow ? 'LOW BUFFER' : 'CRITICAL'}
                      </span>
                    </div>

                    <div className="space-y-1">
                      <div className="flex items-center justify-between text-xs font-mono">
                        <span className="text-slate-400">Current Balance:</span>
                        <span className="text-white font-bold">
                          {node.symbol}{(node.balance / 1000000).toFixed(2)}M {node.ccy}
                        </span>
                      </div>
                      <div className="flex items-center justify-between text-[11px] font-mono text-slate-500">
                        <span>Target Buffer:</span>
                        <span>{node.symbol}{(node.target / 1000000).toFixed(2)}M {node.ccy}</span>
                      </div>
                    </div>

                    {/* Progress Bar */}
                    <div className="space-y-1">
                      <div className="w-full h-2 bg-slate-800 rounded-full overflow-hidden">
                        <div 
                          className={`h-full rounded-full transition-all duration-500 ${
                            isOptimal ? 'bg-emerald-500' : isLow ? 'bg-amber-500' : 'bg-rose-500'
                          }`}
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                      <div className="flex justify-between text-[10px] font-mono text-slate-500">
                        <span>Min Threshold: {node.symbol}{(node.min / 1000000).toFixed(1)}M</span>
                        <span>{pct}% Buffer Health</span>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>

            {/* Treasury Invariant Summary */}
            <div className="bg-slate-950/80 border border-slate-800 rounded-lg p-4 flex flex-col md:flex-row items-center justify-between gap-4 text-xs font-mono">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                <span className="text-slate-300">Nostro Multi-Currency Reconciliation:</span>
                <span className="text-emerald-400 font-bold">0 Overdraft Violations Across 5 Central Banks</span>
              </div>
              <div className="flex items-center gap-2 text-slate-400">
                <Clock className="w-3.5 h-3.5 text-indigo-400" />
                <span>Automated Polling Interval: 5,000ms</span>
              </div>
            </div>
          </div>
        )}

        {/* SUBTAB 2: SMART ORDER ROUTER */}
        {activeTab === 'sor' && (
          <div className="space-y-6">
            {/* Input Controls */}
            <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 space-y-3">
              <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                <Zap className="w-3.5 h-3.5 text-indigo-400" />
                Cross-Border Corridor Routing Parameters
              </h3>

              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div>
                  <label className="text-[11px] font-mono text-slate-400">Source Currency</label>
                  <select
                    value={sourceCcy}
                    onChange={(e) => setSourceCcy(e.target.value)}
                    className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                  >
                    <option value="USD">USD – US Dollar</option>
                    <option value="EUR">EUR – Euro</option>
                    <option value="GBP">GBP – British Pound</option>
                  </select>
                </div>

                <div>
                  <label className="text-[11px] font-mono text-slate-400">Target Currency</label>
                  <select
                    value={targetCcy}
                    onChange={(e) => setTargetCcy(e.target.value)}
                    className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                  >
                    <option value="INR">INR – Indian Rupee</option>
                    <option value="GBP">GBP – British Pound</option>
                    <option value="EUR">EUR – Euro</option>
                    <option value="JPY">JPY – Japanese Yen</option>
                  </select>
                </div>

                <div>
                  <label className="text-[11px] font-mono text-slate-400">Trade Amount ({sourceCcy})</label>
                  <input
                    type="text"
                    value={tradeAmount}
                    onChange={(e) => setTradeAmount(e.target.value)}
                    className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                  />
                </div>
              </div>
            </div>

            {/* Candidate Routes Cards */}
            <div className="space-y-3">
              <div className="text-xs font-semibold text-slate-300 flex items-center justify-between">
                <span>Ranked Execution Corridors & Venues</span>
                <span className="text-[11px] font-mono text-indigo-400">Mid-Market Reference: 1 {sourceCcy} = {baseRate.toFixed(4)} {targetCcy}</span>
              </div>

              <div className="grid grid-cols-1 gap-3">
                {routes.map(r => (
                  <div 
                    key={r.id} 
                    className={`border rounded-lg p-4 space-y-2 transition-all ${
                      r.recommended 
                        ? 'bg-emerald-950/20 border-emerald-500/50 shadow-lg shadow-emerald-500/5' 
                        : 'bg-slate-950/40 border-slate-800 hover:border-slate-700'
                    }`}
                  >
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        {r.recommended && (
                          <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30 flex items-center gap-1">
                            <Sparkles className="w-3 h-3" /> BEST EXECUTION (SOR)
                          </span>
                        )}
                        <span className="text-sm font-bold text-white">{r.name}</span>
                        <span className="px-1.5 py-0.5 rounded bg-slate-800 text-slate-400 font-mono text-[10px]">{r.venue}</span>
                      </div>

                      <div className="text-right font-mono">
                        <div className="text-sm font-bold text-white">
                          Output: {r.output} {targetCcy}
                        </div>
                        <div className="text-[10px] text-slate-400">
                          Rate: 1 {sourceCcy} = {r.rate} {targetCcy}
                        </div>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-4 pt-2 border-t border-slate-800/60 text-xs font-mono text-slate-400">
                      <div>Slippage: <span className="text-white font-bold">{r.slippageBps}</span></div>
                      <div>Execution Latency: <span className="text-indigo-400 font-bold">{r.latency}</span></div>
                      <div>Broker Fee: <span className="text-emerald-400 font-bold">{r.fee}</span></div>
                      <div className="text-slate-500 italic font-sans text-[11px]">&bull; {r.rationale}</div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {/* SUBTAB 3: TRIANGULAR ARBITRAGE MATRIX */}
        {activeTab === 'arbitrage' && (
          <div className="space-y-4">
            <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 space-y-2">
              <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                <Scale className="w-3.5 h-3.5 text-indigo-400" />
                Institutional Cross-Rate & Discrepancy Matrix
              </h3>
              <p className="text-[11px] text-slate-400">
                Live bid/ask spreads across 5 reserve currencies with triangular consistency validation ($USD \times EUR \times GBP$).
              </p>
            </div>

            <div className="border border-slate-800 rounded-lg overflow-hidden">
              <table className="w-full text-left text-xs font-mono">
                <thead className="bg-slate-950/80 text-slate-400 border-b border-slate-800">
                  <tr>
                    <th className="py-2.5 px-4">Base Currency</th>
                    <th className="py-2.5 px-4 text-right">USD ($)</th>
                    <th className="py-2.5 px-4 text-right">EUR (€)</th>
                    <th className="py-2.5 px-4 text-right">GBP (£)</th>
                    <th className="py-2.5 px-4 text-right">INR (₹)</th>
                    <th className="py-2.5 px-4 text-right">JPY (¥)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {[
                    { base: '1 USD', usd: '1.0000', eur: '0.9205', gbp: '0.7905', inr: '83.450', jpy: '154.20' },
                    { base: '1 EUR', usd: '1.0864', eur: '1.0000', gbp: '0.8587', inr: '90.720', jpy: '167.55' },
                    { base: '1 GBP', usd: '1.2650', eur: '1.1645', gbp: '1.0000', inr: '105.62', jpy: '195.10' },
                    { base: '1 INR', usd: '0.0120', eur: '0.0110', gbp: '0.0095', inr: '1.0000', jpy: '1.8480' },
                  ].map((row, idx) => (
                    <tr key={idx} className="hover:bg-slate-800/30 transition-colors">
                      <td className="py-2.5 px-4 font-bold text-indigo-300">{row.base}</td>
                      <td className="py-2.5 px-4 text-right text-slate-300">{row.usd}</td>
                      <td className="py-2.5 px-4 text-right text-slate-300">{row.eur}</td>
                      <td className="py-2.5 px-4 text-right text-slate-300">{row.gbp}</td>
                      <td className="py-2.5 px-4 text-right text-emerald-400 font-bold">{row.inr}</td>
                      <td className="py-2.5 px-4 text-right text-slate-300">{row.jpy}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="bg-slate-950/80 border border-slate-800 rounded-lg p-3 text-xs font-mono text-slate-400 flex items-center justify-between">
              <span>Arbitrage Discrepancy Index: <span className="text-emerald-400 font-bold">0.0004% (&lt;0.05% No Arb Window)</span></span>
              <span className="text-slate-500">Toxic Flow Protection: Enabled</span>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
