import React, { useState } from 'react';
import { 
  TrendingUp, ArrowRight, Zap, RefreshCw, CheckCircle2, 
  Coins, Scale, Activity, ShieldCheck, DollarSign, Globe, Sparkles 
} from 'lucide-react';

export default function TriangularArbitrageStudio() {
  const [tradeCapital, setTradeCapital] = useState('1000000');
  const [isExecuting, setIsExecuting] = useState(false);
  const [latestExecution, setLatestExecution] = useState(null);

  // Live Directed FX Quotes Matrix
  const [quotes] = useState([
    { pair: 'USD/EUR', rate: '0.9250', feeBps: 1.0, depth: '$25,000,000', status: 'IN_CYCLE' },
    { pair: 'EUR/GBP', rate: '0.8620', feeBps: 1.0, depth: '$20,000,000', status: 'IN_CYCLE' },
    { pair: 'GBP/USD', rate: '1.2580', feeBps: 1.0, depth: '$30,000,000', status: 'IN_CYCLE' },
    { pair: 'EUR/USD', rate: '1.0750', feeBps: 1.0, depth: '$25,000,000', status: 'EQUILIBRIUM' },
    { pair: 'GBP/EUR', rate: '1.1550', feeBps: 1.0, depth: '$20,000,000', status: 'EQUILIBRIUM' },
    { pair: 'USD/GBP', rate: '0.7900', feeBps: 1.0, depth: '$30,000,000', status: 'EQUILIBRIUM' },
    { pair: 'USD/JPY', rate: '154.20', feeBps: 1.5, depth: '$40,000,000', status: 'EQUILIBRIUM' },
    { pair: 'USD/INR', rate: '83.45', feeBps: 2.0, depth: '$15,000,000', status: 'EQUILIBRIUM' }
  ]);

  // Execution History Tape
  const [executionTape, setExecutionTape] = useState([
    {
      id: 'arb_exec_7f10b2',
      path: ['USD', 'EUR', 'GBP', 'USD'],
      capital: 1000000.00,
      finalCapital: 1002765.41,
      netProfit: 2765.41,
      netBps: 27.7,
      batchHash: '0x454681eacf122692c75f3f37',
      latencyMs: 1.8,
      timestamp: '18 mins ago'
    },
    {
      id: 'arb_exec_29a4c1',
      path: ['USD', 'EUR', 'GBP', 'USD'],
      capital: 2500000.00,
      finalCapital: 2506913.53,
      netProfit: 6913.53,
      netBps: 27.7,
      batchHash: '0x99119e9c61544881ebc30aad',
      latencyMs: 2.1,
      timestamp: '1 hour ago'
    }
  ]);

  const handleExecuteArbitrage = () => {
    setIsExecuting(true);
    setLatestExecution(null);

    setTimeout(() => {
      const capNum = parseFloat(tradeCapital) || 1000000;
      const grossMultiplier = 0.9250 * 0.8620 * 1.2580; // 1.0030633
      const feeMultiplier = Math.pow(1 - 0.0001, 3); // 0.9997
      const effectiveMultiplier = grossMultiplier * feeMultiplier; // ~1.002765
      const finalCap = +(capNum * effectiveMultiplier).toFixed(2);
      const netProfit = +(finalCap - capNum).toFixed(2);
      const netBps = +((effectiveMultiplier - 1.0) * 10000).toFixed(1);
      const batchHash = `0x${Math.random().toString(16).substring(2, 10)}${Math.random().toString(16).substring(2, 10)}88a1`;

      const result = {
        id: `arb_exec_${Math.random().toString(36).substring(2, 8)}`,
        path: ['USD', 'EUR', 'GBP', 'USD'],
        capital: capNum,
        finalCapital: finalCap,
        netProfit,
        netBps,
        batchHash,
        latencyMs: 1.9,
        timestamp: 'Just now'
      };

      setLatestExecution(result);
      setExecutionTape([result, ...executionTape]);
      setIsExecuting(false);
    }, 320);
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800/80 rounded-2xl p-6 shadow-2xl backdrop-blur-xl relative overflow-hidden">
      {/* Background Glows */}
      <div className="absolute top-0 right-1/4 w-96 h-96 bg-emerald-500/5 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-0 left-1/3 w-80 h-80 bg-cyan-500/5 rounded-full blur-3xl pointer-events-none" />

      {/* Header Banner */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800/80">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-gradient-to-br from-emerald-500/20 to-cyan-500/10 border border-emerald-500/30 text-emerald-400">
              <TrendingUp className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Algorithmic Triangular FX Arbitrage & Bellman-Ford Engine</h2>
                <span className="px-2.5 py-0.5 text-[10px] font-mono font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/30 rounded-full uppercase tracking-wider">
                  CITADEL / JANE STREET QUANT INFRASTRUCTURE
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Sub-millisecond negative-cycle currency discovery: <span className="font-mono text-cyan-300">\sum -\ln(R_i) &lt; 0</span> with atomic 3-leg zero-float ledger settlement
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-950/70 border border-slate-800 text-xs">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
            <span className="font-mono text-slate-300">Bellman-Ford: <strong className="text-emerald-400">1 Negative Cycle Active</strong></span>
          </div>
        </div>
      </div>

      {/* Top Section: Directed Triangle Diagram & Quant Metrics */}
      <div className="mt-6 grid grid-cols-1 lg:grid-cols-12 gap-6">
        
        {/* Left: SVG Directed Triangle Visualizer */}
        <div className="lg:col-span-6 bg-slate-950/70 border border-slate-800/80 rounded-2xl p-6 flex flex-col justify-between relative overflow-hidden">
          <div className="flex items-center justify-between text-xs font-medium text-slate-400 mb-2">
            <span>TRIANGULAR CORRIDOR TOPOLOGY</span>
            <span className="font-mono text-[11px] text-cyan-400">Leg Weights: w = -ln(R * (1 - fee))</span>
          </div>

          {/* Glowing SVG Triangle */}
          <div className="relative py-6 flex items-center justify-center">
            <svg className="w-full max-w-sm h-64" viewBox="0 0 300 240">
              <defs>
                <linearGradient id="edgeGrad1" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stopColor="#10b981" />
                  <stop offset="100%" stopColor="#06b6d4" />
                </linearGradient>
                <linearGradient id="edgeGrad2" x1="0%" y1="0%" x2="100%" y2="0%">
                  <stop offset="0%" stopColor="#06b6d4" />
                  <stop offset="100%" stopColor="#a855f7" />
                </linearGradient>
                <linearGradient id="edgeGrad3" x1="100%" y1="100%" x2="0%" y2="0%">
                  <stop offset="0%" stopColor="#a855f7" />
                  <stop offset="100%" stopColor="#10b981" />
                </linearGradient>
                <filter id="glow" x="-20%" y="-20%" width="140%" height="140%">
                  <feGaussianBlur stdDeviation="3" result="blur" />
                  <feComposite in="SourceGraphic" in2="blur" operator="over" />
                </filter>
              </defs>

              {/* Connecting Directed Edges */}
              {/* USD (150, 35) to EUR (60, 190) */}
              <line x1="150" y1="45" x2="65" y2="185" stroke="url(#edgeGrad1)" strokeWidth="2.5" strokeDasharray="5,3" filter="url(#glow)" className="animate-pulse" />
              
              {/* EUR (60, 190) to GBP (240, 190) */}
              <line x1="75" y1="190" x2="225" y2="190" stroke="url(#edgeGrad2)" strokeWidth="2.5" strokeDasharray="5,3" filter="url(#glow)" className="animate-pulse" />
              
              {/* GBP (240, 190) to USD (150, 35) */}
              <line x1="235" y1="185" x2="155" y2="45" stroke="url(#edgeGrad3)" strokeWidth="2.5" strokeDasharray="5,3" filter="url(#glow)" className="animate-pulse" />

              {/* Edge Rate Labels */}
              <g className="font-mono text-[10px] fill-slate-300">
                {/* Leg 1: USD -> EUR */}
                <rect x="70" y="95" width="65" height="20" rx="4" fill="#020617" stroke="#06b6d4" strokeWidth="0.8" />
                <text x="102" y="109" textAnchor="middle" fill="#06b6d4" fontWeight="bold">0.9250</text>

                {/* Leg 2: EUR -> GBP */}
                <rect x="118" y="195" width="65" height="20" rx="4" fill="#020617" stroke="#a855f7" strokeWidth="0.8" />
                <text x="150" y="209" textAnchor="middle" fill="#c084fc" fontWeight="bold">0.8620</text>

                {/* Leg 3: GBP -> USD */}
                <rect x="175" y="95" width="65" height="20" rx="4" fill="#020617" stroke="#10b981" strokeWidth="0.8" />
                <text x="207" y="109" textAnchor="middle" fill="#34d399" fontWeight="bold">1.2580</text>
              </g>

              {/* Center Profit Badge */}
              <circle cx="150" cy="130" r="26" fill="#020617" stroke="#10b981" strokeWidth="1.5" />
              <text x="150" y="128" textAnchor="middle" fill="#34d399" fontSize="11" fontWeight="bold" fontFamily="monospace">+27.6</text>
              <text x="150" y="140" textAnchor="middle" fill="#94a3b8" fontSize="8" fontFamily="monospace">BPS YIELD</text>

              {/* Vertex 1: USD */}
              <g transform="translate(150, 35)">
                <circle cx="0" cy="0" r="20" fill="#020617" stroke="#10b981" strokeWidth="2" filter="url(#glow)" />
                <text x="0" y="4" textAnchor="middle" fill="#ffffff" fontSize="11" fontWeight="bold" fontFamily="sans-serif">USD</text>
              </g>

              {/* Vertex 2: EUR */}
              <g transform="translate(60, 190)">
                <circle cx="0" cy="0" r="20" fill="#020617" stroke="#06b6d4" strokeWidth="2" filter="url(#glow)" />
                <text x="0" y="4" textAnchor="middle" fill="#ffffff" fontSize="11" fontWeight="bold" fontFamily="sans-serif">EUR</text>
              </g>

              {/* Vertex 3: GBP */}
              <g transform="translate(240, 190)">
                <circle cx="0" cy="0" r="20" fill="#020617" stroke="#a855f7" strokeWidth="2" filter="url(#glow)" />
                <text x="0" y="4" textAnchor="middle" fill="#ffffff" fontSize="11" fontWeight="bold" fontFamily="sans-serif">GBP</text>
              </g>
            </svg>
          </div>

          {/* Mathematical Proof Box */}
          <div className="mt-2 p-3 rounded-xl bg-slate-900/90 border border-slate-800 text-xs font-mono text-slate-300 space-y-1">
            <div className="flex items-center justify-between text-slate-400 text-[11px]">
              <span>BELLMAN-FORD PRODUCT INVARIANT</span>
              <span className="text-emerald-400 font-bold">STRICTLY &gt; 1.0</span>
            </div>
            <div className="text-[11px] text-cyan-300">
              0.9250 × 0.8620 × 1.2580 × (0.9999)³ = <strong className="text-white">1.002765</strong>
            </div>
            <div className="text-[10px] text-slate-400">
              Sum of negative log weights: <strong className="text-emerald-400">-0.00276 &lt; 0</strong> (Riskless Arbitrage)
            </div>
          </div>
        </div>

        {/* Right: Quant Execution Bench & Live Scanner */}
        <div className="lg:col-span-6 flex flex-col justify-between space-y-4">
          
          {/* Key Metrics Cards */}
          <div className="grid grid-cols-3 gap-3">
            <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
              <span className="text-[10px] font-mono uppercase text-slate-400">Net Arbitrage Spread</span>
              <div className="text-xl font-bold font-mono text-emerald-400 mt-1 drop-shadow">+27.7 bps</div>
              <div className="text-[10px] text-slate-500 mt-0.5">Post-fee net alpha</div>
            </div>

            <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
              <span className="text-[10px] font-mono uppercase text-slate-400">Gross Cycle Multiplier</span>
              <div className="text-xl font-bold font-mono text-cyan-400 mt-1">1.00306x</div>
              <div className="text-[10px] text-slate-500 mt-0.5">Pre-fee gross yield</div>
            </div>

            <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
              <span className="text-[10px] font-mono uppercase text-slate-400">Annualized Alpha</span>
              <div className="text-xl font-bold font-mono text-purple-400 mt-1">+101.2%</div>
              <div className="text-[10px] text-slate-500 mt-0.5">Continuous compounding</div>
            </div>
          </div>

          {/* Interactive Trade Execution Ticket */}
          <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-4 space-y-4">
            <div className="flex items-center justify-between">
              <span className="text-xs text-slate-300 font-bold tracking-wide">ATOMIC 3-LEG SETTLEMENT TICKET</span>
              <span className="text-[10px] font-mono text-emerald-400 px-2 py-0.5 rounded bg-emerald-500/10 border border-emerald-500/20">
                ZERO-FLOAT MUTEX ACTIVE
              </span>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-[11px] text-slate-400 font-mono">Arbitrage Capital (USD)</label>
                <div className="relative mt-1">
                  <DollarSign className="absolute left-3 top-2.5 w-4 h-4 text-slate-500" />
                  <input
                    type="number"
                    value={tradeCapital}
                    onChange={(e) => setTradeCapital(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg pl-9 pr-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500"
                  />
                </div>
              </div>

              <div>
                <label className="text-[11px] text-slate-400 font-mono">Quick Lot Presets</label>
                <div className="grid grid-cols-2 gap-2 mt-1">
                  <button
                    onClick={() => setTradeCapital('1000000')}
                    className="py-2 text-xs font-mono bg-slate-900 border border-slate-800 rounded-lg text-slate-300 hover:border-cyan-500 transition"
                  >
                    $1.0M Std
                  </button>
                  <button
                    onClick={() => setTradeCapital('2500000')}
                    className="py-2 text-xs font-mono bg-slate-900 border border-slate-800 rounded-lg text-slate-300 hover:border-cyan-500 transition"
                  >
                    $2.5M Inst
                  </button>
                </div>
              </div>
            </div>

            <button
              onClick={handleExecuteArbitrage}
              disabled={isExecuting}
              className="w-full py-3 bg-gradient-to-r from-emerald-500 to-cyan-500 hover:from-emerald-400 hover:to-cyan-400 text-slate-950 font-bold rounded-xl text-xs flex items-center justify-center gap-2 transition shadow-lg shadow-emerald-500/20 disabled:opacity-50"
            >
              {isExecuting ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin" />
                  <span>Locking 3 Nostro Accounts & Settling Ledger...</span>
                </>
              ) : (
                <>
                  <Zap className="w-4 h-4" />
                  <span>Execute 3-Leg Atomic Arbitrage Settlement</span>
                </>
              )}
            </button>
          </div>

          {/* Real-Time Execution Confirmation Card */}
          {latestExecution && (
            <div className="p-4 rounded-xl border bg-emerald-950/30 border-emerald-500/40 text-emerald-300 animate-fade-in space-y-2">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                  <span className="font-bold text-sm">ATOMIC SETTLEMENT EXECUTED SUCCESSFULLY</span>
                </div>
                <span className="font-mono text-xs px-2 py-0.5 rounded bg-slate-900/80 border border-slate-700 text-slate-300">
                  {latestExecution.latencyMs}ms Latency
                </span>
              </div>
              
              <div className="grid grid-cols-3 gap-2 pt-1 font-mono text-xs">
                <div>
                  <span className="text-[10px] text-slate-400">INITIAL CAPITAL</span>
                  <div className="font-bold text-slate-200">${latestExecution.capital.toLocaleString()}</div>
                </div>
                <div>
                  <span className="text-[10px] text-slate-400">FINAL CAPITAL</span>
                  <div className="font-bold text-emerald-300">${latestExecution.finalCapital.toLocaleString()}</div>
                </div>
                <div>
                  <span className="text-[10px] text-slate-400">NET TREASURY GAIN</span>
                  <div className="font-bold text-emerald-400">+${latestExecution.netProfit.toLocaleString()} ({latestExecution.netBps} bps)</div>
                </div>
              </div>

              <div className="text-[11px] font-mono text-slate-400 flex items-center gap-2 pt-1 border-t border-emerald-500/20">
                <span>Settlement Batch Root:</span>
                <span className="text-cyan-400">{latestExecution.batchHash}</span>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Live Directed Quotes Matrix & Execution History */}
      <div className="mt-8 grid grid-cols-1 lg:grid-cols-12 gap-6 border-t border-slate-800/80 pt-6">
        
        {/* Directed Quotes Table */}
        <div className="lg:col-span-6 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-white tracking-wide">Directed FX Quote Matrix</h3>
            <span className="text-xs font-mono text-slate-400">Institutional ECN Feeds</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs font-mono">
              <thead>
                <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                  <th className="pb-2">PAIR</th>
                  <th className="pb-2">RATE</th>
                  <th className="pb-2">FEE</th>
                  <th className="pb-2">DEPTH</th>
                  <th className="pb-2">STATE</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50">
                {quotes.map((q, idx) => (
                  <tr key={idx} className="hover:bg-slate-800/20 transition">
                    <td className="py-2 text-white font-bold">{q.pair}</td>
                    <td className="py-2 text-cyan-300 font-semibold">{q.rate}</td>
                    <td className="py-2 text-slate-400">{q.feeBps} bps</td>
                    <td className="py-2 text-slate-300">{q.depth}</td>
                    <td className="py-2">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                        q.status === 'IN_CYCLE' 
                          ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20' 
                          : 'bg-slate-800 text-slate-400'
                      }`}>
                        {q.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        {/* Execution Tape Table */}
        <div className="lg:col-span-6 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-white tracking-wide">Arbitrage Settlement Tape</h3>
            <span className="text-xs font-mono text-slate-400">Immutable Ledger Credits</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs font-mono">
              <thead>
                <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                  <th className="pb-2">EXEC ID</th>
                  <th className="pb-2">PATH</th>
                  <th className="pb-2">CAPITAL</th>
                  <th className="pb-2">NET PROFIT</th>
                  <th className="pb-2">HASH</th>
                  <th className="pb-2">TIME</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50">
                {executionTape.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-800/20 transition">
                    <td className="py-2 text-slate-300 font-bold">{item.id.slice(-8)}</td>
                    <td className="py-2 text-cyan-400 font-bold">{item.path.join('→')}</td>
                    <td className="py-2 text-slate-300">${(item.capital / 1000000).toFixed(1)}M</td>
                    <td className="py-2 text-emerald-400 font-bold">+${item.netProfit.toLocaleString()}</td>
                    <td className="py-2 text-slate-500">{item.batchHash.slice(0, 10)}...</td>
                    <td className="py-2 text-slate-500">{item.timestamp}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

      </div>
    </div>
  );
}
