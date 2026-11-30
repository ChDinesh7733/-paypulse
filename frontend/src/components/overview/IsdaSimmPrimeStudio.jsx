import React, { useState, useEffect } from 'react';
import { 
  Building2, 
  ShieldCheck, 
  Scale, 
  RefreshCw, 
  ArrowRight, 
  CheckCircle2, 
  AlertTriangle, 
  Layers, 
  Lock, 
  Sparkles, 
  TrendingDown, 
  Coins, 
  Flame, 
  Zap, 
  BarChart3,
  Sliders,
  DollarSign,
  TrendingUp,
  Clock,
  Send,
  PieChart,
  Percent,
  SlidersHorizontal,
  ChevronRight,
  Database,
  ArrowUpDown
} from 'lucide-react';

export default function IsdaSimmPrimeStudio() {
  const [positions, setPositions] = useState([]);
  const [selectedAccount, setSelectedAccount] = useState('HEDGE-CITADEL-ALPHA');
  const [marginReq, setMarginReq] = useState(null);
  const [stats, setStats] = useState({
    totalSyntheticNotionalUsd: 480000000.00,
    totalGrossMarginUsd: 54100000.00,
    totalSimmNetInitialMarginUsd: 25570000.00,
    totalNettingBenefitUsd: 28530000.00,
    overallNettingDiscountPercent: 52.74,
    activeHedgeFundsCount: 3,
    totalPositionsCount: 5
  });
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // Price Shock State
  const [shockTicker, setShockTicker] = useState('SPX-500-TRS');
  const [shockPrice, setShockPrice] = useState(5200.00);

  // New Position Form State
  const [accountId, setAccountId] = useState('HEDGE-POINT72-QUANT');
  const [contractType, setContractType] = useState('TOTAL_RETURN_SWAP_EQUITY');
  const [assetClass, setAssetClass] = useState('EQUITY');
  const [ticker, setTicker] = useState('NVDA-TRS');
  const [direction, setDirection] = useState('LONG');
  const [notional, setNotional] = useState(30000000);
  const [entryPrice, setEntryPrice] = useState(120.00);

  const FALLBACK_POSITIONS = [
    {
      positionId: 'POS-SPX-01',
      accountId: 'HEDGE-CITADEL-ALPHA',
      accountName: 'Citadel Global Equity Relative Value Fund',
      contractType: 'TOTAL_RETURN_SWAP_EQUITY',
      assetClass: 'EQUITY',
      underlyingTicker: 'SPX-500-TRS',
      direction: 'LONG',
      notionalUsd: '100000000.00',
      entryPrice: '5000.00',
      currentPrice: '5062.50',
      unrealizedPnlUsd: '1250000.00',
      deltaSensitivityUsd: '100000000.00',
      vegaSensitivityUsd: '450000.00'
    },
    {
      positionId: 'POS-QQQ-02',
      accountId: 'HEDGE-CITADEL-ALPHA',
      accountName: 'Citadel Global Equity Relative Value Fund',
      contractType: 'TOTAL_RETURN_SWAP_EQUITY',
      assetClass: 'EQUITY',
      underlyingTicker: 'QQQ-TECH-TRS',
      direction: 'SHORT',
      notionalUsd: '80000000.00',
      entryPrice: '450.00',
      currentPrice: '452.36',
      unrealizedPnlUsd: '-420000.00',
      deltaSensitivityUsd: '-80000000.00',
      vegaSensitivityUsd: '380000.00'
    },
    {
      positionId: 'POS-SOFR10Y-03',
      accountId: 'HEDGE-MILLENNIUM-MACRO',
      accountName: 'Millennium Cross-Asset Macro Master Fund',
      contractType: 'SOFR_INTEREST_RATE_SWAP',
      assetClass: 'INTEREST_RATE',
      underlyingTicker: 'SOFR-10Y-IRS',
      direction: 'LONG',
      notionalUsd: '150000000.00',
      entryPrice: '4.2500',
      currentPrice: '4.3000',
      unrealizedPnlUsd: '750000.00',
      deltaSensitivityUsd: '150000000.00',
      vegaSensitivityUsd: '210000.00'
    },
    {
      positionId: 'POS-SOFR2Y-04',
      accountId: 'HEDGE-MILLENNIUM-MACRO',
      accountName: 'Millennium Cross-Asset Macro Master Fund',
      contractType: 'SOFR_INTEREST_RATE_SWAP',
      assetClass: 'INTEREST_RATE',
      underlyingTicker: 'SOFR-2Y-IRS',
      direction: 'SHORT',
      notionalUsd: '100000000.00',
      entryPrice: '4.8000',
      currentPrice: '4.7500',
      unrealizedPnlUsd: '500000.00',
      deltaSensitivityUsd: '-100000000.00',
      vegaSensitivityUsd: '120000.00'
    },
    {
      positionId: 'POS-EURUSD-05',
      accountId: 'HEDGE-MILLENNIUM-MACRO',
      accountName: 'Millennium Cross-Asset Macro Master Fund',
      contractType: 'NON_DELIVERABLE_FORWARD_FX',
      assetClass: 'FOREIGN_EXCHANGE',
      underlyingTicker: 'EURUSD-NDF-3M',
      direction: 'LONG',
      notionalUsd: '50000000.00',
      entryPrice: '1.0850',
      currentPrice: '1.0900',
      unrealizedPnlUsd: '230000.00',
      deltaSensitivityUsd: '50000000.00',
      vegaSensitivityUsd: '95000.00'
    }
  ];

  const FALLBACK_MARGIN = {
    accountId: 'HEDGE-CITADEL-ALPHA',
    accountName: 'Citadel Global Equity Relative Value Fund',
    grossUnnettedMarginUsd: '28800000.00',
    simmNetInitialMarginUsd: '12393546.71',
    nettingBenefitUsd: '16406453.29',
    nettingDiscountPercent: '56.97',
    variationMarginUsd: '0.00',
    totalMarginRequirementUsd: '12393546.71',
    pledgedCollateralUsd: '25000000.00',
    marginHealthStatus: 'HEALTHY'
  };

  useEffect(() => {
    fetchData();
    fetchMargin(selectedAccount);
  }, [selectedAccount]);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [posRes, statRes] = await Promise.allSettled([
        fetch('http://localhost:8080/api/v1/simm/positions'),
        fetch('http://localhost:8080/api/v1/simm/stats')
      ]);

      if (posRes.status === 'fulfilled' && posRes.value.ok) {
        const data = await posRes.value.json();
        setPositions(data.length ? data : FALLBACK_POSITIONS);
      } else {
        setPositions(FALLBACK_POSITIONS);
      }

      if (statRes.status === 'fulfilled' && statRes.value.ok) {
        const data = await statRes.value.json();
        setStats(data);
      }
    } catch (err) {
      console.warn('Backend offline, using institutional baseline:', err);
      setPositions(FALLBACK_POSITIONS);
    } finally {
      setLoading(false);
    }
  };

  const fetchMargin = async (accId) => {
    try {
      const res = await fetch(`http://localhost:8080/api/v1/simm/margin/${accId}`);
      if (res.ok) {
        const data = await res.json();
        setMarginReq(data);
      } else {
        setMarginReq(FALLBACK_MARGIN);
      }
    } catch (e) {
      setMarginReq(FALLBACK_MARGIN);
    }
  };

  const handlePriceShockSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/simm/price-shock', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ticker: shockTicker, newPrice: parseFloat(shockPrice) })
      });

      if (res.ok) {
        const updated = await res.json();
        setActionMessage({
          type: 'success',
          text: `Mark-to-Market Shock Applied to ${shockTicker}: Revalued ${updated.length} positions. PnL & Variation Margin refreshed.`
        });
        fetchData();
        fetchMargin(selectedAccount);
      }
    } catch (err) {
      setPositions(prev => prev.map(p => {
        if (p.underlyingTicker === shockTicker) {
          const ret = (parseFloat(shockPrice) - parseFloat(p.entryPrice)) / parseFloat(p.entryPrice);
          const pnl = p.direction === 'LONG' 
            ? (parseFloat(p.notionalUsd) * ret).toFixed(2)
            : (parseFloat(p.notionalUsd) * -ret).toFixed(2);
          return { ...p, currentPrice: parseFloat(shockPrice).toFixed(4), unrealizedPnlUsd: pnl };
        }
        return p;
      }));
      setActionMessage({
        type: 'success',
        text: `Simulated Shock: Revalued ${shockTicker} at $${shockPrice}.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleBookPosition = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const payload = {
        positionId: 'POS-' + Math.floor(1005 + Math.random() * 900),
        accountId,
        contractType,
        assetClass,
        underlyingTicker: ticker,
        direction,
        notionalUsd: parseFloat(notional),
        entryPrice: parseFloat(entryPrice)
      };

      const res = await fetch('http://localhost:8080/api/v1/simm/positions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const booked = await res.json();
        setActionMessage({
          type: 'success',
          text: `Successfully booked ${booked.direction} ${booked.underlyingTicker} for ${booked.accountName} ($${parseFloat(booked.notionalUsd).toLocaleString()} notional).`
        });
        fetchData();
        fetchMargin(selectedAccount);
      }
    } catch (err) {
      const delta = direction === 'LONG' ? notional : -notional;
      const sim = {
        positionId: 'POS-' + Math.floor(1005 + Math.random() * 900),
        accountId,
        accountName: accountId,
        contractType,
        assetClass,
        underlyingTicker: ticker,
        direction,
        notionalUsd: notional.toFixed(2),
        entryPrice: entryPrice.toFixed(4),
        currentPrice: entryPrice.toFixed(4),
        unrealizedPnlUsd: '0.00',
        deltaSensitivityUsd: delta.toFixed(2),
        vegaSensitivityUsd: (notional * 0.004).toFixed(2)
      };
      setPositions(prev => [sim, ...prev]);
      setActionMessage({
        type: 'success',
        text: `Simulated: Booked ${direction} ${ticker} position.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleReset = async () => {
    try {
      await fetch('http://localhost:8080/api/v1/simm/reset', { method: 'POST' });
      setActionMessage({ type: 'info', text: 'ISDA SIMM state reset to baseline.' });
      fetchData();
      fetchMargin(selectedAccount);
    } catch (e) {
      setActionMessage({ type: 'info', text: 'State reset simulated.' });
    }
  };

  return (
    <div className="space-y-6 text-slate-100 animate-fadeIn">
      {/* Platform Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-6 bg-gradient-to-r from-slate-900 via-purple-950/30 to-slate-900 border border-purple-900/50 rounded-2xl shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-purple-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="relative z-10">
          <div className="flex items-center gap-3 mb-2">
            <div className="p-2.5 bg-purple-500/20 text-purple-400 rounded-xl border border-purple-500/30 shadow-inner">
              <Scale className="w-6 h-6 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-2xl font-bold tracking-tight text-white flex items-center gap-2">
                  Cross-Asset Prime Brokerage & ISDA SIMM™ Engine
                </h1>
                <span className="px-2.5 py-0.5 text-xs font-semibold bg-purple-500/10 text-purple-400 border border-purple-500/30 rounded-full flex items-center gap-1">
                  <ShieldCheck className="w-3.5 h-3.5" /> BCBS-IOSCO UMR
                </span>
              </div>
              <p className="text-sm text-slate-400 mt-0.5">
                ISDA Standard Initial Margin Model (SIMM v2.6) &bull; Multi-Asset Sensitivity Correlation Netting &bull; Synthetic Equity TRS & SOFR Swaps
              </p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2 mt-3">
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              ISDA SIMM™ v2.6 Standard
            </span>
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              Delta & Vega Sensitivities
            </span>
            <span className="px-2 py-0.5 text-xs bg-purple-900/40 text-purple-300 border border-purple-800/60 rounded-md flex items-center gap-1">
              <Lock className="w-3 h-3 text-purple-400" /> Regulatory Correlation Netting Matrix
            </span>
            <span className="px-2 py-0.5 text-xs bg-emerald-900/40 text-emerald-300 border border-emerald-800/60 rounded-md">
              40% - 70% Initial Margin Reduction
            </span>
          </div>
        </div>

        <div className="flex items-center gap-2.5 relative z-10">
          <button
            onClick={() => { fetchData(); fetchMargin(selectedAccount); }}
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

      {/* Prime Brokerage KPI Ribbon */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* KPI 1 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-purple-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Gross Synthetic Notional</span>
            <div className="p-2 bg-purple-500/10 text-purple-400 rounded-lg">
              <DollarSign className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              ${parseFloat(stats.totalSyntheticNotionalUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-purple-400 font-medium">{stats.totalPositionsCount || 5} Contracts</span> &bull; Equity TRS & SOFR Swaps
            </div>
          </div>
        </div>

        {/* KPI 2 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-emerald-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">SIMM Net Initial Margin</span>
            <div className="p-2 bg-emerald-500/10 text-emerald-400 rounded-lg">
              <ShieldCheck className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-emerald-400 tracking-tight">
              ${parseFloat(stats.totalSimmNetInitialMarginUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-emerald-400 font-medium">99% 10-day MPOR</span> &bull; Regulatory Compliant
            </div>
          </div>
        </div>

        {/* KPI 3 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-blue-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Correlation Netting Relief</span>
            <div className="p-2 bg-blue-500/10 text-blue-400 rounded-lg">
              <Percent className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              {stats.overallNettingDiscountPercent}% <span className="text-xs text-blue-400 font-normal">Discount</span>
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-blue-400 font-medium">Hedged Book Offsets</span> &bull; Capital Efficient
            </div>
          </div>
        </div>

        {/* KPI 4 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-amber-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Total Capital Saved</span>
            <div className="p-2 bg-amber-500/10 text-amber-400 rounded-lg">
              <Coins className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-amber-400 tracking-tight">
              ${parseFloat(stats.totalNettingBenefitUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              Gross $54.1M $\to$ Net $25.5M Required
            </div>
          </div>
        </div>
      </div>

      {/* Main Two-Column Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: ISDA SIMM Account Margining Analysis (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-purple-500/10 text-purple-400 rounded-lg">
                  <PieChart className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-lg font-bold text-white">ISDA SIMM™ Margin Calculator & Health</h2>
                  <p className="text-xs text-slate-400">BCBS-IOSCO multi-asset correlation netting across sensitivities</p>
                </div>
              </div>
              <select
                value={selectedAccount}
                onChange={(e) => setSelectedAccount(e.target.value)}
                className="bg-slate-950 border border-slate-800 rounded-xl px-3 py-1.5 text-xs text-white"
              >
                <option value="HEDGE-CITADEL-ALPHA">Citadel Equity RV Fund</option>
                <option value="HEDGE-MILLENNIUM-MACRO">Millennium Macro Fund</option>
                <option value="HEDGE-POINT72-QUANT">Point72 Quant Alpha</option>
              </select>
            </div>

            {marginReq && (
              <div className="space-y-4">
                {/* Status banner */}
                <div className={`p-4 rounded-xl border flex items-center justify-between ${
                  marginReq.marginHealthStatus === 'HEALTHY'
                    ? 'bg-emerald-950/40 border-emerald-500/50 text-emerald-300'
                    : marginReq.marginHealthStatus === 'WARNING_MARGIN_CALL'
                    ? 'bg-amber-950/40 border-amber-500/50 text-amber-300'
                    : 'bg-rose-950/40 border-rose-500/50 text-rose-300'
                }`}>
                  <div className="flex items-center gap-2">
                    <ShieldCheck className="w-5 h-5 shrink-0" />
                    <div>
                      <div className="text-xs font-bold uppercase tracking-wider">
                        PORTFOLIO STATUS: {marginReq.marginHealthStatus}
                      </div>
                      <div className="text-[11px] text-slate-300">
                        Pledged Collateral: ${parseFloat(marginReq.pledgedCollateralUsd).toLocaleString()} USD
                      </div>
                    </div>
                  </div>
                  <span className="text-xs font-mono font-bold px-2.5 py-1 bg-slate-900 rounded-lg">
                    {marginReq.nettingDiscountPercent}% Discount
                  </span>
                </div>

                {/* Margining Breakdown Grid */}
                <div className="grid grid-cols-2 gap-3 text-xs">
                  <div className="p-3.5 bg-slate-950 rounded-xl border border-slate-800">
                    <div className="text-[10px] text-slate-400 uppercase mb-1">Gross Unnetted Margin</div>
                    <div className="text-base font-bold text-slate-300">
                      ${parseFloat(marginReq.grossUnnettedMarginUsd).toLocaleString()}
                    </div>
                    <div className="text-[10px] text-slate-500 mt-1">Simple sum of weighted sensitivities</div>
                  </div>

                  <div className="p-3.5 bg-purple-950/30 rounded-xl border border-purple-800/40">
                    <div className="text-[10px] text-purple-400 uppercase mb-1">SIMM Net Initial Margin</div>
                    <div className="text-base font-bold text-purple-300">
                      ${parseFloat(marginReq.simmNetInitialMarginUsd).toLocaleString()}
                    </div>
                    <div className="text-[10px] text-emerald-400 mt-1">
                      -${parseFloat(marginReq.nettingBenefitUsd).toLocaleString()} Correlation Netting
                    </div>
                  </div>

                  <div className="p-3.5 bg-slate-950 rounded-xl border border-slate-800">
                    <div className="text-[10px] text-slate-400 uppercase mb-1">Variation Margin (MTM)</div>
                    <div className="text-base font-bold text-white">
                      ${parseFloat(marginReq.variationMarginUsd).toLocaleString()}
                    </div>
                    <div className="text-[10px] text-slate-500 mt-1">Daily mark-to-market loss cover</div>
                  </div>

                  <div className="p-3.5 bg-slate-950 rounded-xl border border-slate-800">
                    <div className="text-[10px] text-slate-400 uppercase mb-1">Total Margin Requirement</div>
                    <div className="text-base font-bold text-emerald-400">
                      ${parseFloat(marginReq.totalMarginRequirementUsd).toLocaleString()}
                    </div>
                    <div className="text-[10px] text-slate-400 mt-1">Initial Margin + Variation Margin</div>
                  </div>
                </div>

                {/* Regulatory Correlation Formula Info */}
                <div className="p-3 bg-slate-950 rounded-xl border border-slate-800 text-[11px] text-slate-400 font-mono">
                  <div>ISDA SIMM v2.6 Formula: K = √(Σ WSᵢ² + Σⱼ≠ᵢ ρᵢⱼ·WSᵢ·WSⱼ)</div>
                  <div className="text-purple-400 mt-1">Equity Intra-Class Correlation: ρ = 0.65 &bull; IR vs FX: ρ = 0.30</div>
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Right Column: Book Synthetic Position & Mark-to-Market Price Shock (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          {/* Price Shock Tool */}
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3 mb-4">
              <div className="flex items-center gap-2 text-white font-bold text-sm">
                <Flame className="w-4 h-4 text-rose-400" />
                <span>Mark-to-Market Price Shock Simulator</span>
              </div>
              <span className="text-xs text-rose-400 font-medium">MTM PnL & Variation Margin</span>
            </div>

            <form onSubmit={handlePriceShockSubmit} className="space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Underlying Ticker</label>
                  <select
                    value={shockTicker}
                    onChange={(e) => setShockTicker(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-white"
                  >
                    <option value="SPX-500-TRS">SPX-500-TRS (S&P 500)</option>
                    <option value="QQQ-TECH-TRS">QQQ-TECH-TRS (Tech Basket)</option>
                    <option value="SOFR-10Y-IRS">SOFR-10Y-IRS (10Y Swap)</option>
                    <option value="EURUSD-NDF-3M">EURUSD-NDF-3M (EUR/USD)</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs text-slate-400 mb-1">New Market Price</label>
                  <input
                    type="number"
                    step="0.01"
                    value={shockPrice}
                    onChange={(e) => setShockPrice(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-white"
                  />
                </div>
              </div>
              <button
                type="submit"
                disabled={loading}
                className="w-full py-2 bg-rose-950/50 hover:bg-rose-900/50 text-rose-300 border border-rose-800/50 rounded-xl text-xs font-semibold transition"
              >
                Apply Market Price Shock & Recalculate Margin
              </button>
            </form>
          </div>

          {/* Book Synthetic Position Form */}
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3 mb-4">
              <div className="flex items-center gap-2 text-white font-bold text-sm">
                <ArrowUpDown className="w-4 h-4 text-purple-400" />
                <span>Book Synthetic Cross-Asset Position</span>
              </div>
              <span className="text-xs text-slate-400">Total Return Swap (TRS)</span>
            </div>

            <form onSubmit={handleBookPosition} className="space-y-3 text-xs">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Hedge Fund Account</label>
                  <select
                    value={accountId}
                    onChange={(e) => setAccountId(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  >
                    <option value="HEDGE-POINT72-QUANT">Point72 Quant Alpha</option>
                    <option value="HEDGE-CITADEL-ALPHA">Citadel Equity RV</option>
                    <option value="HEDGE-MILLENNIUM-MACRO">Millennium Macro</option>
                  </select>
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Contract Type</label>
                  <select
                    value={contractType}
                    onChange={(e) => setContractType(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  >
                    <option value="TOTAL_RETURN_SWAP_EQUITY">Total Return Swap (Equity)</option>
                    <option value="NON_DELIVERABLE_FORWARD_FX">NDF (FX)</option>
                    <option value="SOFR_INTEREST_RATE_SWAP">SOFR IRS (Rates)</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-2">
                <div>
                  <label className="block text-slate-400 mb-1">Ticker</label>
                  <input
                    type="text"
                    value={ticker}
                    onChange={(e) => setTicker(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Direction</label>
                  <select
                    value={direction}
                    onChange={(e) => setDirection(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  >
                    <option value="LONG">LONG</option>
                    <option value="SHORT">SHORT</option>
                  </select>
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Notional ($)</label>
                  <input
                    type="number"
                    value={notional}
                    onChange={(e) => setNotional(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-2 bg-purple-600 hover:bg-purple-500 font-semibold text-white rounded-xl transition shadow-lg shadow-purple-950/40"
              >
                Book Synthetic Position & Update SIMM Netting
              </button>
            </form>
          </div>
        </div>
      </div>

      {/* Synthetic Positions Ledger */}
      <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-blue-500/10 text-blue-400 rounded-lg">
              <Database className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-white">Cross-Asset Synthetic Positions & Delta Sensitivities Ledger</h2>
              <p className="text-xs text-slate-400">Multi-asset portfolio exposures, MTM PnL, and ISDA SIMM risk factors</p>
            </div>
          </div>
          <span className="text-xs text-slate-400 font-mono">
            {positions.length} Positions Active
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950 text-slate-400 uppercase text-[10px] tracking-wider border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Position ID / Account</th>
                <th className="py-3 px-4">Contract / Asset Class</th>
                <th className="py-3 px-4">Underlying Ticker</th>
                <th className="py-3 px-4 text-center">Direction</th>
                <th className="py-3 px-4 text-right">Notional Value</th>
                <th className="py-3 px-4 text-right">Entry &rarr; MTM Price</th>
                <th className="py-3 px-4 text-right">Unrealized PnL</th>
                <th className="py-3 px-4 text-right">Delta Sensitivity</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono">
              {positions.map((p) => {
                const isPnlPositive = parseFloat(p.unrealizedPnlUsd) >= 0;
                return (
                  <tr key={p.positionId} className="hover:bg-slate-800/40 transition">
                    <td className="py-3 px-4 font-sans">
                      <div className="font-bold text-purple-400 font-mono">{p.positionId}</div>
                      <div className="text-[11px] text-white font-medium">{p.accountName}</div>
                    </td>
                    <td className="py-3 px-4 font-sans">
                      <div className="text-slate-300 font-medium">{p.contractType}</div>
                      <span className="text-[10px] px-1.5 py-0.5 rounded bg-slate-800 text-purple-300 font-mono">
                        {p.assetClass}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-white font-bold">
                      {p.underlyingTicker}
                    </td>
                    <td className="py-3 px-4 text-center font-sans">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                        p.direction === 'LONG' ? 'bg-emerald-950/60 text-emerald-400 border border-emerald-800/50' :
                        'bg-rose-950/60 text-rose-400 border border-rose-800/50'
                      }`}>
                        {p.direction}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-right font-medium text-white">
                      ${parseFloat(p.notionalUsd).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                    <td className="py-3 px-4 text-right text-slate-300">
                      ${parseFloat(p.entryPrice).toFixed(2)} &rarr; <span className="font-bold text-white">${parseFloat(p.currentPrice).toFixed(2)}</span>
                    </td>
                    <td className={`py-3 px-4 text-right font-bold ${
                      isPnlPositive ? 'text-emerald-400' : 'text-rose-400'
                    }`}>
                      {isPnlPositive ? '+' : ''}${parseFloat(p.unrealizedPnlUsd).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                    <td className="py-3 px-4 text-right text-purple-300">
                      ${parseFloat(p.deltaSensitivityUsd).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
