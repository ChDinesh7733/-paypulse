import React, { useState, useEffect } from 'react';
import {
  Activity,
  AlertTriangle,
  ArrowDown,
  ArrowRight,
  ArrowUp,
  BarChart3,
  CheckCircle2,
  Cpu,
  Flame,
  Layers,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  TrendingDown,
  TrendingUp,
  Zap,
  Radio,
  Sliders,
  XCircle
} from 'lucide-react';

const API_BASE = '/api/v1/microstructure';

const DEFAULT_METRICS = {
  symbol: 'USD/INR',
  currentPrice: 83.45,
  vpin: 0.224,
  kylesLambda: 0.0042,
  orderFlowImbalance: 3400.0,
  toxicityRegime: 'NOMINAL_LIQUID',
  bidAskSpreadBps: 1.2,
  marketDepthUsd: 50000000.0,
  activeRollingBucketsCount: 20,
  timestampEpochMs: Date.now()
};

const DEFAULT_BUCKETS = Array.from({ length: 20 }, (_, i) => {
  const buyVol = 4800 + (i % 5) * 120;
  const sellVol = 10000 - buyVol;
  const imbalance = Math.abs(buyVol - sellVol);
  return {
    bucketIndex: 100 + i,
    symbol: 'USD/INR',
    timestampEpochMs: Date.now() - (20 - i) * 15000,
    totalVolume: 10000,
    buyVolume: buyVol,
    sellVolume: sellVol,
    orderImbalance: imbalance,
    imbalanceRatio: Math.round((imbalance / 10000) * 1000) / 1000,
    vwapPrice: 83.44 + (i * 0.002)
  };
});

const DEFAULT_ALERTS = [
  {
    alertId: 'HFT-ALERT-8B291A',
    symbol: 'USD/INR',
    patternType: 'QUOTE_STUFFING',
    culpritDeskId: 'DESK-ALGO-APEX-88',
    confidenceScore: 0.98,
    cancellationRatePercent: 99.4,
    burstRateMsgsPerSec: 620,
    mitigationActionTaken: 'MATCHING_ENGINE_RATE_LIMITED_AND_DESK_QUARANTINED',
    timestampEpochMs: Date.now() - 3600000 * 2
  },
  {
    alertId: 'HFT-ALERT-1F440C',
    symbol: 'EUR/USD',
    patternType: 'SPOOFING_LAYERING',
    culpritDeskId: 'DESK-QUANT-SHADOW-12',
    confidenceScore: 0.95,
    cancellationRatePercent: 97.8,
    burstRateMsgsPerSec: 140,
    mitigationActionTaken: 'NON_BONA_FIDE_DEPTH_STRIPPED_SPREAD_WIDENED_15BPS',
    timestampEpochMs: Date.now() - 3600000 * 5
  }
];

export default function HftMicrostructureStudio() {
  const [selectedSymbol, setSelectedSymbol] = useState('USD/INR');
  const [metrics, setMetrics] = useState(DEFAULT_METRICS);
  const [buckets, setBuckets] = useState(DEFAULT_BUCKETS);
  const [alerts, setAlerts] = useState(DEFAULT_ALERTS);
  const [stats, setStats] = useState({
    totalTicksProcessed: 890,
    totalBucketsFormed: 60,
    currentVpin: 0.224,
    currentKylesLambda: 0.0042,
    activeAlertsCount: 2,
    toxicFlowMitigatedUsd: 1750000,
    averageSpreadBps: 1.2,
    activeRegime: 'NOMINAL_LIQUID'
  });

  const [activeTab, setActiveTab] = useState('workbench'); // 'workbench' | 'buckets' | 'alerts'
  const [isSimulating, setIsSimulating] = useState(false);

  useEffect(() => {
    fetchData();
  }, [selectedSymbol]);

  const fetchData = async () => {
    try {
      const [metricsRes, bucketsRes, alertsRes, statsRes] = await Promise.all([
        fetch(`${API_BASE}/metrics/${encodeURIComponent(selectedSymbol)}`).catch(() => null),
        fetch(`${API_BASE}/buckets/${encodeURIComponent(selectedSymbol)}`).catch(() => null),
        fetch(`${API_BASE}/alerts`).catch(() => null),
        fetch(`${API_BASE}/stats`).catch(() => null)
      ]);

      if (metricsRes && metricsRes.ok) {
        const data = await metricsRes.json();
        setMetrics(data);
      }
      if (bucketsRes && bucketsRes.ok) {
        const data = await bucketsRes.json();
        if (data && data.length > 0) setBuckets(data);
      }
      if (alertsRes && alertsRes.ok) {
        const data = await alertsRes.json();
        if (data && data.length > 0) setAlerts(data);
      }
      if (statsRes && statsRes.ok) {
        const data = await statsRes.json();
        setStats(data);
      }
    } catch (err) {
      console.warn('Backend offline, using fallback state:', err);
    }
  };

  const handleSimulateBalancedFlow = async () => {
    setIsSimulating(true);
    try {
      for (let i = 0; i < 4; i++) {
        await fetch(`${API_BASE}/tick`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            symbol: selectedSymbol,
            price: metrics.currentPrice,
            volume: 5000.0,
            side: i % 2 === 0 ? 'BUY' : 'SELL'
          })
        }).catch(() => null);
      }
      fetchData();
    } finally {
      setIsSimulating(false);
    }
  };

  const handleSimulateToxicSweep = async () => {
    setIsSimulating(true);
    try {
      const res = await fetch(`${API_BASE}/simulate-toxic-sweep`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          symbol: selectedSymbol,
          side: 'BUY'
        })
      });
      if (res && res.ok) {
        const updated = await res.json();
        setMetrics(updated);
      }
      fetchData();
    } catch (e) {
      // Local fallback
      setMetrics(prev => ({
        ...prev,
        vpin: 0.684,
        toxicityRegime: 'SEVERE_TOXICITY_ALERT',
        bidAskSpreadBps: 12.5,
        marketDepthUsd: 8000000.0
      }));
    } finally {
      setIsSimulating(false);
    }
  };

  const handleSimulatePredatory = async (patternType) => {
    setIsSimulating(true);
    try {
      const res = await fetch(`${API_BASE}/simulate-predatory`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          symbol: selectedSymbol,
          patternType: patternType,
          culpritDeskId: patternType === 'QUOTE_STUFFING' ? 'DESK-ALGO-APEX-88' : 'DESK-QUANT-SHADOW-12'
        })
      });
      if (res && res.ok) {
        const newAlert = await res.json();
        setAlerts(prev => [newAlert, ...prev]);
      }
      fetchData();
    } catch (e) {
      // Local fallback
      const newAlert = {
        alertId: 'HFT-ALERT-' + Math.random().toString(36).substring(2, 8).toUpperCase(),
        symbol: selectedSymbol,
        patternType: patternType,
        culpritDeskId: 'DESK-ALGO-APEX-88',
        confidenceScore: 0.98,
        cancellationRatePercent: 99.4,
        burstRateMsgsPerSec: 620,
        mitigationActionTaken: 'MATCHING_ENGINE_RATE_LIMITED_AND_DESK_QUARANTINED',
        timestampEpochMs: Date.now()
      };
      setAlerts(prev => [newAlert, ...prev]);
    } finally {
      setIsSimulating(false);
    }
  };

  const handleReset = async () => {
    try {
      await fetch(`${API_BASE}/reset`, { method: 'POST' });
    } catch (e) {
      // ignore
    }
    fetchData();
  };

  const getRegimeColor = (regime) => {
    switch (regime) {
      case 'NOMINAL_LIQUID':
        return 'text-emerald-400 bg-emerald-500/10 border-emerald-500/30';
      case 'MODERATE_TOXICITY':
        return 'text-amber-400 bg-amber-500/10 border-amber-500/30';
      case 'SEVERE_TOXICITY_ALERT':
        return 'text-orange-400 bg-orange-500/10 border-orange-500/30';
      case 'FLASH_CRASH_RISK':
        return 'text-rose-400 bg-rose-500/10 border-rose-500/30';
      default:
        return 'text-slate-400 bg-slate-800 border-slate-700';
    }
  };

  const getVpinProgressColor = (vpin) => {
    if (vpin <= 0.30) return 'bg-emerald-500';
    if (vpin <= 0.50) return 'bg-amber-500';
    if (vpin <= 0.70) return 'bg-orange-500';
    return 'bg-rose-500 animate-pulse';
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-slate-900 via-rose-950/40 to-slate-900 border border-slate-800 p-6 shadow-xl">
        <div className="absolute top-0 right-0 -mr-16 -mt-16 w-64 h-64 rounded-full bg-rose-500/10 blur-3xl pointer-events-none" />
        <div className="absolute bottom-0 left-1/3 -mb-16 w-64 h-64 rounded-full bg-amber-500/10 blur-3xl pointer-events-none" />

        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-rose-500/20 border border-rose-500/30 text-rose-300 text-xs font-medium mb-3">
              <Zap className="w-3.5 h-3.5 text-rose-400" />
              <span>VPIN Toxicity & Kyle's Lambda Microstructure Engine</span>
              <span className="w-1.5 h-1.5 rounded-full bg-rose-400 animate-pulse" />
            </div>
            <h2 className="text-2xl font-bold text-white tracking-tight flex items-center gap-3">
              HFT Market Microstructure & Order Flow Toxicity Engine
            </h2>
            <p className="text-slate-400 text-sm mt-1 max-w-3xl">
              High-frequency adverse selection defense based on the <strong>Easley-López de Prado-O'Hara VPIN</strong>,
              <strong>Kyle's $\lambda$ price impact regression</strong>, and real-time predatory algorithmic sniffer
              protecting market makers against quote stuffing, spoofing, and flash crash dislocations.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <select
              value={selectedSymbol}
              onChange={(e) => setSelectedSymbol(e.target.value)}
              className="bg-slate-900 border border-slate-700 rounded-xl px-3 py-2 text-xs text-white font-mono focus:outline-none focus:border-rose-500"
            >
              <option value="USD/INR">USD/INR (FX Spot)</option>
              <option value="EUR/USD">EUR/USD (Major FX)</option>
              <option value="SPY">SPY (S&P 500 ETF)</option>
            </select>

            <button
              onClick={handleReset}
              className="px-3.5 py-2 rounded-xl bg-slate-800/80 hover:bg-slate-700/80 border border-slate-700 text-slate-300 text-xs font-medium flex items-center gap-2 transition-all shadow-sm"
              title="Reset to default baseline microstructure state"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Reset State
            </button>
          </div>
        </div>
      </div>

      {/* KPI Ribbon */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* VPIN Gauge */}
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4 shadow-sm relative overflow-hidden">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">VPIN Toxicity</span>
            <div className="p-2 rounded-lg bg-rose-500/10 border border-rose-500/20 text-rose-400">
              <Activity className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-white">
              {(metrics.vpin * 100).toFixed(2)}%
            </span>
            <span className={`text-[10px] font-mono px-2 py-0.5 rounded border ${getRegimeColor(metrics.toxicityRegime)}`}>
              {metrics.toxicityRegime}
            </span>
          </div>
          <div className="mt-2 w-full bg-slate-800 rounded-full h-1.5 overflow-hidden">
            <div
              className={`h-full ${getVpinProgressColor(metrics.vpin)} transition-all duration-500`}
              style={{ width: `${Math.min(100, metrics.vpin * 100)}%` }}
            />
          </div>
          <div className="mt-2 text-[11px] text-slate-400 flex items-center justify-between">
            <span>Threshold: &gt; 50% Alert</span>
            <span>{metrics.activeRollingBucketsCount} Buckets Rolling</span>
          </div>
        </div>

        {/* Kyle's Lambda (λ) */}
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4 shadow-sm relative overflow-hidden">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Kyle's Lambda (λ)</span>
            <div className="p-2 rounded-lg bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
              <TrendingUp className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-indigo-300">
              ${(metrics.kylesLambda * 1000).toFixed(3)}
            </span>
            <span className="text-xs text-slate-400">/ 10k shares</span>
          </div>
          <div className="mt-2 text-[11px] text-slate-400 flex items-center gap-1">
            <Cpu className="w-3 h-3 text-indigo-400" />
            <span>Cov(ΔP, Q) / Var(Q) Price Impact</span>
          </div>
        </div>

        {/* Dynamic MM Spread */}
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4 shadow-sm relative overflow-hidden">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">MM Defensive Spread</span>
            <div className="p-2 rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-400">
              <Sliders className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-amber-300">
              {metrics.bidAskSpreadBps.toFixed(1)} bps
            </span>
            <span className="text-xs text-slate-400">
              ({metrics.marketDepthUsd ? (metrics.marketDepthUsd / 1000000).toFixed(0) : '50'}M Depth)
            </span>
          </div>
          <div className="mt-2 text-[11px] text-emerald-400 flex items-center gap-1">
            <ShieldCheck className="w-3 h-3" />
            <span>Adverse Selection Defense Active</span>
          </div>
        </div>

        {/* Predatory Sniffer Alerts */}
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-4 shadow-sm relative overflow-hidden">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-slate-400 uppercase tracking-wider">Predatory HFT Alerts</span>
            <div className="p-2 rounded-lg bg-rose-500/10 border border-rose-500/20 text-rose-400">
              <ShieldAlert className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold font-mono text-rose-400">
              {alerts.length}
            </span>
            <span className="text-xs text-slate-400">interceptions</span>
          </div>
          <div className="mt-2 text-[11px] text-slate-400 flex items-center gap-1">
            <Radio className="w-3 h-3 text-rose-400 animate-pulse" />
            <span>Quarantine & Rate Limiter Armed</span>
          </div>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex border-b border-slate-800 space-x-4">
        <button
          onClick={() => setActiveTab('workbench')}
          className={`pb-3 text-sm font-medium flex items-center gap-2 border-b-2 transition-all ${
            activeTab === 'workbench'
              ? 'border-rose-500 text-rose-400'
              : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <Cpu className="w-4 h-4" />
          <span>Microstructure Workbench & Attack Lab</span>
        </button>

        <button
          onClick={() => setActiveTab('buckets')}
          className={`pb-3 text-sm font-medium flex items-center gap-2 border-b-2 transition-all ${
            activeTab === 'buckets'
              ? 'border-rose-500 text-rose-400'
              : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <BarChart3 className="w-4 h-4" />
          <span>Volume-Synchronized Buckets ({buckets.length})</span>
        </button>

        <button
          onClick={() => setActiveTab('alerts')}
          className={`pb-3 text-sm font-medium flex items-center gap-2 border-b-2 transition-all ${
            activeTab === 'alerts'
              ? 'border-rose-500 text-rose-400'
              : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <ShieldAlert className="w-4 h-4" />
          <span>Predatory Algorithmic Alerts ({alerts.length})</span>
        </button>
      </div>

      {/* TAB 1: Workbench */}
      {activeTab === 'workbench' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Column: Interactive Flow Ingestion & Attack Lab */}
          <div className="lg:col-span-5 space-y-4">
            <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-5 shadow-sm space-y-4">
              <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                <Flame className="w-4 h-4 text-rose-400" />
                Live Order Flow Injection & Stress Testing
              </h3>
              <p className="text-xs text-slate-400">
                Trigger synthetic market scenarios to evaluate the real-time VPIN response,
                Kyle's lambda sensitivity, and defensive market maker spread adjustments:
              </p>

              <div className="space-y-2.5 pt-1">
                {/* 1. Balanced Flow */}
                <button
                  onClick={handleSimulateBalancedFlow}
                  disabled={isSimulating}
                  className="w-full p-3 rounded-lg bg-emerald-950/40 hover:bg-emerald-900/40 border border-emerald-800/40 text-emerald-300 text-xs font-medium flex items-center justify-between transition-all"
                >
                  <div className="text-left">
                    <div className="font-semibold flex items-center gap-2">
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                      Balanced Institutional Flow
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5">
                      Injects 50/50 buy-sell volume; maintains VPIN &lt; 0.25 and tight 1.2 bps spread.
                    </div>
                  </div>
                  <ArrowRight className="w-4 h-4 text-emerald-400 flex-shrink-0" />
                </button>

                {/* 2. Informed Toxic Sweep */}
                <button
                  onClick={handleSimulateToxicSweep}
                  disabled={isSimulating}
                  className="w-full p-3 rounded-lg bg-rose-950/40 hover:bg-rose-900/40 border border-rose-800/40 text-rose-300 text-xs font-medium flex items-center justify-between transition-all"
                >
                  <div className="text-left">
                    <div className="font-semibold flex items-center gap-2">
                      <Zap className="w-3.5 h-3.5 text-rose-400" />
                      Informed Toxic Sweep (Adverse Selection)
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5">
                      Fires 6 consecutive one-sided buckets (95% directional); surges VPIN past 0.55.
                    </div>
                  </div>
                  <ArrowRight className="w-4 h-4 text-rose-400 flex-shrink-0" />
                </button>

                {/* 3. Quote Stuffing */}
                <button
                  onClick={() => handleSimulatePredatory('QUOTE_STUFFING')}
                  disabled={isSimulating}
                  className="w-full p-3 rounded-lg bg-amber-950/40 hover:bg-amber-900/40 border border-amber-800/40 text-amber-300 text-xs font-medium flex items-center justify-between transition-all"
                >
                  <div className="text-left">
                    <div className="font-semibold flex items-center gap-2">
                      <AlertTriangle className="w-3.5 h-3.5 text-amber-400" />
                      Quote Stuffing Burst Attack
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5">
                      Dispatches 620 msgs/sec with 99.4% cancel rate; tests matching engine rate limiter.
                    </div>
                  </div>
                  <ArrowRight className="w-4 h-4 text-amber-400 flex-shrink-0" />
                </button>

                {/* 4. Spoofing & Layering */}
                <button
                  onClick={() => handleSimulatePredatory('SPOOFING_LAYERING')}
                  disabled={isSimulating}
                  className="w-full p-3 rounded-lg bg-purple-950/40 hover:bg-purple-900/40 border border-purple-800/40 text-purple-300 text-xs font-medium flex items-center justify-between transition-all"
                >
                  <div className="text-left">
                    <div className="font-semibold flex items-center gap-2">
                      <Layers className="w-3.5 h-3.5 text-purple-400" />
                      Spoofing & Non-Bona Fide Layering
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5">
                      Submits phantom bids to distort mid-price; triggers automatic quote stripping.
                    </div>
                  </div>
                  <ArrowRight className="w-4 h-4 text-purple-400 flex-shrink-0" />
                </button>
              </div>
            </div>
          </div>

          {/* Right Column: Microstructure Metrics & Defensive Status */}
          <div className="lg:col-span-7 space-y-4">
            <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-5 shadow-sm space-y-4">
              <h3 className="text-sm font-semibold text-white flex items-center justify-between">
                <span className="flex items-center gap-2">
                  <Activity className="w-4 h-4 text-indigo-400" />
                  Real-Time Microstructure Diagnosis: {metrics.symbol}
                </span>
                <span className="text-xs font-mono text-slate-400">
                  Last Price: ${metrics.currentPrice.toFixed(2)}
                </span>
              </h3>

              {/* Formula & Theory Card */}
              <div className="bg-slate-950 p-4 rounded-lg border border-slate-800/80 space-y-2 text-xs font-mono">
                <div className="text-indigo-400 font-semibold text-[11px]">
                  VPIN Mathematical Invariant:
                </div>
                <div className="text-slate-300">
                  VPIN = (∑ |V_τ^B - V_τ^S|) / (N × V) = {metrics.vpin.toFixed(4)}
                </div>
                <div className="text-slate-400 text-[11px] pt-1 border-t border-slate-800/60">
                  • Kyle's λ Price Impact: ${metrics.kylesLambda.toFixed(4)} per 10k shares
                  <br />
                  • Order Flow Imbalance (OFI): {metrics.orderFlowImbalance > 0 ? '+' : ''}{metrics.orderFlowImbalance.toFixed(0)} units
                  <br />
                  • Reg NMS Order Protection: MM spread widened to {metrics.bidAskSpreadBps.toFixed(1)} bps
                </div>
              </div>

              {/* Status Banner */}
              <div
                className={`p-4 rounded-lg border text-xs flex items-center gap-3 ${
                  metrics.toxicityRegime === 'NOMINAL_LIQUID'
                    ? 'bg-emerald-950/20 border-emerald-800/40 text-emerald-300'
                    : metrics.toxicityRegime === 'MODERATE_TOXICITY'
                    ? 'bg-amber-950/20 border-amber-800/40 text-amber-300'
                    : 'bg-rose-950/20 border-rose-800/40 text-rose-300'
                }`}
              >
                {metrics.toxicityRegime === 'NOMINAL_LIQUID' ? (
                  <CheckCircle2 className="w-5 h-5 text-emerald-400 flex-shrink-0" />
                ) : (
                  <AlertTriangle className="w-5 h-5 text-rose-400 flex-shrink-0" />
                )}
                <div>
                  <div className="font-semibold text-sm">
                    Regime: {metrics.toxicityRegime}
                  </div>
                  <div className="text-[11px] opacity-80 mt-0.5">
                    {metrics.toxicityRegime === 'NOMINAL_LIQUID'
                      ? 'Order flow is balanced. Market makers are maintaining tight bid-ask spreads (1.2 bps) and deep liquidity.'
                      : metrics.toxicityRegime === 'MODERATE_TOXICITY'
                      ? 'Directional order flow detected. Spreads widened to 3.8 bps to buffer adverse selection.'
                      : 'Severe toxicity alert! Informed directional sweep detected. Defensive quote withdrawal to 12.5–35.0 bps active.'}
                  </div>
                </div>
              </div>

              {/* Recent Buckets Mini-Visualizer */}
              <div className="space-y-1.5 pt-1">
                <div className="text-xs font-medium text-slate-400 flex items-center justify-between">
                  <span>Recent 10 Volume Buckets (|V_b - V_s| Imbalance)</span>
                  <span className="text-[10px] font-mono text-slate-500">Constant V = 10,000</span>
                </div>
                <div className="grid grid-cols-10 gap-1.5 h-16 bg-slate-950 p-2 rounded-lg border border-slate-800/80 items-end">
                  {buckets.slice(-10).map((b, idx) => {
                    const heightPercent = Math.min(100, Math.max(10, (b.orderImbalance / 10000) * 100));
                    const isToxic = b.orderImbalance > 5000;
                    return (
                      <div key={b.bucketIndex || idx} className="h-full flex flex-col justify-end items-center group relative">
                        <div
                          className={`w-full rounded-t transition-all ${
                            isToxic ? 'bg-rose-500' : 'bg-emerald-500/80'
                          }`}
                          style={{ height: `${heightPercent}%` }}
                        />
                        <span className="text-[9px] font-mono text-slate-500 mt-1">
                          {b.bucketIndex % 100}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: Volume Buckets */}
      {activeTab === 'buckets' && (
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
          <div className="p-4 border-b border-slate-800 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <BarChart3 className="w-4 h-4 text-rose-400" />
              Volume-Synchronized Buckets Ladder ({selectedSymbol})
            </h3>
            <span className="text-xs text-slate-400 font-mono">
              Bucket Size V = 10,000 units | Rolling N = {buckets.length}
            </span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-950 text-slate-400 uppercase tracking-wider text-[10px] font-medium border-b border-slate-800">
                <tr>
                  <th className="px-4 py-3">Bucket #</th>
                  <th className="px-4 py-3">Symbol</th>
                  <th className="px-4 py-3">Total Volume</th>
                  <th className="px-4 py-3">Buy Volume (V_b)</th>
                  <th className="px-4 py-3">Sell Volume (V_s)</th>
                  <th className="px-4 py-3">Imbalance |V_b - V_s|</th>
                  <th className="px-4 py-3">Imbalance %</th>
                  <th className="px-4 py-3">VWAP</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60 font-mono">
                {buckets.map((b) => (
                  <tr key={b.bucketIndex} className="hover:bg-slate-800/40 transition-colors">
                    <td className="px-4 py-3 text-indigo-300 font-semibold">#{b.bucketIndex}</td>
                    <td className="px-4 py-3 text-white font-sans">{b.symbol}</td>
                    <td className="px-4 py-3 text-slate-300">{b.totalVolume.toLocaleString()}</td>
                    <td className="px-4 py-3 text-emerald-400">+{b.buyVolume.toLocaleString()}</td>
                    <td className="px-4 py-3 text-rose-400">-{b.sellVolume.toLocaleString()}</td>
                    <td className="px-4 py-3 font-semibold text-amber-300">
                      {b.orderImbalance.toLocaleString()}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                          b.orderImbalance > 5000
                            ? 'bg-rose-500/20 text-rose-400 border border-rose-500/30'
                            : 'bg-emerald-500/20 text-emerald-400 border border-emerald-500/30'
                        }`}
                      >
                        {(b.imbalanceRatio * 100).toFixed(1)}%
                      </span>
                    </td>
                    <td className="px-4 py-3 text-slate-300">${b.vwapPrice.toFixed(3)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TAB 3: Predatory Alerts Feed */}
      {activeTab === 'alerts' && (
        <div className="bg-slate-900/80 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
          <div className="p-4 border-b border-slate-800 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <ShieldAlert className="w-4 h-4 text-rose-400" />
              Predatory Algorithmic HFT Interceptions & Countermeasures
            </h3>
            <span className="text-xs text-rose-400 flex items-center gap-1 font-mono">
              <Zap className="w-3.5 h-3.5" />
              Real-Time Sniffer Armed
            </span>
          </div>

          <div className="overflow-x-auto">
            {alerts.length === 0 ? (
              <div className="py-12 text-center text-slate-500 text-xs">
                No predatory alerts recorded. Trigger an attack simulation in the Workbench.
              </div>
            ) : (
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-950 text-slate-400 uppercase tracking-wider text-[10px] font-medium border-b border-slate-800">
                  <tr>
                    <th className="px-4 py-3">Alert ID</th>
                    <th className="px-4 py-3">Symbol</th>
                    <th className="px-4 py-3">Pattern Type</th>
                    <th className="px-4 py-3">Culprit Desk ID</th>
                    <th className="px-4 py-3">Cancel Rate %</th>
                    <th className="px-4 py-3">Burst Rate</th>
                    <th className="px-4 py-3">Mitigation Action Taken</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60 font-mono">
                  {alerts.map((a) => (
                    <tr key={a.alertId} className="hover:bg-slate-800/40 transition-colors">
                      <td className="px-4 py-3 text-rose-300 font-semibold">{a.alertId}</td>
                      <td className="px-4 py-3 text-white font-sans">{a.symbol}</td>
                      <td className="px-4 py-3">
                        <span className="px-2 py-0.5 rounded text-[10px] font-semibold bg-rose-500/20 text-rose-400 border border-rose-500/30">
                          {a.patternType}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-slate-300">{a.culpritDeskId}</td>
                      <td className="px-4 py-3 text-amber-400">{a.cancellationRatePercent}%</td>
                      <td className="px-4 py-3 text-slate-300">{a.burstRateMsgsPerSec} msgs/s</td>
                      <td className="px-4 py-3 text-emerald-400 font-sans text-[11px]">
                        {a.mitigationActionTaken}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
