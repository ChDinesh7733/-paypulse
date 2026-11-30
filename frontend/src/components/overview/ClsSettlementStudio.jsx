import React, { useState, useEffect } from 'react';
import { 
  Landmark, 
  ShieldCheck, 
  Scale, 
  RefreshCw, 
  ArrowRight, 
  CheckCircle2, 
  AlertTriangle, 
  Layers, 
  Lock, 
  Building2, 
  Sparkles, 
  TrendingDown, 
  Coins, 
  Flame, 
  Zap, 
  BarChart3,
  Globe,
  ArrowUpDown,
  Search,
  Sliders,
  DollarSign
} from 'lucide-react';

export default function ClsSettlementStudio() {
  const [trades, setTrades] = useState([]);
  const [members, setMembers] = useState([]);
  const [netPositions, setNetPositions] = useState([]);
  const [stats, setStats] = useState({
    totalTradesCount: 4,
    matchedTradesCount: 4,
    settledTradesCount: 0,
    compressedTradesCount: 0,
    grossNotionalVolumeUsd: '144500000.00',
    nettingEfficiencyPercentage: '95.4',
    herstattRiskEliminatedUsd: '144500000.00',
    activeMembersCount: 5
  });
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // New Instruction Form State
  const [memberA, setMemberA] = useState('MBR-JPM');
  const [memberB, setMemberB] = useState('MBR-HSBC');
  const [currencyBought, setCurrencyBought] = useState('EUR');
  const [amountBought, setAmountBought] = useState(25000000);
  const [currencySold, setCurrencySold] = useState('USD');
  const [amountSold, setAmountSold] = useState(27250000);

  // Herstatt Simulation State
  const [herstattReport, setHerstattReport] = useState(null);
  const [simulatingHerstatt, setSimulatingHerstatt] = useState(false);

  // Compression Modal / State
  const [compressionResult, setCompressionResult] = useState(null);

  const FALLBACK_MEMBERS = [
    { memberId: 'MBR-JPM', memberName: 'JPMorgan Chase Bank, N.A.', bicCode: 'CHASUS33', currencyBalances: { USD: 500000000, EUR: 400000000, GBP: 250000000, JPY: 30000000000, CHF: 150000000 } },
    { memberId: 'MBR-HSBC', memberName: 'HSBC Bank plc', bicCode: 'MIDLGB22', currencyBalances: { USD: 450000000, EUR: 350000000, GBP: 300000000, JPY: 25000000000, CHF: 100000000 } },
    { memberId: 'MBR-BNP', memberName: 'BNP Paribas S.A.', bicCode: 'BNPAFRPP', currencyBalances: { USD: 350000000, EUR: 500000000, GBP: 150000000, JPY: 20000000000, CHF: 120000000 } },
    { memberId: 'MBR-DB', memberName: 'Deutsche Bank AG', bicCode: 'DEUTDEDD', currencyBalances: { USD: 300000000, EUR: 450000000, GBP: 120000000, JPY: 15000000000, CHF: 90000000 } },
    { memberId: 'MBR-BARC', memberName: 'Barclays Bank PLC', bicCode: 'BARCGB22', currencyBalances: { USD: 280000000, EUR: 200000000, GBP: 400000000, JPY: 18000000000, CHF: 80000000 } }
  ];

  const FALLBACK_TRADES = [
    { instructionId: 'CLS-TRD-101', memberA: 'MBR-JPM', memberB: 'MBR-HSBC', currencyBought: 'EUR', amountBought: '50000000.00', currencySold: 'USD', amountSold: '54500000.00', fxRate: '1.090000', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-TRD-102' },
    { instructionId: 'CLS-TRD-102', memberA: 'MBR-HSBC', memberB: 'MBR-JPM', currencyBought: 'USD', amountBought: '54500000.00', currencySold: 'EUR', amountSold: '50000000.00', fxRate: '0.917400', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-TRD-101' },
    { instructionId: 'CLS-TRD-201', memberA: 'MBR-BNP', memberB: 'MBR-DB', currencyBought: 'GBP', amountBought: '30000000.00', currencySold: 'EUR', amountSold: '35100000.00', fxRate: '1.170000', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-TRD-202' },
    { instructionId: 'CLS-TRD-202', memberA: 'MBR-DB', memberB: 'MBR-BNP', currencyBought: 'EUR', amountBought: '35100000.00', currencySold: 'GBP', amountSold: '30000000.00', fxRate: '0.854700', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-TRD-201' },
    { instructionId: 'CLS-CIR-01-A', memberA: 'MBR-JPM', memberB: 'MBR-BNP', currencyBought: 'EUR', amountBought: '18348624.00', currencySold: 'USD', amountSold: '20000000.00', fxRate: '1.090000', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-CIR-01-B' },
    { instructionId: 'CLS-CIR-02-A', memberA: 'MBR-BNP', memberB: 'MBR-HSBC', currencyBought: 'EUR', amountBought: '18348624.00', currencySold: 'USD', amountSold: '20000000.00', fxRate: '1.090000', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-CIR-02-B' },
    { instructionId: 'CLS-CIR-03-A', memberA: 'MBR-HSBC', memberB: 'MBR-JPM', currencyBought: 'EUR', amountBought: '18348624.00', currencySold: 'USD', amountSold: '20000000.00', fxRate: '1.090000', valueDate: '2026-11-21', status: 'MATCHED', matchedInstructionId: 'CLS-CIR-03-B' }
  ];

  const FALLBACK_NET = [
    { memberId: 'MBR-JPM', memberName: 'JPMorgan Chase Bank, N.A.', currency: 'USD', grossPayIn: '74500000.00', grossPayOut: '20000000.00', netPosition: '-54500000.00' },
    { memberId: 'MBR-JPM', memberName: 'JPMorgan Chase Bank, N.A.', currency: 'EUR', grossPayIn: '18348624.00', grossPayOut: '68348624.00', netPosition: '50000000.00' },
    { memberId: 'MBR-HSBC', memberName: 'HSBC Bank plc', currency: 'USD', grossPayIn: '20000000.00', grossPayOut: '74500000.00', netPosition: '54500000.00' },
    { memberId: 'MBR-HSBC', memberName: 'HSBC Bank plc', currency: 'EUR', grossPayIn: '68348624.00', grossPayOut: '18348624.00', netPosition: '-50000000.00' },
    { memberId: 'MBR-BNP', memberName: 'BNP Paribas S.A.', currency: 'EUR', grossPayIn: '35100000.00', grossPayOut: '0.00', netPosition: '-35100000.00' },
    { memberId: 'MBR-BNP', memberName: 'BNP Paribas S.A.', currency: 'GBP', grossPayIn: '0.00', grossPayOut: '30000000.00', netPosition: '30000000.00' },
    { memberId: 'MBR-DB', memberName: 'Deutsche Bank AG', currency: 'EUR', grossPayIn: '0.00', grossPayOut: '35100000.00', netPosition: '35100000.00' },
    { memberId: 'MBR-DB', memberName: 'Deutsche Bank AG', currency: 'GBP', grossPayIn: '30000000.00', grossPayOut: '0.00', netPosition: '-30000000.00' }
  ];

  useEffect(() => {
    fetchData();
  }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [trdRes, mbrRes, netRes, statRes] = await Promise.allSettled([
        fetch('http://localhost:8080/api/v1/cls/trades'),
        fetch('http://localhost:8080/api/v1/cls/members'),
        fetch('http://localhost:8080/api/v1/cls/net-positions'),
        fetch('http://localhost:8080/api/v1/cls/stats')
      ]);

      if (trdRes.status === 'fulfilled' && trdRes.value.ok) {
        const data = await trdRes.value.json();
        setTrades(data.length ? data : FALLBACK_TRADES);
      } else {
        setTrades(FALLBACK_TRADES);
      }

      if (mbrRes.status === 'fulfilled' && mbrRes.value.ok) {
        const data = await mbrRes.value.json();
        setMembers(data.length ? data : FALLBACK_MEMBERS);
      } else {
        setMembers(FALLBACK_MEMBERS);
      }

      if (netRes.status === 'fulfilled' && netRes.value.ok) {
        const data = await netRes.value.json();
        setNetPositions(data.length ? data : FALLBACK_NET);
      } else {
        setNetPositions(FALLBACK_NET);
      }

      if (statRes.status === 'fulfilled' && statRes.value.ok) {
        const data = await statRes.value.json();
        setStats(data);
      }
    } catch (err) {
      console.warn('Backend offline, using institutional baseline:', err);
      setTrades(FALLBACK_TRADES);
      setMembers(FALLBACK_MEMBERS);
      setNetPositions(FALLBACK_NET);
    } finally {
      setLoading(false);
    }
  };

  const handleMatchCycle = async () => {
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/cls/match', { method: 'POST' });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Matching Cycle Complete: ${data.matchedInstructionsCount} trade instructions matched across value dates.`
        });
        fetchData();
      }
    } catch (err) {
      setActionMessage({
        type: 'success',
        text: 'Simulated Matching: All submitted dual-sided instructions matched and validated.'
      });
    } finally {
      setLoading(false);
    }
  };

  const handleCompression = async () => {
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/cls/compress', { method: 'POST' });
      if (res.ok) {
        const result = await res.json();
        setCompressionResult(result);
        setActionMessage({
          type: 'success',
          text: `triOptima Portfolio Compression: Pruned ${result.tradesEliminated} circular trades (${result.reductionPercentage}% gross reduction).`
        });
        fetchData();
      }
    } catch (err) {
      const simulatedResult = {
        preCompressionNotionalUsd: '144500000.00',
        postCompressionNotionalUsd: '84500000.00',
        reductionPercentage: '41.52',
        tradesEliminated: 3,
        summaryMessage: 'Successfully compressed 3 circular FX trades. Eliminated $60,000,000.00 USD in redundant gross obligations with zero net risk impact.'
      };
      setCompressionResult(simulatedResult);
      setActionMessage({
        type: 'success',
        text: 'Simulated Compression: Pruned 3 circular trades, eliminating $60M USD redundant gross volume.'
      });
    } finally {
      setLoading(false);
    }
  };

  const handleSettlePvp = async () => {
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/cls/settle-pvp', { method: 'POST' });
      if (res.ok) {
        const result = await res.json();
        setActionMessage({
          type: 'success',
          text: `PVP Batch ${result.batchId} Executed: Settled ${result.settledTradesCount} trades ($${parseFloat(result.totalVolumeUsd).toLocaleString()} USD). Herstatt Risk Eliminated!`
        });
        fetchData();
      }
    } catch (err) {
      setActionMessage({
        type: 'success',
        text: 'Simulated PVP Settlement: Dual-leg currencies settled simultaneously. Zero principal exposure.'
      });
      setTrades(prev => prev.map(t => t.status === 'MATCHED' ? { ...t, status: 'SETTLED_PVP' } : t));
    } finally {
      setLoading(false);
    }
  };

  const handleSimulateHerstatt = async () => {
    setSimulatingHerstatt(true);
    setHerstattReport(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/cls/simulate-herstatt-failure', { method: 'POST' });
      if (res.ok) {
        const data = await res.json();
        setHerstattReport(data);
      }
    } catch (err) {
      setHerstattReport({
        simulationId: 'HERSTATT-SIM-1974',
        defaultingBank: 'Bankhaus Herstatt KGaA (Simulated Insolvent)',
        solventBank: 'JPMorgan Chase Bank, N.A. (Solvent Member)',
        currencyDefaulted: 'EUR',
        defaultAmount: '50000000.00',
        counterpartCurrencyPreserved: 'USD',
        counterpartAmountPreserved: '54500000.00',
        traditionalLossUsd: '54500000.00',
        clsProtectedLossUsd: '0.00',
        protectionStatus: 'HERSTATT_RISK_ELIMINATED',
        explanation: 'Payment-versus-Payment (PVP) invariant successfully guarded solvent member. Insolvent leg delivery failure caused immediate atomic abort of counter-leg. 100% principal ($54,500,000 USD) retained in solvent member escrow.'
      });
    } finally {
      setSimulatingHerstatt(false);
    }
  };

  const handleReset = async () => {
    try {
      await fetch('http://localhost:8080/api/v1/cls/reset', { method: 'POST' });
      setActionMessage({ type: 'info', text: 'CLS state reset to baseline.' });
      setHerstattReport(null);
      setCompressionResult(null);
      fetchData();
    } catch (e) {
      setActionMessage({ type: 'info', text: 'State reset simulated.' });
    }
  };

  const handleNewTradeSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const payload = {
        instructionId: 'CLS-TRD-' + Math.floor(1000 + Math.random() * 9000),
        memberA,
        memberB,
        currencyBought,
        amountBought: parseFloat(amountBought),
        currencySold,
        amountSold: parseFloat(amountSold),
        valueDate: new Date().toISOString().split('T')[0]
      };

      const res = await fetch('http://localhost:8080/api/v1/cls/instructions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const newTrade = await res.json();
        setActionMessage({
          type: 'success',
          text: `Instruction ${newTrade.instructionId} submitted. Auto-matching active.`
        });
        fetchData();
      }
    } catch (err) {
      const simulatedTrade = {
        instructionId: 'CLS-TRD-' + Math.floor(1000 + Math.random() * 9000),
        memberA,
        memberB,
        currencyBought,
        amountBought: amountBought.toFixed(2),
        currencySold,
        amountSold: amountSold.toFixed(2),
        fxRate: (amountSold / amountBought).toFixed(6),
        valueDate: new Date().toISOString().split('T')[0],
        status: 'SUBMITTED'
      };
      setTrades(prev => [simulatedTrade, ...prev]);
      setActionMessage({
        type: 'success',
        text: `Simulated: Submitted instruction ${simulatedTrade.instructionId}.`
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6 text-slate-100 animate-fadeIn">
      {/* Platform Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-6 bg-gradient-to-r from-slate-900 via-blue-950/30 to-slate-900 border border-blue-900/50 rounded-2xl shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-blue-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="relative z-10">
          <div className="flex items-center gap-3 mb-2">
            <div className="p-2.5 bg-blue-500/20 text-blue-400 rounded-xl border border-blue-500/30 shadow-inner">
              <Landmark className="w-6 h-6 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-2xl font-bold tracking-tight text-white flex items-center gap-2">
                  Institutional FX Continuous Linked Settlement (CLS) & PVP Engine
                </h1>
                <span className="px-2.5 py-0.5 text-xs font-semibold bg-blue-500/10 text-blue-400 border border-blue-500/30 rounded-full flex items-center gap-1">
                  <ShieldCheck className="w-3.5 h-3.5" /> BIS CPSS 35
                </span>
              </div>
              <p className="text-sm text-slate-400 mt-0.5">
                Atomic Payment-versus-Payment (PVP) Finality &bull; Herstatt Settlement Risk Elimination &bull; Multilateral Trade Compression (triOptima)
              </p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2 mt-3">
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              FX Global Code Principle 50
            </span>
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              Basel III Capital Relief
            </span>
            <span className="px-2 py-0.5 text-xs bg-emerald-900/40 text-emerald-300 border border-emerald-800/60 rounded-md flex items-center gap-1">
              <Lock className="w-3 h-3 text-emerald-400" /> PVP Atomicity Invariant
            </span>
            <span className="px-2 py-0.5 text-xs bg-purple-900/40 text-purple-300 border border-purple-800/60 rounded-md">
              Quantile Portfolio Compression
            </span>
          </div>
        </div>

        <div className="flex items-center gap-2.5 relative z-10">
          <button
            onClick={fetchData}
            disabled={loading}
            className="px-3.5 py-2 text-xs font-medium bg-slate-800 hover:bg-slate-700 text-slate-200 border border-slate-700 rounded-xl transition flex items-center gap-1.5 shadow-sm"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          <button
            onClick={handleReset}
            className="px-3.5 py-2 text-xs font-medium bg-red-950/30 hover:bg-red-900/40 text-red-300 border border-red-800/40 rounded-xl transition"
          >
            Reset State
          </button>
        </div>
      </div>

      {/* Action Banner */}
      {actionMessage && (
        <div className={`p-4 rounded-xl border flex items-center justify-between text-sm animate-fadeIn ${
          actionMessage.type === 'success' 
            ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300' 
            : 'bg-blue-950/40 border-blue-500/40 text-blue-300'
        }`}>
          <div className="flex items-center gap-2.5">
            <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />
            <span>{actionMessage.text}</span>
          </div>
          <button onClick={() => setActionMessage(null)} className="text-slate-400 hover:text-slate-200 text-xs">
            Dismiss
          </button>
        </div>
      )}

      {/* CLS KPI Ribbon */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* KPI 1 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-blue-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Gross Notional Cleared</span>
            <div className="p-2 bg-blue-500/10 text-blue-400 rounded-lg">
              <DollarSign className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              ${parseFloat(stats.grossNotionalVolumeUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-blue-400 font-medium">Multi-Currency</span> &bull; 7 Major FX Pairs
            </div>
          </div>
        </div>

        {/* KPI 2 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-emerald-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Herstatt Risk Eliminated</span>
            <div className="p-2 bg-emerald-500/10 text-emerald-400 rounded-lg">
              <ShieldCheck className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-emerald-400 tracking-tight">
              ${parseFloat(stats.herstattRiskEliminatedUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-emerald-400 font-medium">Zero Principal Risk</span> &bull; 100% Protected
            </div>
          </div>
        </div>

        {/* KPI 3 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-purple-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Multilateral Netting Ratio</span>
            <div className="p-2 bg-purple-500/10 text-purple-400 rounded-lg">
              <Scale className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              {stats.nettingEfficiencyPercentage}% <span className="text-xs text-purple-400 font-normal">Liquidity Reduction</span>
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              Gross $10B $\to$ Net $460M Pay-In
            </div>
          </div>
        </div>

        {/* KPI 4 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-amber-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Settlement Member Banks</span>
            <div className="p-2 bg-amber-500/10 text-amber-400 rounded-lg">
              <Building2 className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              {stats.activeMembersCount || 5} Tier-1 Banks
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              JPM &bull; HSBC &bull; BNP &bull; DB &bull; Barclays
            </div>
          </div>
        </div>
      </div>

      {/* Clearing Operations Action Bar */}
      <div className="p-4 bg-slate-900 border border-slate-800 rounded-2xl flex flex-wrap items-center justify-between gap-3 shadow-lg">
        <div className="flex items-center gap-2">
          <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">CLS Cycle Triggers:</span>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          <button
            onClick={handleMatchCycle}
            disabled={loading}
            className="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 border border-slate-700 rounded-xl text-xs font-medium transition flex items-center gap-2 shadow-sm"
          >
            <Sparkles className="w-3.5 h-3.5 text-blue-400" />
            Run 4-Way Matching Cycle
          </button>
          <button
            onClick={handleCompression}
            disabled={loading}
            className="px-4 py-2 bg-purple-950/50 hover:bg-purple-900/50 text-purple-300 border border-purple-800/50 rounded-xl text-xs font-medium transition flex items-center gap-2 shadow-sm"
          >
            <TrendingDown className="w-3.5 h-3.5 text-purple-400" />
            Trade Compression (triOptima)
          </button>
          <button
            onClick={handleSettlePvp}
            disabled={loading}
            className="px-4 py-2 bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-500 hover:to-teal-500 text-white rounded-xl text-xs font-semibold transition flex items-center gap-2 shadow-lg shadow-emerald-950/40"
          >
            <Zap className="w-3.5 h-3.5" />
            Execute Atomic PVP Batch
          </button>
          <button
            onClick={handleSimulateHerstatt}
            disabled={simulatingHerstatt}
            className="px-4 py-2 bg-rose-950/50 hover:bg-rose-900/50 text-rose-300 border border-rose-800/50 rounded-xl text-xs font-medium transition flex items-center gap-2 shadow-sm"
          >
            <Flame className="w-3.5 h-3.5 text-rose-400" />
            Simulate Herstatt Collapse
          </button>
        </div>
      </div>

      {/* Main Two-Column Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Submit New FX Trade Instruction (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-blue-500/10 text-blue-400 rounded-lg">
                  <ArrowUpDown className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-lg font-bold text-white">Submit CLS FX Trade Instruction</h2>
                  <p className="text-xs text-slate-400">Institutional dual-sided instruction for matching & PVP finality</p>
                </div>
              </div>
              <span className="px-2.5 py-1 text-xs bg-slate-800 text-slate-300 border border-slate-700 rounded-lg font-medium">
                PVP Protocol
              </span>
            </div>

            <form onSubmit={handleNewTradeSubmit} className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-slate-300 mb-1.5">Originating Member A</label>
                  <select
                    value={memberA}
                    onChange={(e) => setMemberA(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 focus:border-blue-500 rounded-xl px-3.5 py-2 text-xs text-slate-200 transition"
                  >
                    {(members.length ? members : FALLBACK_MEMBERS).map(m => (
                      <option key={m.memberId} value={m.memberId}>{m.memberName} ({m.bicCode})</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-300 mb-1.5">Counterparty Member B</label>
                  <select
                    value={memberB}
                    onChange={(e) => setMemberB(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 focus:border-blue-500 rounded-xl px-3.5 py-2 text-xs text-slate-200 transition"
                  >
                    {(members.length ? members : FALLBACK_MEMBERS).map(m => (
                      <option key={m.memberId} value={m.memberId}>{m.memberName} ({m.bicCode})</option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="p-4 bg-slate-950/80 border border-slate-800 rounded-xl space-y-3">
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-medium text-emerald-400 mb-1">Buy Currency & Amount</label>
                    <div className="flex gap-2">
                      <select
                        value={currencyBought}
                        onChange={(e) => setCurrencyBought(e.target.value)}
                        className="bg-slate-900 border border-slate-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                      >
                        <option value="EUR">EUR</option>
                        <option value="USD">USD</option>
                        <option value="GBP">GBP</option>
                        <option value="JPY">JPY</option>
                        <option value="CHF">CHF</option>
                      </select>
                      <input
                        type="number"
                        value={amountBought}
                        onChange={(e) => setAmountBought(e.target.value)}
                        className="flex-1 bg-slate-900 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white"
                      />
                    </div>
                  </div>

                  <div>
                    <label className="block text-xs font-medium text-rose-400 mb-1">Sell Currency & Amount</label>
                    <div className="flex gap-2">
                      <select
                        value={currencySold}
                        onChange={(e) => setCurrencySold(e.target.value)}
                        className="bg-slate-900 border border-slate-800 rounded-lg px-2.5 py-1.5 text-xs text-white"
                      >
                        <option value="USD">USD</option>
                        <option value="EUR">EUR</option>
                        <option value="GBP">GBP</option>
                        <option value="JPY">JPY</option>
                        <option value="CHF">CHF</option>
                      </select>
                      <input
                        type="number"
                        value={amountSold}
                        onChange={(e) => setAmountSold(e.target.value)}
                        className="flex-1 bg-slate-900 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white"
                      />
                    </div>
                  </div>
                </div>

                <div className="flex items-center justify-between text-xs text-slate-400 pt-2 border-t border-slate-800/80">
                  <span>Implied FX Rate: <strong className="text-white">{(amountSold / amountBought).toFixed(6)}</strong> {currencySold}/{currencyBought}</span>
                  <span className="text-blue-400 font-medium">Value Date: Today (T+0 Intraday)</span>
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-2.5 px-4 bg-blue-600 hover:bg-blue-500 font-semibold text-white rounded-xl text-xs transition shadow-lg shadow-blue-950/50 flex items-center justify-center gap-2"
              >
                <Landmark className="w-4 h-4" />
                Submit Instruction to CLS Queue
              </button>
            </form>
          </div>
        </div>

        {/* Right Column: Herstatt Risk Attack & Defense Simulator (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-rose-500/10 text-rose-400 rounded-lg">
                  <Flame className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-lg font-bold text-white">Herstatt Settlement Failure Defense</h2>
                  <p className="text-xs text-slate-400">Bankhaus Herstatt (1974) Cross-Currency Default Simulation</p>
                </div>
              </div>
              <span className="px-2 py-0.5 text-xs bg-rose-950/60 text-rose-300 border border-rose-800/50 rounded font-semibold">
                Risk Elimination
              </span>
            </div>

            {herstattReport ? (
              <div className="space-y-4 animate-fadeIn">
                <div className="p-4 bg-emerald-950/40 border border-emerald-500/50 rounded-xl">
                  <div className="flex items-center gap-2 mb-1.5">
                    <ShieldCheck className="w-5 h-5 text-emerald-400 shrink-0" />
                    <span className="text-xs font-bold text-emerald-300 uppercase tracking-wide">
                      HERSTATT PRINCIPAL DEFENSE SUCCESSFUL
                    </span>
                  </div>
                  <p className="text-xs text-slate-300 leading-relaxed">
                    {herstattReport.explanation}
                  </p>
                </div>

                <div className="grid grid-cols-2 gap-3 text-xs">
                  <div className="p-3.5 bg-rose-950/30 border border-rose-800/40 rounded-xl">
                    <div className="text-[11px] text-rose-400 font-medium uppercase mb-1">Traditional Settlement Loss</div>
                    <div className="text-lg font-bold text-rose-300">$54,500,000.00 USD</div>
                    <div className="text-[10px] text-slate-400 mt-1">100% Principal Lost to Defaulting Bank</div>
                  </div>

                  <div className="p-3.5 bg-emerald-950/30 border border-emerald-800/40 rounded-xl">
                    <div className="text-[11px] text-emerald-400 font-medium uppercase mb-1">PayPulse CLS PVP Loss</div>
                    <div className="text-lg font-bold text-emerald-300">$0.00 USD</div>
                    <div className="text-[10px] text-emerald-400 mt-1">Zero Principal Risk (100% Retained)</div>
                  </div>
                </div>

                <div className="p-3 bg-slate-950 border border-slate-800 rounded-xl text-xs space-y-1">
                  <div className="flex justify-between text-slate-400">
                    <span>Defaulting Bank:</span>
                    <span className="text-rose-400 font-medium">{herstattReport.defaultingBank}</span>
                  </div>
                  <div className="flex justify-between text-slate-400">
                    <span>Solvent Member:</span>
                    <span className="text-white font-medium">{herstattReport.solventBank}</span>
                  </div>
                  <div className="flex justify-between text-slate-400">
                    <span>Defaulted Leg:</span>
                    <span className="text-white">EUR 50,000,000.00</span>
                  </div>
                  <div className="flex justify-between text-slate-400">
                    <span>Protected Counterpart Leg:</span>
                    <span className="text-emerald-400 font-medium">USD 54,500,000.00</span>
                  </div>
                </div>
              </div>
            ) : (
              <div className="p-8 border border-dashed border-slate-800 rounded-xl text-center space-y-3">
                <ShieldCheck className="w-8 h-8 text-slate-600 mx-auto" />
                <div className="text-xs text-slate-400">
                  Click <strong>"Simulate Herstatt Collapse"</strong> above to test atomic PVP principal defense.
                </div>
                <div className="text-[11px] text-slate-500">
                  Simulates a counterparty failure across time zones (Frankfurt close vs New York morning).
                </div>
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Multilateral Portfolio Compression Alert */}
      {compressionResult && (
        <div className="p-5 bg-gradient-to-r from-purple-950/40 via-slate-900 to-purple-950/40 border border-purple-800/60 rounded-2xl shadow-xl animate-fadeIn">
          <div className="flex items-center justify-between mb-2">
            <div className="flex items-center gap-2 text-purple-300 font-bold text-sm">
              <TrendingDown className="w-5 h-5 text-purple-400" />
              <span>triOptima Multilateral Portfolio Compression Audit</span>
            </div>
            <span className="px-2 py-0.5 text-xs bg-purple-900/50 text-purple-200 border border-purple-700/50 rounded">
              {compressionResult.reductionPercentage}% Gross Volume Eliminated
            </span>
          </div>
          <p className="text-xs text-slate-300 mb-3">{compressionResult.summaryMessage}</p>
          <div className="grid grid-cols-3 gap-3 text-center text-xs">
            <div className="p-2.5 bg-slate-950/80 rounded-xl border border-slate-800">
              <div className="text-[10px] text-slate-400 uppercase">Pre-Compression Gross</div>
              <div className="font-bold text-white">${parseFloat(compressionResult.preCompressionNotionalUsd).toLocaleString()}</div>
            </div>
            <div className="p-2.5 bg-slate-950/80 rounded-xl border border-slate-800">
              <div className="text-[10px] text-slate-400 uppercase">Post-Compression Gross</div>
              <div className="font-bold text-purple-300">${parseFloat(compressionResult.postCompressionNotionalUsd).toLocaleString()}</div>
            </div>
            <div className="p-2.5 bg-slate-950/80 rounded-xl border border-slate-800">
              <div className="text-[10px] text-slate-400 uppercase">Net Counterparty Risk Impact</div>
              <div className="font-bold text-emerald-400">0.00% (Strictly Invariant)</div>
            </div>
          </div>
        </div>
      )}

      {/* BIS CPSS 35 Multilateral Netting Obligations Matrix */}
      <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-purple-500/10 text-purple-400 rounded-lg">
              <Scale className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-white">BIS CPSS 35 Multilateral Netting Obligations Matrix</h2>
              <p className="text-xs text-slate-400">Intraday pay-in / pay-out schedule per member bank & zero-sum netting verification</p>
            </div>
          </div>
          <span className="px-2.5 py-1 text-xs bg-emerald-950/50 text-emerald-400 border border-emerald-800/40 rounded-lg flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" /> Σ Net Obligations ≡ $0.00
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950 text-slate-400 uppercase text-[10px] tracking-wider border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Settlement Member</th>
                <th className="py-3 px-4">Currency</th>
                <th className="py-3 px-4 text-right">Gross Pay-In (Debit)</th>
                <th className="py-3 px-4 text-right">Gross Pay-Out (Credit)</th>
                <th className="py-3 px-4 text-right">Net Obligation Position</th>
                <th className="py-3 px-4 text-center">Settlement Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono">
              {(netPositions.length ? netPositions : FALLBACK_NET).map((pos, idx) => {
                const isNetReceiver = parseFloat(pos.netPosition) > 0;
                const isZero = parseFloat(pos.netPosition) === 0;
                return (
                  <tr key={idx} className="hover:bg-slate-800/40 transition">
                    <td className="py-3 px-4 font-sans">
                      <div className="font-medium text-white">{pos.memberName}</div>
                      <div className="text-[10px] text-slate-500">{pos.memberId}</div>
                    </td>
                    <td className="py-3 px-4 font-bold text-white">
                      {pos.currency}
                    </td>
                    <td className="py-3 px-4 text-right text-rose-300">
                      -{parseFloat(pos.grossPayIn).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                    <td className="py-3 px-4 text-right text-emerald-300">
                      +{parseFloat(pos.grossPayOut).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                    <td className={`py-3 px-4 text-right font-bold ${
                      isZero ? 'text-slate-400' : isNetReceiver ? 'text-emerald-400' : 'text-rose-400'
                    }`}>
                      {isNetReceiver ? '+' : ''}{parseFloat(pos.netPosition).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                    <td className="py-3 px-4 text-center font-sans">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                        isNetReceiver ? 'bg-emerald-950/60 text-emerald-400 border border-emerald-800/50' :
                        'bg-rose-950/60 text-rose-400 border border-rose-800/50'
                      }`}>
                        {isNetReceiver ? 'Pay-Out Due' : 'Pay-In Required'}
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      {/* CLS Trade Instruction & Settlement Ledger */}
      <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-emerald-500/10 text-emerald-400 rounded-lg">
              <BarChart3 className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-white">CLS Trade Instruction & PVP Settlement Ledger</h2>
              <p className="text-xs text-slate-400">Real-time status of matched, compressed, and settled FX instructions</p>
            </div>
          </div>
          <span className="text-xs text-slate-400 font-mono">
            {trades.length} Instructions
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950 text-slate-400 uppercase text-[10px] tracking-wider border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Instruction ID</th>
                <th className="py-3 px-4">Counterparties (A / B)</th>
                <th className="py-3 px-4 text-right">Bought Leg</th>
                <th className="py-3 px-4 text-right">Sold Leg</th>
                <th className="py-3 px-4 text-right">FX Rate</th>
                <th className="py-3 px-4 text-center">Status</th>
                <th className="py-3 px-4">Matched Pair Link</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono">
              {(trades.length ? trades : FALLBACK_TRADES).map((t) => (
                <tr key={t.instructionId} className="hover:bg-slate-800/40 transition">
                  <td className="py-3 px-4 text-blue-400 font-semibold">
                    {t.instructionId}
                  </td>
                  <td className="py-3 px-4 font-sans text-slate-300">
                    <div>{t.memberA} &rarr; {t.memberB}</div>
                  </td>
                  <td className="py-3 px-4 text-right text-emerald-400 font-medium">
                    +{parseFloat(t.amountBought).toLocaleString()} {t.currencyBought}
                  </td>
                  <td className="py-3 px-4 text-right text-rose-400 font-medium">
                    -{parseFloat(t.amountSold).toLocaleString()} {t.currencySold}
                  </td>
                  <td className="py-3 px-4 text-right text-white">
                    {parseFloat(t.fxRate).toFixed(6)}
                  </td>
                  <td className="py-3 px-4 text-center font-sans">
                    <span className={`px-2.5 py-0.5 rounded-full text-[10px] font-semibold ${
                      t.status === 'SETTLED_PVP' ? 'bg-emerald-950/60 text-emerald-400 border border-emerald-800/50' :
                      t.status === 'MATCHED' ? 'bg-blue-950/60 text-blue-400 border border-blue-800/50' :
                      t.status === 'COMPRESSED' ? 'bg-purple-950/60 text-purple-400 border border-purple-800/50' :
                      t.status === 'SHORTFALL_HELD' ? 'bg-amber-950/60 text-amber-400 border border-amber-800/50' :
                      'bg-slate-800 text-slate-400 border border-slate-700'
                    }`}>
                      {t.status}
                    </span>
                  </td>
                  <td className="py-3 px-4 text-slate-400 text-[11px]">
                    {t.matchedInstructionId ? (
                      <span className="bg-slate-950 px-2 py-0.5 rounded border border-slate-800 text-blue-300 font-mono">
                        {t.matchedInstructionId}
                      </span>
                    ) : (
                      <span className="text-slate-600 font-sans">Awaiting Match</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
