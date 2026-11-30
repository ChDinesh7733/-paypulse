import React, { useState, useEffect } from 'react';
import { 
  ShieldAlert, 
  TrendingUp, 
  TrendingDown, 
  Activity, 
  DollarSign, 
  Zap, 
  Scale, 
  AlertTriangle, 
  CheckCircle2, 
  RefreshCw, 
  Building2, 
  ArrowUpRight, 
  ArrowDownRight,
  Sliders,
  Flame,
  Clock,
  Sparkles
} from 'lucide-react';

export default function MarginTradingStudio() {
  const [accounts, setAccounts] = useState([]);
  const [selectedAccountId, setSelectedAccountId] = useState('ACC-HEDGE-01');
  const [positions, setPositions] = useState([]);
  const [markPrices, setMarkPrices] = useState({
    'EUR/USD': 1.085000,
    'GBP/USD': 1.275000,
    'USD/JPY': 155.200000,
    'USD/INR': 83.500000
  });
  const [insuranceFund, setInsuranceFund] = useState({
    balance: 1000000.00,
    liquidations: []
  });
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // New Position Form State
  const [pair, setPair] = useState('EUR/USD');
  const [side, setSide] = useState('LONG');
  const [leverage, setLeverage] = useState(20);
  const [collateral, setCollateral] = useState(25000);

  // Initial load
  useEffect(() => {
    fetchData();
  }, []);

  const fetchData = async () => {
    try {
      const [accRes, posRes, priceRes, fundRes] = await Promise.all([
        fetch('http://localhost:8080/api/v1/margin/accounts').catch(() => null),
        fetch('http://localhost:8080/api/v1/margin/positions').catch(() => null),
        fetch('http://localhost:8080/api/v1/margin/prices').catch(() => null),
        fetch('http://localhost:8080/api/v1/margin/insurance-fund').catch(() => null)
      ]);

      if (accRes && accRes.ok) {
        const data = await accRes.json();
        setAccounts(data);
      }
      if (posRes && posRes.ok) {
        const data = await posRes.json();
        setPositions(data);
      }
      if (priceRes && priceRes.ok) {
        const data = await priceRes.json();
        setMarkPrices(data);
      }
      if (fundRes && fundRes.ok) {
        const data = await fundRes.json();
        setInsuranceFund({
          balance: data.insuranceFundBalanceUsd,
          liquidations: data.recentLiquidations || []
        });
      }
    } catch (err) {
      console.error('Failed to fetch margin data:', err);
    }
  };

  const selectedAccount = accounts.find(a => a.accountId === selectedAccountId) || accounts[0] || {
    accountId: 'ACC-HEDGE-01',
    accountName: 'Citadel Global FX Alpha',
    cashBalanceUsd: 250000.00,
    unrealizedPnlUsd: 0.00,
    equityUsd: 250000.00,
    totalInitialMarginUsd: 50000.00,
    totalMaintenanceMarginUsd: 25000.00,
    freeMarginUsd: 200000.00,
    marginHealthRatio: 1000.00,
    healthStatus: 'HEALTHY',
    openPositionsCount: 1
  };

  // Open position handler
  const handleOpenPosition = async (e) => {
    e.preventDefault();
    setLoading(true);
    setActionMessage(null);
    try {
      const res = await fetch('http://localhost:8080/api/v1/margin/positions/open', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          accountId: selectedAccountId,
          currencyPair: pair,
          side: side,
          collateralUsd: parseFloat(collateral),
          leverage: parseFloat(leverage)
        })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({ type: 'success', text: `Opened ${side} ${pair} at ${leverage}x leverage (Notional: $${data.notionalUsd.toLocaleString()})` });
        fetchData();
      } else {
        const err = await res.json();
        setActionMessage({ type: 'error', text: err.message || 'Failed to open position' });
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Close position handler
  const handleClosePosition = async (positionId) => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/margin/positions/${positionId}/close`, {
        method: 'POST'
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({ type: 'success', text: `Closed position ${positionId}. Realized PnL: $${parseFloat(data.unrealizedPnlUsd).toLocaleString()}` });
        fetchData();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Apply Price Shock
  const handleApplyShock = async (currencyPair, shockPercent) => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/margin/market/shock', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ currencyPair, shockPercent })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({ type: 'warning', text: `Market Shock Applied: ${currencyPair} shifted ${shockPercent}% to ${data.newMarkPrice}` });
        fetchData();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Trigger Auto-Liquidation Bot
  const handleTriggerLiquidationBot = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/margin/liquidate/evaluate', {
        method: 'POST'
      });
      if (res.ok) {
        const list = await res.json();
        if (list.length === 0) {
          setActionMessage({ type: 'info', text: 'Liquidation Bot Sweep: All accounts within safe margin parameters (0 liquidations).' });
        } else {
          setActionMessage({ 
            type: 'error', 
            text: `Liquidation Bot Executed: Liquidated ${list.length} positions in ${list[0].executionLatencyMs.toFixed(3)}ms! $${list[0].penaltyFeeUsd} fee routed to Insurance Fund.` 
          });
        }
        fetchData();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Deposit Collateral Cure
  const handleDepositCollateral = async (amount = 25000) => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/margin/collateral/deposit?accountId=${selectedAccountId}&amountUsd=${amount}`, {
        method: 'POST'
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({ type: 'success', text: `Deposited $${amount.toLocaleString()} collateral cure. Margin Health restored to ${data.marginHealthRatio}% (${data.healthStatus})` });
        fetchData();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Reset Baseline
  const handleReset = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/margin/reset', { method: 'POST' });
      if (res.ok) {
        setActionMessage({ type: 'success', text: 'Reset Margin Trading Engine to institutional baseline seed state.' });
        fetchData();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Status badge styling
  const getStatusBadge = (status) => {
    switch (status) {
      case 'HEALTHY':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30"><CheckCircle2 className="w-3.5 h-3.5" /> Healthy</span>;
      case 'WARNING':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30"><AlertTriangle className="w-3.5 h-3.5" /> Margin Warning</span>;
      case 'MARGIN_CALL':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-orange-500/10 text-orange-400 border border-orange-500/30 animate-pulse"><Clock className="w-3.5 h-3.5" /> Margin Call (1h Cure)</span>;
      case 'HARD_LIQUIDATION':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 animate-pulse"><Flame className="w-3.5 h-3.5" /> Hard Liquidation Breach</span>;
      default:
        return <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-slate-800 text-slate-300">{status}</span>;
    }
  };

  // Calculated preview for open position
  const currentMarkPrice = markPrices[pair] || 1.0850;
  const estNotional = collateral * leverage;
  const estIM = collateral;
  const estMM = collateral / 2;
  const estBuffer = (1 / leverage) / 2;
  const estLiqPrice = side === 'LONG' 
    ? currentMarkPrice * (1 - estBuffer)
    : currentMarkPrice * (1 + estBuffer);

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 mb-8 text-slate-100 shadow-2xl relative overflow-hidden">
      {/* Decorative top accent */}
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-rose-500 via-amber-500 to-emerald-500" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-rose-500/10 border border-rose-500/20 rounded-xl text-rose-400">
              <Scale className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Institutional FX Margin Trading & Liquidation Engine</h2>
                <span className="px-2.5 py-0.5 rounded text-[10px] font-mono font-bold uppercase bg-gradient-to-r from-rose-500 to-amber-500 text-white tracking-wider">CME SPAN</span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300 border border-slate-700">Sub-10ms Bot</span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                LCH SwapClear & CME SPAN-grade initial/maintenance margin, real-time mark-to-market PnL, automated liquidation bot & negative balance protection
              </p>
            </div>
          </div>
        </div>

        {/* Global Toolbar */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            onClick={() => handleApplyShock('EUR/USD', -3.5)}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 hover:bg-rose-500/20 transition-colors"
          >
            <TrendingDown className="w-3.5 h-3.5" /> Shock EUR/USD (-3.5%)
          </button>
          <button
            onClick={handleTriggerLiquidationBot}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30 hover:bg-amber-500/20 transition-colors shadow-sm shadow-amber-500/10"
          >
            <Zap className="w-3.5 h-3.5" /> Execute Liquidation Bot
          </button>
          <button
            onClick={() => handleDepositCollateral(25000)}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 hover:bg-emerald-500/20 transition-colors"
          >
            <DollarSign className="w-3.5 h-3.5" /> +$25k Collateral Cure
          </button>
          <button
            onClick={handleReset}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-slate-800 text-slate-300 border border-slate-700 hover:bg-slate-700 transition-colors"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Reset
          </button>
        </div>
      </div>

      {/* Action Notification Banner */}
      {actionMessage && (
        <div className={`mt-4 p-3 rounded-lg border text-xs flex items-center justify-between animate-fadeIn ${
          actionMessage.type === 'success' ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300' :
          actionMessage.type === 'warning' ? 'bg-amber-500/10 border-amber-500/30 text-amber-300' :
          actionMessage.type === 'error' ? 'bg-rose-500/10 border-rose-500/30 text-rose-300' :
          'bg-cyan-500/10 border-cyan-500/30 text-cyan-300'
        }`}>
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 shrink-0" />
            <span>{actionMessage.text}</span>
          </div>
          <button onClick={() => setActionMessage(null)} className="text-slate-400 hover:text-white font-bold text-sm ml-2">&times;</button>
        </div>
      )}

      {/* Account Selector Pill Strip */}
      <div className="mt-6 flex flex-wrap items-center gap-2">
        <span className="text-xs font-semibold text-slate-400 mr-2">Institutional Prime Account:</span>
        {accounts.map(acc => (
          <button
            key={acc.accountId}
            onClick={() => setSelectedAccountId(acc.accountId)}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-all flex items-center gap-2 ${
              acc.accountId === selectedAccountId
                ? 'bg-slate-800 border-rose-500 text-white shadow-md shadow-rose-500/10'
                : 'bg-slate-900/60 border-slate-800 text-slate-400 hover:border-slate-700 hover:text-slate-200'
            }`}
          >
            <Building2 className="w-3.5 h-3.5" />
            <span>{acc.accountName}</span>
            <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-950 text-slate-400 border border-slate-800">
              {acc.healthStatus}
            </span>
          </button>
        ))}
      </div>

      {/* Account Margin KPI Ribbon */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3 mt-4">
        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Total Equity</span>
            <DollarSign className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            ${parseFloat(selectedAccount.equityUsd || 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Cash + Unrealized PnL</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Cash Collateral</span>
            <Building2 className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-slate-200 mt-1 font-mono">
            ${parseFloat(selectedAccount.cashBalanceUsd || 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Unencumbered Base Cash</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Unrealized PnL</span>
            <Activity className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className={`text-lg font-bold mt-1 font-mono ${parseFloat(selectedAccount.unrealizedPnlUsd || 0) >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
            {parseFloat(selectedAccount.unrealizedPnlUsd || 0) >= 0 ? '+' : ''}
            ${parseFloat(selectedAccount.unrealizedPnlUsd || 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Mark-to-Market Net</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Used Margin (MM)</span>
            <Scale className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-amber-400 mt-1 font-mono">
            ${parseFloat(selectedAccount.totalMaintenanceMarginUsd || 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Maintenance Threshold</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Margin Health</span>
            <ShieldAlert className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className={`text-lg font-bold mt-1 font-mono ${
            selectedAccount.marginHealthRatio > 150 ? 'text-emerald-400' :
            selectedAccount.marginHealthRatio > 100 ? 'text-amber-400' :
            selectedAccount.marginHealthRatio > 80 ? 'text-orange-400' : 'text-rose-400'
          }`}>
            {parseFloat(selectedAccount.marginHealthRatio || 0).toFixed(1)}%
          </div>
          <div className="mt-1">{getStatusBadge(selectedAccount.healthStatus)}</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Insurance Fund</span>
            <Flame className="w-3.5 h-3.5 text-rose-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            ${parseFloat(insuranceFund.balance || 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Deficit Shield Pool</div>
        </div>
      </div>

      {/* Live Mark Prices Bar */}
      <div className="mt-4 bg-slate-950/50 border border-slate-800 rounded-lg p-2.5 flex flex-wrap items-center justify-between gap-3 text-xs">
        <span className="font-semibold text-slate-400 flex items-center gap-1.5">
          <Activity className="w-3.5 h-3.5 text-cyan-400" /> Institutional Spot Mark Prices:
        </span>
        <div className="flex flex-wrap items-center gap-4 font-mono">
          {Object.entries(markPrices).map(([pairKey, price]) => (
            <div key={pairKey} className="flex items-center gap-1.5">
              <span className="text-slate-400 font-semibold">{pairKey}:</span>
              <span className="text-white font-bold">{parseFloat(price).toFixed(pairKey.includes('JPY') || pairKey.includes('INR') ? 2 : 5)}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Main Grid: Open Order Form + Active Positions */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 mt-6">
        {/* Open Order Form (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Sliders className="w-4 h-4 text-rose-400" />
              Open Leveraged Position
            </h3>
            <span className="text-[11px] font-mono text-slate-400">Pre-Trade SPAN Check</span>
          </div>

          <form onSubmit={handleOpenPosition} className="space-y-4">
            {/* Pair & Side */}
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Currency Pair</label>
                <select
                  value={pair}
                  onChange={(e) => setPair(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-rose-500"
                >
                  <option value="EUR/USD">EUR/USD (Spot: {markPrices['EUR/USD']})</option>
                  <option value="GBP/USD">GBP/USD (Spot: {markPrices['GBP/USD']})</option>
                  <option value="USD/JPY">USD/JPY (Spot: {markPrices['USD/JPY']})</option>
                  <option value="USD/INR">USD/INR (Spot: {markPrices['USD/INR']})</option>
                </select>
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Position Side</label>
                <div className="grid grid-cols-2 gap-1.5 bg-slate-900 p-1 border border-slate-700 rounded-lg">
                  <button
                    type="button"
                    onClick={() => setSide('LONG')}
                    className={`py-1 text-xs font-semibold rounded ${
                      side === 'LONG'
                        ? 'bg-emerald-500 text-white shadow-sm'
                        : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    LONG
                  </button>
                  <button
                    type="button"
                    onClick={() => setSide('SHORT')}
                    className={`py-1 text-xs font-semibold rounded ${
                      side === 'SHORT'
                        ? 'bg-rose-500 text-white shadow-sm'
                        : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    SHORT
                  </button>
                </div>
              </div>
            </div>

            {/* Collateral Input */}
            <div>
              <div className="flex items-center justify-between text-[11px] font-medium text-slate-400 mb-1">
                <span>Collateral Amount (USD)</span>
                <span className="text-slate-500">Free: ${parseFloat(selectedAccount.freeMarginUsd || 0).toLocaleString()}</span>
              </div>
              <input
                type="number"
                min="1000"
                step="1000"
                value={collateral}
                onChange={(e) => setCollateral(e.target.value)}
                className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-rose-500"
              />
            </div>

            {/* Leverage Slider */}
            <div>
              <div className="flex items-center justify-between text-[11px] font-medium text-slate-400 mb-1">
                <span>Leverage Multiplier</span>
                <span className="font-bold text-amber-400 font-mono">{leverage}x</span>
              </div>
              <input
                type="range"
                min="2"
                max="50"
                step="1"
                value={leverage}
                onChange={(e) => setLeverage(parseInt(e.target.value))}
                className="w-full accent-rose-500 cursor-pointer"
              />
              <div className="flex justify-between text-[10px] font-mono text-slate-500 mt-1">
                <button type="button" onClick={() => setLeverage(5)} className="hover:text-white">5x</button>
                <button type="button" onClick={() => setLeverage(10)} className="hover:text-white">10x</button>
                <button type="button" onClick={() => setLeverage(20)} className="hover:text-white">20x</button>
                <button type="button" onClick={() => setLeverage(50)} className="hover:text-white">50x</button>
              </div>
            </div>

            {/* Order Summary Box */}
            <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3 space-y-2 text-[11px] font-mono">
              <div className="flex justify-between">
                <span className="text-slate-400">Notional Exposure:</span>
                <span className="text-white font-bold">${estNotional.toLocaleString()} USD</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Initial Margin (IM):</span>
                <span className="text-slate-300">${estIM.toLocaleString()} USD</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Maintenance Margin (MM):</span>
                <span className="text-amber-400">${estMM.toLocaleString()} USD</span>
              </div>
              <div className="flex justify-between pt-1 border-t border-slate-800">
                <span className="text-slate-400">Est. Liquidation Price:</span>
                <span className="text-rose-400 font-bold">{estLiqPrice.toFixed(pair.includes('JPY') || pair.includes('INR') ? 2 : 5)}</span>
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className={`w-full py-2.5 rounded-lg text-xs font-bold text-white shadow-lg transition-all ${
                side === 'LONG'
                  ? 'bg-emerald-600 hover:bg-emerald-500 shadow-emerald-600/20'
                  : 'bg-rose-600 hover:bg-rose-500 shadow-rose-600/20'
              }`}
            >
              Submit {side} Order ({leverage}x Leverage)
            </button>
          </form>
        </div>

        {/* Active Positions Table (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/60 border border-slate-800 rounded-xl p-5 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
              <h3 className="text-sm font-bold text-white flex items-center gap-2">
                <Activity className="w-4 h-4 text-cyan-400" />
                Active Leveraged Positions ({positions.filter(p => p.status === 'OPEN').length})
              </h3>
              <span className="text-[11px] font-mono text-slate-400">Live Mark-to-Market</span>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b border-slate-800 text-[11px] font-semibold text-slate-400">
                    <th className="pb-2">Pair / Side</th>
                    <th className="pb-2">Notional</th>
                    <th className="pb-2">Entry / Mark</th>
                    <th className="pb-2">Liq Price</th>
                    <th className="pb-2">Unrealized PnL</th>
                    <th className="pb-2 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60 font-mono text-[11px]">
                  {positions.filter(p => p.accountId === selectedAccountId).length === 0 ? (
                    <tr>
                      <td colSpan="6" className="py-6 text-center text-slate-500">
                        No positions open for {selectedAccount.accountName}. Open a leveraged position on the left.
                      </td>
                    </tr>
                  ) : (
                    positions.filter(p => p.accountId === selectedAccountId).map(pos => {
                      const isLong = pos.side === 'LONG';
                      const pnlNum = parseFloat(pos.unrealizedPnlUsd);
                      const isProfit = pnlNum >= 0;
                      const isOpen = pos.status === 'OPEN';

                      return (
                        <tr key={pos.positionId} className={`hover:bg-slate-900/40 transition-colors ${!isOpen ? 'opacity-50' : ''}`}>
                          <td className="py-2.5">
                            <div className="flex items-center gap-1.5">
                              <span className="font-bold text-white">{pos.currencyPair}</span>
                              <span className={`px-1.5 py-0.5 rounded text-[9px] font-bold ${
                                isLong ? 'bg-emerald-500/20 text-emerald-400' : 'bg-rose-500/20 text-rose-400'
                              }`}>
                                {pos.side} {pos.leverage}x
                              </span>
                            </div>
                            <div className="text-[10px] text-slate-500 font-sans">{pos.positionId}</div>
                          </td>
                          <td className="py-2.5 text-slate-300">
                            ${parseFloat(pos.notionalUsd).toLocaleString()}
                          </td>
                          <td className="py-2.5">
                            <div className="text-slate-400">{parseFloat(pos.entryPrice).toFixed(4)}</div>
                            <div className="text-white font-bold">{parseFloat(pos.markPrice).toFixed(4)}</div>
                          </td>
                          <td className="py-2.5 text-rose-400 font-bold">
                            {parseFloat(pos.liquidationPrice).toFixed(4)}
                          </td>
                          <td className="py-2.5">
                            <div className={`font-bold ${isProfit ? 'text-emerald-400' : 'text-rose-400'}`}>
                              {isProfit ? '+' : ''}${pnlNum.toLocaleString()}
                            </div>
                            <div className="text-[9px] text-slate-500">
                              {pos.status}
                            </div>
                          </td>
                          <td className="py-2.5 text-right">
                            {isOpen ? (
                              <button
                                onClick={() => handleClosePosition(pos.positionId)}
                                disabled={loading}
                                className="px-2.5 py-1 rounded bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white text-[10px] font-semibold border border-slate-700 transition-colors"
                              >
                                Close
                              </button>
                            ) : (
                              <span className="text-[10px] text-slate-500">{pos.status}</span>
                            )}
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </div>

          {/* Quick Volatility Testing Bar */}
          <div className="mt-4 pt-3 border-t border-slate-800/80 flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="text-[11px] text-slate-400 flex items-center gap-1">
              <Flame className="w-3.5 h-3.5 text-amber-400" />
              Flash Shocks:
            </span>
            <div className="flex gap-1.5">
              <button
                onClick={() => handleApplyShock('EUR/USD', -2.5)}
                className="px-2 py-1 rounded bg-slate-900 border border-slate-700 text-[10px] text-rose-400 hover:bg-slate-800"
              >
                EUR/USD -2.5%
              </button>
              <button
                onClick={() => handleApplyShock('GBP/USD', -6.0)}
                className="px-2 py-1 rounded bg-slate-900 border border-slate-700 text-[10px] text-rose-400 hover:bg-slate-800"
              >
                GBP/USD -6.0% (Gap Risk)
              </button>
              <button
                onClick={() => handleApplyShock('EUR/USD', 3.0)}
                className="px-2 py-1 rounded bg-slate-900 border border-slate-700 text-[10px] text-emerald-400 hover:bg-slate-800"
              >
                EUR/USD +3.0% (Rally)
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Auto-Liquidation Bot & Insurance Fund Ledger */}
      <div className="mt-6 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
        <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-3">
          <div className="flex items-center gap-2">
            <Flame className="w-4 h-4 text-rose-500" />
            <h3 className="text-sm font-bold text-white">Institutional Auto-Liquidation Audit Trail & Insurance Fund Ledger</h3>
          </div>
          <div className="flex items-center gap-3 text-xs font-mono">
            <span className="text-slate-400">Pool Balance: <strong className="text-white">${parseFloat(insuranceFund.balance || 0).toLocaleString()}</strong></span>
            <span className="text-emerald-400 font-semibold">• Negative Balance Protection Active</span>
          </div>
        </div>

        {insuranceFund.liquidations.length === 0 ? (
          <div className="py-6 text-center text-xs text-slate-500">
            No liquidations recorded. Simulate a flash crash to test the sub-10ms liquidation bot.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs font-mono">
              <thead>
                <tr className="border-b border-slate-800 text-[10px] text-slate-400 uppercase">
                  <th className="pb-2">Liquidation ID</th>
                  <th className="pb-2">Account</th>
                  <th className="pb-2">Position</th>
                  <th className="pb-2">Pair / Side</th>
                  <th className="pb-2">Realized Loss</th>
                  <th className="pb-2">Penalty Fee (0.5%)</th>
                  <th className="pb-2">Latency</th>
                  <th className="pb-2">New Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50 text-[11px]">
                {insuranceFund.liquidations.slice(0, 5).map(liq => (
                  <tr key={liq.liquidationId} className="hover:bg-slate-900/50">
                    <td className="py-2 text-rose-400 font-bold">{liq.liquidationId}</td>
                    <td className="py-2 text-slate-300">{liq.accountId}</td>
                    <td className="py-2 text-slate-400">{liq.positionId}</td>
                    <td className="py-2 text-white">{liq.currencyPair} {liq.side}</td>
                    <td className="py-2 text-rose-400 font-bold">${parseFloat(liq.realizedLossUsd).toLocaleString()}</td>
                    <td className="py-2 text-amber-400 font-bold">+${parseFloat(liq.penaltyFeeUsd).toLocaleString()}</td>
                    <td className="py-2 text-cyan-400 font-bold">{liq.executionLatencyMs.toFixed(3)} ms</td>
                    <td className="py-2">{getStatusBadge(liq.newHealthStatus)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
