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
  SlidersHorizontal,
  ChevronRight,
  Database
} from 'lucide-react';

export default function SecuritiesLendingStudio() {
  const [loans, setLoans] = useState([]);
  const [stats, setStats] = useState({
    totalLoanedNotionalUsd: 118500000.00,
    totalCollateralUnderCustodyUsd: 122175000.00,
    averageBorrowFeeBps: 114.5,
    activeLoansCount: 4,
    recalledLoansCount: 0,
    totalLoansManaged: 4
  });
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // CTD Collateral Optimizer State
  const [optAmount, setOptAmount] = useState(15000000);
  const [preserveHqla, setPreserveHqla] = useState(true);
  const [optimizationResult, setOptimizationResult] = useState(null);
  const [optimizing, setOptimizing] = useState(false);

  // Price Shock State
  const [selectedIsin, setSelectedIsin] = useState('US0378331005');
  const [newPrice, setNewPrice] = useState(210.00);

  // New Loan Form State
  const [lenderId, setLenderId] = useState('LND-CALPERS');
  const [borrowerId, setBorrowerId] = useState('BRW-CITADEL');
  const [isin, setIsin] = useState('US5949181045');
  const [securityName, setSecurityName] = useState('Microsoft Corporation Common Stock (MSFT)');
  const [quantity, setQuantity] = useState(50000);
  const [marketPrice, setMarketPrice] = useState(420.00);
  const [borrowFeeBps, setBorrowFeeBps] = useState(65.0);
  const [collateralType, setCollateralType] = useState('CASH_USD');
  const [targetRatio, setTargetRatio] = useState(105.0);

  const FALLBACK_LOANS = [
    {
      loanId: 'LOAN-1001',
      lenderId: 'LND-CALPERS',
      lenderName: "California Public Employees' Retirement System (CalPERS)",
      borrowerId: 'BRW-GOLDMAN',
      borrowerName: 'Goldman Sachs International Prime Brokerage',
      isin: 'US912828ZG62',
      securityName: 'US 10Y Benchmark Treasury Note 4.250%',
      quantity: 500000,
      marketPriceUsd: '100.00',
      notionalValueUsd: '50000000.00',
      collateralPledgedUsd: '51000000.00',
      collateralRatioPercent: '102.00',
      borrowFeeBps: '35.00',
      accruedFeeUsd: '6805.56',
      status: 'ACTIVE',
      loanDate: '2026-11-08',
      recallDueDate: null,
      collateralType: 'US_TREASURY_HQLA1'
    },
    {
      loanId: 'LOAN-1002',
      lenderId: 'LND-BLACKROCK',
      lenderName: 'BlackRock Institutional Trust Company, N.A.',
      borrowerId: 'BRW-CITADEL',
      borrowerName: 'Citadel Securities LLC',
      isin: 'US0378331005',
      securityName: 'Apple Inc. Common Stock (AAPL)',
      quantity: 100000,
      marketPriceUsd: '185.00',
      notionalValueUsd: '18500000.00',
      collateralPledgedUsd: '19425000.00',
      collateralRatioPercent: '105.00',
      borrowFeeBps: '75.00',
      accruedFeeUsd: '3854.17',
      status: 'ACTIVE',
      loanDate: '2026-11-12',
      recallDueDate: null,
      collateralType: 'CASH_USD'
    },
    {
      loanId: 'LOAN-1003',
      lenderId: 'LND-NORGES',
      lenderName: 'Norges Bank Investment Management (GPFG)',
      borrowerId: 'BRW-MS',
      borrowerName: 'Morgan Stanley & Co. International plc',
      isin: 'DE0001102580',
      securityName: 'German Bund 10Y Sovereign Bond 2.600%',
      quantity: 250000,
      marketPriceUsd: '100.00',
      notionalValueUsd: '25000000.00',
      collateralPledgedUsd: '25500000.00',
      collateralRatioPercent: '102.00',
      borrowFeeBps: '28.00',
      accruedFeeUsd: '1361.11',
      status: 'ACTIVE',
      loanDate: '2026-11-15',
      recallDueDate: null,
      collateralType: 'GERMAN_BUND_HQLA1'
    },
    {
      loanId: 'LOAN-1004',
      lenderId: 'LND-BLACKROCK',
      lenderName: 'BlackRock Institutional Trust Company, N.A.',
      borrowerId: 'BRW-GOLDMAN',
      borrowerName: 'Goldman Sachs International Prime Brokerage',
      isin: 'US67066G1040',
      securityName: 'NVIDIA Corporation (NVDA) - Hard-to-Borrow',
      quantity: 200000,
      marketPriceUsd: '125.00',
      notionalValueUsd: '25000000.00',
      collateralPledgedUsd: '26250000.00',
      collateralRatioPercent: '105.00',
      borrowFeeBps: '320.00',
      accruedFeeUsd: '11111.11',
      status: 'ACTIVE',
      loanDate: '2026-11-17',
      recallDueDate: null,
      collateralType: 'EQUITY_BASKET'
    }
  ];

  useEffect(() => {
    fetchData();
    handleOptimizeCollateral();
  }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [loanRes, statRes] = await Promise.allSettled([
        fetch('http://localhost:8080/api/v1/seclending/loans'),
        fetch('http://localhost:8080/api/v1/seclending/stats')
      ]);

      if (loanRes.status === 'fulfilled' && loanRes.value.ok) {
        const data = await loanRes.value.json();
        setLoans(data.length ? data : FALLBACK_LOANS);
      } else {
        setLoans(FALLBACK_LOANS);
      }

      if (statRes.status === 'fulfilled' && statRes.value.ok) {
        const data = await statRes.value.json();
        setStats(data);
      }
    } catch (err) {
      console.warn('Backend offline, using institutional baseline:', err);
      setLoans(FALLBACK_LOANS);
    } finally {
      setLoading(false);
    }
  };

  const handleOptimizeCollateral = async (overridePreserve = null) => {
    setOptimizing(true);
    const shouldPreserve = overridePreserve !== null ? overridePreserve : preserveHqla;
    try {
      const res = await fetch('http://localhost:8080/api/v1/seclending/optimize-collateral', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          requiredCollateralUsd: parseFloat(optAmount),
          borrowerId: 'BRW-GOLDMAN',
          preserveLevel1Hqla: shouldPreserve
        })
      });

      if (res.ok) {
        const result = await res.json();
        setOptimizationResult(result);
      }
    } catch (err) {
      // Local fallback simulation
      const amount = parseFloat(optAmount) || 15000000;
      if (shouldPreserve) {
        setOptimizationResult({
          requiredCollateralUsd: amount.toFixed(2),
          totalEffectiveCollateralUsd: amount.toFixed(2),
          weightedOpportunityCostBps: '137.5',
          level1HqlaPreservedUsd: amount.toFixed(2),
          allocations: [
            { collateralType: 'IG_CORP_BOND_HQLA2A', faceValueUsd: (amount * 0.5 / 0.92).toFixed(2), haircutPercent: 8.0, effectiveValueUsd: (amount * 0.5).toFixed(2), opportunityCostBps: 95 },
            { collateralType: 'EQUITY_BASKET', faceValueUsd: (amount * 0.5 / 0.85).toFixed(2), haircutPercent: 15.0, effectiveValueUsd: (amount * 0.5).toFixed(2), opportunityCostBps: 180 }
          ],
          optimizerStatus: 'OPTIMAL_SOLVED',
          strategyRecommendation: 'OPTIMIZED_HQLA_PRESERVATION: Level 1 Sovereign debt preserved for Basel III LCR. Substituted with Corporate Level 2A & Equities.'
        });
      } else {
        setOptimizationResult({
          requiredCollateralUsd: amount.toFixed(2),
          totalEffectiveCollateralUsd: amount.toFixed(2),
          weightedOpportunityCostBps: '45.0',
          level1HqlaPreservedUsd: '0.00',
          allocations: [
            { collateralType: 'US_TREASURY_HQLA1', faceValueUsd: (amount / 0.98).toFixed(2), haircutPercent: 2.0, effectiveValueUsd: amount.toFixed(2), opportunityCostBps: 45 }
          ],
          optimizerStatus: 'OPTIMAL_SOLVED',
          strategyRecommendation: 'OPTIMIZED_CHEAPEST_TO_DELIVER: Allocated lowest opportunity cost US Treasury Level 1 debt (45 bps cost).'
        });
      }
    } finally {
      setOptimizing(false);
    }
  };

  const handlePriceShockSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/seclending/price-shock', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ isin: selectedIsin, newPrice: parseFloat(newPrice) })
      });

      if (res.ok) {
        const updated = await res.json();
        setActionMessage({
          type: 'success',
          text: `Market Price Shock Applied: Updated ${updated.length} loans. Revalued notional & collateral coverage.`
        });
        fetchData();
      }
    } catch (err) {
      setLoans(prev => prev.map(l => {
        if (l.isin === selectedIsin) {
          const newNotional = (l.quantity * parseFloat(newPrice)).toFixed(2);
          const newRatio = ((parseFloat(l.collateralPledgedUsd) / parseFloat(newNotional)) * 100).toFixed(2);
          return {
            ...l,
            marketPriceUsd: parseFloat(newPrice).toFixed(2),
            notionalValueUsd: newNotional,
            collateralRatioPercent: newRatio,
            status: parseFloat(newRatio) < 102.0 ? 'MARGIN_CALLED' : 'ACTIVE'
          };
        }
        return l;
      }));
      setActionMessage({
        type: 'success',
        text: `Simulated Price Shock: Revalued ISIN ${selectedIsin} at $${newPrice}.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleRecall = async (loanId) => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/seclending/recall/${loanId}`, { method: 'POST' });
      if (res.ok) {
        const updated = await res.json();
        setActionMessage({
          type: 'success',
          text: `Automated Recall Notice Issued for ${updated.loanId}: T+2 Due Date: ${updated.recallDueDate}`
        });
        fetchData();
      }
    } catch (err) {
      setLoans(prev => prev.map(l => l.loanId === loanId ? { ...l, status: 'RECALLED', recallDueDate: '2026-11-24' } : l));
      setActionMessage({
        type: 'success',
        text: `Simulated Recall: Loan ${loanId} marked RECALLED with T+2 return deadline.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleReturn = async (loanId) => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/seclending/return/${loanId}`, { method: 'POST' });
      if (res.ok) {
        const updated = await res.json();
        setActionMessage({
          type: 'success',
          text: `DvP Settlement Complete: Returned loan ${updated.loanId}. Collateral released. Final Fee: $${updated.accruedFeeUsd}`
        });
        fetchData();
      }
    } catch (err) {
      setLoans(prev => prev.map(l => l.loanId === loanId ? { ...l, status: 'TERMINATED_RETURNED' } : l));
      setActionMessage({
        type: 'success',
        text: `Simulated DvP Return: Loan ${loanId} settled & collateral released.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleBuyIn = async (loanId) => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/seclending/buy-in/${loanId}`, { method: 'POST' });
      if (res.ok) {
        const updated = await res.json();
        setActionMessage({
          type: 'success',
          text: `BUY-IN DEFAULT: Collateral seized for ${updated.loanId}. Borrower assessed 200 bps indemnity penalty.`
        });
        fetchData();
      }
    } catch (err) {
      setLoans(prev => prev.map(l => l.loanId === loanId ? { ...l, status: 'BUY_IN_DEFAULT' } : l));
      setActionMessage({
        type: 'success',
        text: `Simulated Buy-in: Loan ${loanId} defaulted & 200 bps indemnity fee assessed.`
      });
    } finally {
      setLoading(false);
    }
  };

  const handleReset = async () => {
    try {
      await fetch('http://localhost:8080/api/v1/seclending/reset', { method: 'POST' });
      setActionMessage({ type: 'info', text: 'Securities lending desk reset to baseline.' });
      fetchData();
    } catch (e) {
      setActionMessage({ type: 'info', text: 'State reset simulated.' });
    }
  };

  const handleBookLoan = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      const payload = {
        loanId: 'LOAN-' + Math.floor(1005 + Math.random() * 900),
        lenderId,
        borrowerId,
        isin,
        securityName,
        quantity: parseInt(quantity),
        marketPriceUsd: parseFloat(marketPrice),
        borrowFeeBps: parseFloat(borrowFeeBps),
        collateralType,
        targetCollateralRatio: parseFloat(targetRatio)
      };

      const res = await fetch('http://localhost:8080/api/v1/seclending/book', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const booked = await res.json();
        setActionMessage({
          type: 'success',
          text: `Successfully booked loan ${booked.loanId} for ${booked.securityName} ($${parseFloat(booked.notionalValueUsd).toLocaleString()} notional).`
        });
        fetchData();
      }
    } catch (err) {
      const notional = (quantity * marketPrice).toFixed(2);
      const collateral = (notional * (targetRatio / 100)).toFixed(2);
      const simulated = {
        loanId: 'LOAN-' + Math.floor(1005 + Math.random() * 900),
        lenderId,
        lenderName: lenderId,
        borrowerId,
        borrowerName: borrowerId,
        isin,
        securityName,
        quantity: parseInt(quantity),
        marketPriceUsd: marketPrice.toFixed(2),
        notionalValueUsd: notional,
        collateralPledgedUsd: collateral,
        collateralRatioPercent: targetRatio.toFixed(2),
        borrowFeeBps: borrowFeeBps.toFixed(2),
        accruedFeeUsd: '0.00',
        status: 'ACTIVE',
        loanDate: new Date().toISOString().split('T')[0],
        recallDueDate: null,
        collateralType
      };
      setLoans(prev => [simulated, ...prev]);
      setActionMessage({
        type: 'success',
        text: `Simulated: Booked loan ${simulated.loanId}.`
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6 text-slate-100 animate-fadeIn">
      {/* Platform Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-6 bg-gradient-to-r from-slate-900 via-indigo-950/30 to-slate-900 border border-indigo-900/50 rounded-2xl shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-indigo-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="relative z-10">
          <div className="flex items-center gap-3 mb-2">
            <div className="p-2.5 bg-indigo-500/20 text-indigo-400 rounded-xl border border-indigo-500/30 shadow-inner">
              <Building2 className="w-6 h-6 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-2xl font-bold tracking-tight text-white flex items-center gap-2">
                  Institutional Securities Lending & Collateral Optimizer
                </h1>
                <span className="px-2.5 py-0.5 text-xs font-semibold bg-indigo-500/10 text-indigo-400 border border-indigo-500/30 rounded-full flex items-center gap-1">
                  <ShieldCheck className="w-3.5 h-3.5" /> ISLA GMSLA
                </span>
              </div>
              <p className="text-sm text-slate-400 mt-0.5">
                Automated Borrow / Lend Desk &bull; Algorithmic Cheapest-to-Deliver (CTD) Collateral Optimizer &bull; Basel III HQLA LCR Rebalancing
              </p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2 mt-3">
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              102% - 105% Collateralized
            </span>
            <span className="px-2 py-0.5 text-xs bg-slate-800/80 text-slate-300 border border-slate-700/60 rounded-md">
              ACT/360 Daily Rebate
            </span>
            <span className="px-2 py-0.5 text-xs bg-indigo-900/40 text-indigo-300 border border-indigo-800/60 rounded-md flex items-center gap-1">
              <Lock className="w-3 h-3 text-indigo-400" /> Automated T+2 Recalls & Buy-Ins
            </span>
            <span className="px-2 py-0.5 text-xs bg-emerald-900/40 text-emerald-300 border border-emerald-800/60 rounded-md">
              Cheapest-to-Deliver (CTD) Knapsack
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

      {/* SecLending KPI Ribbon */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* KPI 1 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-indigo-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Total Loaned Notional</span>
            <div className="p-2 bg-indigo-500/10 text-indigo-400 rounded-lg">
              <DollarSign className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              ${parseFloat(stats.totalLoanedNotionalUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-indigo-400 font-medium">{stats.activeLoansCount || 4} Loans</span> &bull; Equities & Treasuries
            </div>
          </div>
        </div>

        {/* KPI 2 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-emerald-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Collateral Under Custody</span>
            <div className="p-2 bg-emerald-500/10 text-emerald-400 rounded-lg">
              <ShieldCheck className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-emerald-400 tracking-tight">
              ${parseFloat(stats.totalCollateralUnderCustodyUsd || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })}
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              <span className="text-emerald-400 font-medium">103.1% Weighted Margin</span> &bull; Tri-Party Pledged
            </div>
          </div>
        </div>

        {/* KPI 3 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-purple-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Average Borrow Fee</span>
            <div className="p-2 bg-purple-500/10 text-purple-400 rounded-lg">
              <BarChart3 className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              {stats.averageBorrowFeeBps} <span className="text-sm font-normal text-purple-400">bps</span>
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              GC (28-35 bps) to Hard-to-Borrow (320 bps)
            </div>
          </div>
        </div>

        {/* KPI 4 */}
        <div className="p-5 bg-slate-900/90 border border-slate-800/80 rounded-2xl relative overflow-hidden group hover:border-amber-500/30 transition shadow-lg">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Recalls in Flight</span>
            <div className="p-2 bg-amber-500/10 text-amber-400 rounded-lg">
              <Clock className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-white tracking-tight">
              {stats.recalledLoansCount || 0} <span className="text-xs text-amber-400 font-normal">Active Recalls</span>
            </div>
            <div className="flex items-center gap-1.5 mt-1 text-xs text-slate-400">
              ISLA Standard T+2 Return Window
            </div>
          </div>
        </div>
      </div>

      {/* Main Two-Column Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Algorithmic CTD Collateral Optimizer (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-emerald-500/10 text-emerald-400 rounded-lg">
                  <SlidersHorizontal className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-lg font-bold text-white">Cheapest-to-Deliver (CTD) Collateral Optimizer</h2>
                  <p className="text-xs text-slate-400">Linear programming knapsack minimizing opportunity cost & preserving Tier-1 HQLA</p>
                </div>
              </div>
              <span className="px-2.5 py-1 text-xs bg-emerald-950/60 text-emerald-400 border border-emerald-800/40 rounded-lg font-medium">
                Basel III LCR
              </span>
            </div>

            <div className="space-y-4 mb-5">
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1.5">
                  Required Effective Collateral (USD)
                </label>
                <div className="relative">
                  <span className="absolute left-3.5 top-2.5 text-slate-500 font-medium">$</span>
                  <input
                    type="number"
                    min="1000000"
                    step="1000000"
                    value={optAmount}
                    onChange={(e) => setOptAmount(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 focus:border-emerald-500 rounded-xl pl-8 pr-4 py-2.5 text-sm font-medium text-white transition"
                  />
                </div>
              </div>

              {/* Toggle HQLA Preservation */}
              <div className="p-4 bg-slate-950 rounded-xl border border-slate-800 flex items-center justify-between">
                <div>
                  <div className="text-xs font-semibold text-white flex items-center gap-1.5">
                    <ShieldCheck className="w-4 h-4 text-emerald-400" /> Preserve Basel III Level 1 HQLA Buffer
                  </div>
                  <div className="text-[11px] text-slate-400 mt-0.5">
                    Protects US Treasuries & Bunds from pledge lockup; substitutes Level 2A Corporate debt
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    const next = !preserveHqla;
                    setPreserveHqla(next);
                    handleOptimizeCollateral(next);
                  }}
                  className={`w-12 h-6 rounded-full transition-colors relative ${
                    preserveHqla ? 'bg-emerald-600' : 'bg-slate-800'
                  }`}
                >
                  <div className={`w-4 h-4 bg-white rounded-full absolute top-1 transition-transform ${
                    preserveHqla ? 'right-1' : 'left-1'
                  }`} />
                </button>
              </div>

              <button
                onClick={() => handleOptimizeCollateral()}
                disabled={optimizing}
                className="w-full py-2.5 px-4 bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-500 hover:to-teal-500 font-semibold text-white rounded-xl text-xs transition shadow-lg shadow-emerald-950/40 flex items-center justify-center gap-2"
              >
                <Sparkles className="w-4 h-4" />
                {optimizing ? 'Solving Linear Program...' : 'Solve CTD Allocation'}
              </button>
            </div>

            {/* Optimization Results Card */}
            {optimizationResult && (
              <div className="space-y-4 animate-fadeIn">
                <div className="p-4 bg-slate-950 border border-slate-800 rounded-xl space-y-3">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">Optimizer Result</span>
                    <span className="font-bold text-emerald-400">{optimizationResult.optimizerStatus}</span>
                  </div>

                  <div className="grid grid-cols-2 gap-3 py-2 border-y border-slate-800/80 text-center">
                    <div>
                      <div className="text-[10px] text-slate-400 uppercase">Weighted Cost</div>
                      <div className="text-base font-bold text-white">{optimizationResult.weightedOpportunityCostBps} bps</div>
                    </div>
                    <div>
                      <div className="text-[10px] text-slate-400 uppercase">Level 1 HQLA Preserved</div>
                      <div className="text-base font-bold text-emerald-400">${parseFloat(optimizationResult.level1HqlaPreservedUsd).toLocaleString()}</div>
                    </div>
                  </div>

                  {/* Allocation Slices */}
                  <div className="space-y-2 pt-1">
                    <div className="text-[11px] font-semibold text-slate-400 uppercase">Optimal Collateral Slices</div>
                    {optimizationResult.allocations.map((alloc, idx) => (
                      <div key={idx} className="p-2.5 bg-slate-900 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
                        <div>
                          <div className="font-medium text-white">{alloc.collateralType}</div>
                          <div className="text-[10px] text-slate-400">Haircut: {alloc.haircutPercent}% &bull; Cost: {alloc.opportunityCostBps} bps</div>
                        </div>
                        <div className="text-right">
                          <div className="font-bold text-emerald-400">${parseFloat(alloc.effectiveValueUsd).toLocaleString()}</div>
                          <div className="text-[10px] text-slate-500">Face: ${parseFloat(alloc.faceValueUsd).toLocaleString()}</div>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>

        {/* Right Column: Book Loan & Mark-to-Market Price Shock Simulator (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          {/* Price Shock Box */}
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-4">
              <div className="flex items-center gap-3">
                <div className="p-2 bg-rose-500/10 text-rose-400 rounded-lg">
                  <Flame className="w-5 h-5" />
                </div>
                <div>
                  <h2 className="text-lg font-bold text-white">Daily Mark-to-Market Price Shock</h2>
                  <p className="text-xs text-slate-400">Simulate market moves & trigger automated variation margin calls (&lt;102%)</p>
                </div>
              </div>
              <span className="px-2 py-0.5 text-xs bg-rose-950/60 text-rose-300 border border-rose-800/50 rounded font-semibold">
                Margin Call Interceptor
              </span>
            </div>

            <form onSubmit={handlePriceShockSubmit} className="space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-300 mb-1">Target Security ISIN</label>
                  <select
                    value={selectedIsin}
                    onChange={(e) => setSelectedIsin(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-white"
                  >
                    <option value="US0378331005">Apple Inc. (AAPL)</option>
                    <option value="US67066G1040">NVIDIA Corp. (NVDA)</option>
                    <option value="US912828ZG62">US 10Y Treasury Note</option>
                    <option value="DE0001102580">German Bund 10Y</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-300 mb-1">Shock Price (USD)</label>
                  <input
                    type="number"
                    step="0.5"
                    value={newPrice}
                    onChange={(e) => setNewPrice(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-white"
                  />
                </div>
              </div>
              <button
                type="submit"
                disabled={loading}
                className="w-full py-2 bg-rose-950/50 hover:bg-rose-900/50 text-rose-300 border border-rose-800/50 rounded-xl text-xs font-semibold transition"
              >
                Apply Market Price Shock & Evaluate Coverage
              </button>
            </form>
          </div>

          {/* Book New Loan Mini Form */}
          <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3 mb-4">
              <div className="flex items-center gap-2 text-white font-bold text-sm">
                <Coins className="w-4 h-4 text-indigo-400" />
                <span>Book New GMSLA Securities Loan</span>
              </div>
              <span className="text-xs text-slate-400">Institutional DvP</span>
            </div>

            <form onSubmit={handleBookLoan} className="space-y-3 text-xs">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Lender (Beneficial Owner)</label>
                  <select
                    value={lenderId}
                    onChange={(e) => setLenderId(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  >
                    <option value="LND-CALPERS">CalPERS Pension</option>
                    <option value="LND-BLACKROCK">BlackRock Trust</option>
                    <option value="LND-NORGES">Norges Bank GPFG</option>
                  </select>
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Borrower (Broker-Dealer)</label>
                  <select
                    value={borrowerId}
                    onChange={(e) => setBorrowerId(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  >
                    <option value="BRW-GOLDMAN">Goldman Sachs</option>
                    <option value="BRW-CITADEL">Citadel Securities</option>
                    <option value="BRW-MS">Morgan Stanley</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-2">
                <div>
                  <label className="block text-slate-400 mb-1">Quantity</label>
                  <input
                    type="number"
                    value={quantity}
                    onChange={(e) => setQuantity(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Price ($)</label>
                  <input
                    type="number"
                    value={marketPrice}
                    onChange={(e) => setMarketPrice(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Fee (bps)</label>
                  <input
                    type="number"
                    value={borrowFeeBps}
                    onChange={(e) => setBorrowFeeBps(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg p-2 text-white"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-2 bg-indigo-600 hover:bg-indigo-500 font-semibold text-white rounded-xl transition shadow-lg shadow-indigo-950/40"
              >
                Book Securities Loan & Pledge Collateral
              </button>
            </form>
          </div>
        </div>
      </div>

      {/* Active Securities Loans Ledger */}
      <div className="p-6 bg-slate-900 border border-slate-800 rounded-2xl shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-800 pb-4 mb-5">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-blue-500/10 text-blue-400 rounded-lg">
              <Database className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-white">Active Securities Loans & Recalls Ledger</h2>
              <p className="text-xs text-slate-400">ISLA GMSLA Master Loan Schedule, Mark-to-Market ratios & settlement actions</p>
            </div>
          </div>
          <span className="text-xs text-slate-400 font-mono">
            {loans.length} Loans Managed
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950 text-slate-400 uppercase text-[10px] tracking-wider border-b border-slate-800">
              <tr>
                <th className="py-3 px-4">Loan ID / Security</th>
                <th className="py-3 px-4">Lender &rarr; Borrower</th>
                <th className="py-3 px-4 text-right">Notional Value</th>
                <th className="py-3 px-4 text-right">Collateral Pledged</th>
                <th className="py-3 px-4 text-right">Coverage %</th>
                <th className="py-3 px-4 text-right">Borrow Fee</th>
                <th className="py-3 px-4 text-center">Status</th>
                <th className="py-3 px-4 text-center">Settlement Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono">
              {loans.map((l) => (
                <tr key={l.loanId} className="hover:bg-slate-800/40 transition">
                  <td className="py-3 px-4 font-sans">
                    <div className="font-bold text-indigo-400 font-mono">{l.loanId}</div>
                    <div className="text-xs text-white font-medium">{l.securityName}</div>
                    <div className="text-[10px] text-slate-500">{l.isin} &bull; {parseFloat(l.quantity).toLocaleString()} units</div>
                  </td>
                  <td className="py-3 px-4 font-sans text-slate-300">
                    <div className="text-white font-medium truncate max-w-[160px]">{l.lenderName}</div>
                    <div className="text-[10px] text-slate-400">&rarr; {l.borrowerName}</div>
                  </td>
                  <td className="py-3 px-4 text-right font-medium text-white">
                    ${parseFloat(l.notionalValueUsd).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                  </td>
                  <td className="py-3 px-4 text-right text-emerald-400 font-medium">
                    ${parseFloat(l.collateralPledgedUsd).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    <div className="text-[10px] text-slate-500 font-sans">{l.collateralType}</div>
                  </td>
                  <td className={`py-3 px-4 text-right font-bold ${
                    parseFloat(l.collateralRatioPercent) < 102.0 ? 'text-rose-400' : 'text-emerald-400'
                  }`}>
                    {l.collateralRatioPercent}%
                  </td>
                  <td className="py-3 px-4 text-right text-white">
                    {l.borrowFeeBps} bps
                    <div className="text-[10px] text-purple-400">+${parseFloat(l.accruedFeeUsd).toLocaleString()}</div>
                  </td>
                  <td className="py-3 px-4 text-center font-sans">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                      l.status === 'ACTIVE' ? 'bg-emerald-950/60 text-emerald-400 border border-emerald-800/50' :
                      l.status === 'RECALLED' ? 'bg-amber-950/60 text-amber-400 border border-amber-800/50' :
                      l.status === 'MARGIN_CALLED' ? 'bg-rose-950/60 text-rose-400 border border-rose-800/50' :
                      l.status === 'TERMINATED_RETURNED' ? 'bg-blue-950/60 text-blue-400 border border-blue-800/50' :
                      'bg-slate-800 text-slate-400'
                    }`}>
                      {l.status}
                    </span>
                    {l.recallDueDate && (
                      <div className="text-[10px] text-amber-300 mt-1">Due: {l.recallDueDate}</div>
                    )}
                  </td>
                  <td className="py-3 px-4 text-center font-sans space-x-1">
                    {l.status === 'ACTIVE' || l.status === 'MARGIN_CALLED' ? (
                      <div className="flex gap-1 justify-center">
                        <button
                          onClick={() => handleRecall(l.loanId)}
                          className="px-2 py-1 text-[10px] bg-amber-950/60 hover:bg-amber-900/60 text-amber-300 border border-amber-800/50 rounded transition"
                        >
                          Recall T+2
                        </button>
                        <button
                          onClick={() => handleReturn(l.loanId)}
                          className="px-2 py-1 text-[10px] bg-blue-950/60 hover:bg-blue-900/60 text-blue-300 border border-blue-800/50 rounded transition"
                        >
                          DvP Return
                        </button>
                      </div>
                    ) : l.status === 'RECALLED' ? (
                      <div className="flex gap-1 justify-center">
                        <button
                          onClick={() => handleReturn(l.loanId)}
                          className="px-2 py-1 text-[10px] bg-blue-950/60 hover:bg-blue-900/60 text-blue-300 border border-blue-800/50 rounded transition"
                        >
                          Settle Return
                        </button>
                        <button
                          onClick={() => handleBuyIn(l.loanId)}
                          className="px-2 py-1 text-[10px] bg-rose-950/60 hover:bg-rose-900/60 text-rose-300 border border-rose-800/50 rounded transition"
                        >
                          Buy-In
                        </button>
                      </div>
                    ) : (
                      <span className="text-slate-600 text-[10px]">Settled</span>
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
