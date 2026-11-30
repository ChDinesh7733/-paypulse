import React, { useState, useEffect } from 'react';
import { 
  Landmark, 
  ShieldCheck, 
  DollarSign, 
  TrendingDown, 
  TrendingUp, 
  Activity, 
  CheckCircle2, 
  AlertTriangle, 
  RefreshCw, 
  ArrowUpRight, 
  Clock, 
  Building2, 
  Scale, 
  FileCheck, 
  Layers, 
  Sparkles,
  Flame,
  PlusCircle,
  HelpCircle
} from 'lucide-react';

export default function TriPartyRepoStudio() {
  const [trades, setTrades] = useState([]);
  const [selectedTradeId, setSelectedTradeId] = useState('REPO-TRD-1001');
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // New Trade Form State
  const [borrower, setBorrower] = useState('Goldman Sachs Prime Brokerage');
  const [lender, setLender] = useState('Fidelity Government Cash MMF');
  const [cashAmount, setCashAmount] = useState(5000000);
  const [repoRate, setRepoRate] = useState(5.25);
  const [termDays, setTermDays] = useState(14);
  const [collateralIsin, setCollateralIsin] = useState('US912828ZG62');

  useEffect(() => {
    fetchTrades();
  }, []);

  const fetchTrades = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/v1/repo/trades');
      if (res.ok) {
        const data = await res.json();
        setTrades(data);
      }
    } catch (err) {
      console.error('Failed to fetch repo trades:', err);
    }
  };

  const selectedTrade = trades.find(t => t.tradeId === selectedTradeId) || trades[0] || {
    tradeId: 'REPO-TRD-1001',
    borrowerParty: 'Citadel Global FX / Primary Dealer',
    lenderParty: 'BlackRock Cash Management MMF',
    cashAmountUsd: 10000000.00,
    repoRatePercent: 5.30,
    termDays: 7,
    repurchasePriceUsd: 10010305.55,
    accruedInterestUsd: 10305.55,
    totalCollateralMarketValueUsd: 10345000.00,
    totalValueAfterHaircutUsd: 10090710.00,
    marginCoverageRatio: 100.91,
    marginDeficitUsd: 0.00,
    status: 'ACTIVE',
    pledgedCollateral: []
  };

  // Book Trade Handler
  const handleBookTrade = async (e) => {
    e.preventDefault();
    setLoading(true);
    setActionMessage(null);
    try {
      const nominal = cashAmount * 1.05; // 105% par nominal
      const res = await fetch('http://localhost:8080/api/v1/repo/trades/book', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          borrowerParty: borrower,
          lenderParty: lender,
          cashAmountUsd: parseFloat(cashAmount),
          repoRatePercent: parseFloat(repoRate),
          termDays: parseInt(termDays),
          collateralList: [
            {
              isin: collateralIsin,
              securityName: collateralIsin.includes('ZG62') ? 'US Treasury 4.25% 10Y' : 'US Treasury Bill 3M',
              securityType: collateralIsin.includes('ZG62') ? 'US_TREASURY_BOND_10Y' : 'US_TREASURY_BILL',
              nominalUnits: nominal,
              marketPrice: 99.00
            }
          ]
        })
      });

      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Booked SIFMA GMRA Repo Trade ${data.tradeId}! Borrowed $${data.cashAmountUsd.toLocaleString()} @ ${data.repoRatePercent}% (Coverage: ${data.marginCoverageRatio}%)`
        });
        setSelectedTradeId(data.tradeId);
        fetchTrades();
      } else {
        const err = await res.json();
        setActionMessage({ type: 'error', text: err.message || 'Failed to book repo trade' });
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Bond Price Shock Handler (-3.5% drop on 10Y UST)
  const handlePriceShock = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/repo/collateral/shock', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          isin: 'US912828ZG62',
          priceDropPercent: 3.5
        })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'warning',
          text: `Market Bond Shock Applied: US Treasury 10Y (US912828ZG62) price fell -3.5%! SIFMA GMRA Variation Margin Call triggered on undercollateralized trades.`
        });
        fetchTrades();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Pledge Collateral Top-Up
  const handlePledgeTopUp = async () => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/repo/trades/${selectedTrade.tradeId}/top-up`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          isin: 'US912797HC12',
          securityName: 'US Treasury Bill 3M Top-Up',
          securityType: 'US_TREASURY_BILL',
          nominalUnits: 500000.00,
          marketPrice: 99.20
        })
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Pledged +$500k UST Bill Top-Up! CVAH increased to $${data.totalValueAfterHaircutUsd.toLocaleString()} (Coverage: ${data.marginCoverageRatio}%). Margin Call CURED.`
        });
        fetchTrades();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Execute DvP Maturity Settlement
  const handleSettleMaturity = async () => {
    setLoading(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/repo/trades/${selectedTrade.tradeId}/settle`, {
        method: 'POST'
      });
      if (res.ok) {
        const data = await res.json();
        setActionMessage({
          type: 'success',
          text: `Atomic Delivery-versus-Payment (DvP) Settlement Finalized! Repurchased cash ($${data.repurchasePriceUsd.toLocaleString()}) paid; collateral title returned.`
        });
        fetchTrades();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Reset Demo
  const handleReset = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/repo/reset', { method: 'POST' });
      if (res.ok) {
        setActionMessage({ type: 'info', text: 'Reset Tri-Party Repo engine to baseline state ($35M funding, 2 GMRA trades).' });
        setSelectedTradeId('REPO-TRD-1001');
        fetchTrades();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'ACTIVE':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30"><CheckCircle2 className="w-3.5 h-3.5" /> Adequately Collateralized</span>;
      case 'MARGIN_CALL':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 animate-pulse"><AlertTriangle className="w-3.5 h-3.5" /> GMRA Variation Margin Call</span>;
      case 'MATURED_SETTLED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-cyan-500/10 text-cyan-400 border border-cyan-500/30"><ShieldCheck className="w-3.5 h-3.5" /> Matured & DvP Settled</span>;
      default:
        return <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-slate-800 text-slate-300">{status}</span>;
    }
  };

  // System-wide Aggregates
  const totalFunding = trades.reduce((acc, t) => acc + (t.status !== 'MATURED_SETTLED' ? parseFloat(t.cashAmountUsd) : 0), 0);
  const totalCollateralVal = trades.reduce((acc, t) => acc + (t.status !== 'MATURED_SETTLED' ? parseFloat(t.totalCollateralMarketValueUsd) : 0), 0);
  const totalCvah = trades.reduce((acc, t) => acc + (t.status !== 'MATURED_SETTLED' ? parseFloat(t.totalValueAfterHaircutUsd) : 0), 0);
  const totalDeficit = trades.reduce((acc, t) => acc + parseFloat(t.marginDeficitUsd || 0), 0);

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 mb-8 text-slate-100 shadow-2xl relative overflow-hidden">
      {/* Top Accent Gradient */}
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-blue-500 via-indigo-500 to-emerald-500" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-blue-500/10 border border-blue-500/20 rounded-xl text-blue-400">
              <Landmark className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Institutional Tri-Party Repurchase Agreement (Repo) Desk</h2>
                <span className="px-2.5 py-0.5 rounded text-[10px] font-mono font-bold uppercase bg-gradient-to-r from-blue-500 to-indigo-500 text-white tracking-wider">SIFMA GMRA</span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300 border border-slate-700">Atomic DvP</span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                BNY Mellon / Clearstream tri-party custodial architecture with Basel III HQLA haircuts, daily mark-to-market margin calls & ACT/360 interest accrual
              </p>
            </div>
          </div>
        </div>

        {/* Global Toolbar */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            onClick={handlePriceShock}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 hover:bg-rose-500/20 transition-colors"
          >
            <TrendingDown className="w-3.5 h-3.5" /> Shock 10Y UST (-3.5%)
          </button>
          <button
            onClick={handlePledgeTopUp}
            disabled={loading || selectedTrade.status === 'MATURED_SETTLED'}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 hover:bg-emerald-500/20 transition-colors"
          >
            <PlusCircle className="w-3.5 h-3.5" /> Pledge +$500k UST Top-Up
          </button>
          <button
            onClick={handleSettleMaturity}
            disabled={loading || selectedTrade.status === 'MATURED_SETTLED'}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-bold bg-indigo-600 hover:bg-indigo-500 text-white shadow-lg shadow-indigo-600/20 transition-all"
          >
            <ShieldCheck className="w-3.5 h-3.5" /> Settle Trade via DvP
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
          actionMessage.type === 'warning' ? 'bg-rose-500/10 border-rose-500/30 text-rose-300' :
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

      {/* Tri-Party Custodial KPI Ribbon */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3 mt-6">
        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Active Repo Funding</span>
            <DollarSign className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            ${(totalFunding / 1_000_000).toFixed(2)}M
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Cash Borrowed Principal</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Pledged Collateral (CMV)</span>
            <Layers className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-slate-200 mt-1 font-mono">
            ${(totalCollateralVal / 1_000_000).toFixed(2)}M
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Gross Market Value</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Collateral Post-Haircut (CVAH)</span>
            <Scale className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-emerald-400 mt-1 font-mono">
            ${(totalCvah / 1_000_000).toFixed(2)}M
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Eligible Borrowing Base</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Systemic Coverage</span>
            <ShieldCheck className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className={`text-lg font-bold mt-1 font-mono ${totalDeficit > 0 ? 'text-rose-400' : 'text-emerald-400'}`}>
            {totalFunding > 0 ? ((totalCvah / totalFunding) * 100).toFixed(2) : 100.00}%
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Required &gt; 100.00%</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Margin Deficit</span>
            <Flame className="w-3.5 h-3.5 text-rose-500" />
          </div>
          <div className={`text-lg font-bold mt-1 font-mono ${totalDeficit > 0 ? 'text-rose-400' : 'text-slate-400'}`}>
            ${totalDeficit.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Variation Margin Required</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Clearing Finality</span>
            <FileCheck className="w-3.5 h-3.5 text-indigo-400" />
          </div>
          <div className="text-lg font-bold text-indigo-400 mt-1 font-mono">
            DvP Atomic
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Simultaneous Title Transfer</div>
        </div>
      </div>

      {/* Trade Selector Pills */}
      <div className="mt-6 flex flex-wrap items-center gap-2">
        <span className="text-xs font-semibold text-slate-400 mr-2">GMRA Repo Trade:</span>
        {trades.map(t => (
          <button
            key={t.tradeId}
            onClick={() => setSelectedTradeId(t.tradeId)}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-all flex items-center gap-2 ${
              t.tradeId === selectedTrade.tradeId
                ? 'bg-slate-800 border-blue-500 text-white shadow-md shadow-blue-500/10'
                : 'bg-slate-900/60 border-slate-800 text-slate-400 hover:border-slate-700 hover:text-slate-200'
            }`}
          >
            <Landmark className="w-3.5 h-3.5" />
            <span>{t.tradeId}</span>
            <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-950 text-slate-400 border border-slate-800">
              ${(parseFloat(t.cashAmountUsd) / 1_000_000).toFixed(1)}M @ {t.repoRatePercent}%
            </span>
          </button>
        ))}
      </div>

      {/* Selected Trade Detail Card */}
      <div className="mt-4 bg-slate-950/70 border border-slate-800 rounded-xl p-5">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3 pb-4 border-b border-slate-800/80">
          <div>
            <div className="flex items-center gap-2">
              <span className="text-sm font-bold text-white font-mono">{selectedTrade.tradeId}</span>
              <span className="text-xs text-slate-400">• {selectedTrade.borrowerParty} (Borrower) ↔ {selectedTrade.lenderParty} (Lender)</span>
            </div>
            <div className="text-xs text-slate-500 mt-1 font-mono">
              Principal: ${parseFloat(selectedTrade.cashAmountUsd).toLocaleString()} USD | Repo Rate: {selectedTrade.repoRatePercent}% (ACT/360) | Term: {selectedTrade.termDays} Days | Repurchase Price: ${parseFloat(selectedTrade.repurchasePriceUsd).toLocaleString()} (Interest: ${parseFloat(selectedTrade.accruedInterestUsd).toLocaleString()})
            </div>
          </div>
          <div>{getStatusBadge(selectedTrade.status)}</div>
        </div>

        {/* Collateral Basket Table */}
        <div className="mt-4">
          <h4 className="text-xs font-semibold text-slate-300 uppercase tracking-wider mb-2 flex items-center gap-1.5">
            <Layers className="w-3.5 h-3.5 text-blue-400" /> Pledged Collateral Basket & Haircut Matrix
          </h4>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs font-mono">
              <thead>
                <tr className="border-b border-slate-800 text-[10px] text-slate-400 uppercase">
                  <th className="pb-2">ISIN / Security</th>
                  <th className="pb-2">HQLA Asset Class</th>
                  <th className="pb-2">Par Nominal</th>
                  <th className="pb-2">Clean Price</th>
                  <th className="pb-2">Haircut %</th>
                  <th className="pb-2">Market Value (CMV)</th>
                  <th className="pb-2 text-right">Value After Haircut (CVAH)</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50 text-[11px]">
                {selectedTrade.pledgedCollateral && selectedTrade.pledgedCollateral.map((item, idx) => (
                  <tr key={idx} className="hover:bg-slate-900/40">
                    <td className="py-2.5">
                      <div className="font-bold text-white">{item.securityName}</div>
                      <div className="text-[10px] text-slate-500">{item.isin}</div>
                    </td>
                    <td className="py-2.5 text-slate-300">
                      <span className="px-2 py-0.5 rounded bg-slate-900 border border-slate-800 text-[10px] text-indigo-300">
                        {item.securityType}
                      </span>
                    </td>
                    <td className="py-2.5 text-slate-300">
                      ${parseFloat(item.nominalUnits).toLocaleString()}
                    </td>
                    <td className="py-2.5 text-white font-bold">
                      ${parseFloat(item.marketPrice).toFixed(2)}
                    </td>
                    <td className="py-2.5 text-amber-400 font-bold">
                      {item.haircutPercent}%
                    </td>
                    <td className="py-2.5 text-slate-300">
                      ${parseFloat(item.marketValueUsd).toLocaleString()}
                    </td>
                    <td className="py-2.5 text-right font-bold text-emerald-400">
                      ${parseFloat(item.collateralValueAfterHaircutUsd).toLocaleString()}
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr className="border-t border-slate-800 font-bold text-xs bg-slate-900/40">
                  <td colSpan="5" className="py-3 text-slate-400">Total Collateral Basket Coverage:</td>
                  <td className="py-3 text-white">${parseFloat(selectedTrade.totalCollateralMarketValueUsd || 0).toLocaleString()}</td>
                  <td className="py-3 text-right text-emerald-400 font-mono text-sm">${parseFloat(selectedTrade.totalValueAfterHaircutUsd || 0).toLocaleString()}</td>
                </tr>
              </tfoot>
            </table>
          </div>
        </div>
      </div>

      {/* Book New Repo Form + GMRA Rules */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 mt-6">
        {/* Form: Book Repo Trade (6 cols) */}
        <div className="lg:col-span-6 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <PlusCircle className="w-4 h-4 text-blue-400" />
              Book New SIFMA GMRA Repo Trade
            </h3>
            <span className="text-[11px] font-mono text-slate-400">Tri-Party Custody</span>
          </div>

          <form onSubmit={handleBookTrade} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Borrower Party (Cash In)</label>
                <input
                  type="text"
                  value={borrower}
                  onChange={(e) => setBorrower(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-blue-500"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Lender Party (Cash Out)</label>
                <input
                  type="text"
                  value={lender}
                  onChange={(e) => setLender(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-blue-500"
                />
              </div>
            </div>

            <div className="grid grid-cols-3 gap-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Principal (USD)</label>
                <input
                  type="number"
                  min="100000"
                  step="500000"
                  value={cashAmount}
                  onChange={(e) => setCashAmount(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-blue-500"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Repo Rate (%)</label>
                <input
                  type="number"
                  min="0.10"
                  step="0.05"
                  value={repoRate}
                  onChange={(e) => setRepoRate(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-blue-500"
                />
              </div>

              <div>
                <label className="block text-[11px] font-medium text-slate-400 mb-1">Term (Days)</label>
                <input
                  type="number"
                  min="1"
                  max="360"
                  value={termDays}
                  onChange={(e) => setTermDays(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-blue-500"
                />
              </div>
            </div>

            <div>
              <label className="block text-[11px] font-medium text-slate-400 mb-1">Primary Collateral Asset</label>
              <select
                value={collateralIsin}
                onChange={(e) => setCollateralIsin(e.target.value)}
                className="w-full bg-slate-900 border border-slate-700 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-blue-500"
              >
                <option value="US912828ZG62">US Treasury 4.25% 10Y (3.0% Haircut / Level 1 HQLA)</option>
                <option value="US912797HC12">US Treasury Bill 3M (2.0% Haircut / Level 1 HQLA)</option>
                <option value="DE0001102580">German Bund 2.60% 10Y (2.5% Haircut / Level 1 HQLA)</option>
              </select>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="w-full py-2.5 rounded-lg text-xs font-bold text-white bg-blue-600 hover:bg-blue-500 shadow-lg shadow-blue-600/20 transition-all"
            >
              Book SIFMA GMRA Repo & Lock Tri-Party Collateral
            </button>
          </form>
        </div>

        {/* Regulatory GMRA & Tri-Party Architecture Info (6 cols) */}
        <div className="lg:col-span-6 bg-slate-950/60 border border-slate-800 rounded-xl p-5 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-3">
              <h3 className="text-sm font-bold text-white flex items-center gap-2">
                <Scale className="w-4 h-4 text-emerald-400" />
                SIFMA GMRA & Basel III Regulatory Invariants
              </h3>
              <span className="text-[10px] font-mono text-slate-500">Legal Custody SOP</span>
            </div>

            <div className="space-y-3 text-xs text-slate-300">
              <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800">
                <span className="font-semibold text-white block mb-1">1. ACT/360 Money Market Interest Accrual</span>
                <p className="text-[11px] text-slate-400">
                  Standard US Dollar and European money market repo interest accrues based on exact days divided by 360:
                  <code className="block mt-1 font-mono text-cyan-400">Repurchase_Price = Cash * (1 + Repo_Rate * (Term_Days / 360))</code>
                </p>
              </div>

              <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800">
                <span className="font-semibold text-white block mb-1">2. Basel III Collateral Haircut Hierarchy</span>
                <p className="text-[11px] text-slate-400">
                  Collateral Value After Haircut (CVAH) discounts nominal bonds based on liquidity risk:
                  US Treasury Bills (2.0%), 10Y Treasuries (3.0%), Bunds (2.5%), Investment Grade (6.0%).
                </p>
              </div>

              <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800">
                <span className="font-semibold text-white block mb-1">3. Automated DvP Delivery-versus-Payment</span>
                <p className="text-[11px] text-slate-400">
                  Zero counterparty settlement risk: Borrowed cash is only released when securities are locked in tri-party escrow. At maturity, cash repayment instantly frees collateral title.
                </p>
              </div>
            </div>
          </div>

          <div className="mt-4 pt-3 border-t border-slate-800/80 flex items-center justify-between text-[11px] text-slate-500 font-mono">
            <span>BNY Mellon / Clearstream Tri-Party Protocol</span>
            <span className="text-emerald-400 font-bold">• 100% DvP Finality Active</span>
          </div>
        </div>
      </div>
    </div>
  );
}
