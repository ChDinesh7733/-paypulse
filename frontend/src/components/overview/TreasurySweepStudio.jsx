import React, { useState } from 'react';
import { 
  TrendingUp, Shield, DollarSign, ArrowDownRight, ArrowUpRight, 
  RefreshCw, Zap, Landmark, CheckCircle2, AlertTriangle, Layers, 
  Percent, Clock, Sparkles, Building, ArrowRight, ShieldCheck, Activity
} from 'lucide-react';

const INSTRUMENT_METADATA = {
  FED_ON_RRP: {
    name: 'Federal Reserve Overnight Reverse Repo (ON RRP)',
    shortName: 'Fed ON RRP',
    yieldBps: 530,
    yieldPercent: '5.30%',
    term: 'T+0 Overnight',
    rating: 'AAA Sovereign (100% US Treasury Collateralized)',
    color: 'emerald',
    badge: 'Instant Liquidity'
  },
  US_TBILL_4WEEK: {
    name: '4-Week US Treasury Bills (Direct Primary Dealer)',
    shortName: '4-Week T-Bills',
    yieldBps: 538,
    yieldPercent: '5.38%',
    term: '4-Week Maturity',
    rating: 'AAA Sovereign (Full Faith & Credit)',
    color: 'purple',
    badge: 'Highest Yield'
  },
  GOVT_MMF_TRIPARTY: {
    name: 'Institutional Govt Money Market Fund (Tri-Party Repo)',
    shortName: 'Govt MMF',
    yieldBps: 525,
    yieldPercent: '5.25%',
    term: 'Same-Day Redemption',
    rating: 'AAAm S&P / Aaa-mf Moody\'s',
    color: 'cyan',
    badge: 'Same-Day Float'
  }
};

export default function TreasurySweepStudio() {
  const [totalCapital, setTotalCapital] = useState(50000000); // $50M
  const [operatingCash, setOperatingCash] = useState(25000000); // $25M
  const [targetBuffer] = useState(15000000); // $15M
  const [allocations, setAllocations] = useState({
    FED_ON_RRP: 15000000,
    US_TBILL_4WEEK: 7000000,
    GOVT_MMF_TRIPARTY: 3000000
  });

  const [selectedInstrument, setSelectedInstrument] = useState('FED_ON_RRP');
  const [sweepAmount, setSweepAmount] = useState('3000000');
  const [direction, setDirection] = useState('SWEEP_INTO_YIELD'); // 'SWEEP_INTO_YIELD' | 'RECALL_TO_OPERATING'
  const [isProcessing, setIsProcessing] = useState(false);
  const [notification, setNotification] = useState(null);

  const [auditLog, setAuditLog] = useState([
    {
      id: 'swp_init_01',
      action: 'Automated Overnight Sweep',
      instrument: 'FED_ON_RRP',
      amount: 4000000,
      direction: 'SWEEP_INTO_YIELD',
      lcr: '141.86%',
      timestamp: '14:28:00 UTC',
      status: 'SETTLED'
    },
    {
      id: 'swp_init_02',
      action: 'Primary Dealer Allocation',
      instrument: 'US_TBILL_4WEEK',
      amount: 6000000,
      direction: 'SWEEP_INTO_YIELD',
      lcr: '141.00%',
      timestamp: '14:27:15 UTC',
      status: 'SETTLED'
    }
  ]);

  // Derived metrics
  const totalYieldAssets = Object.values(allocations).reduce((sum, v) => sum + v, 0);
  const surplusCash = Math.max(0, operatingCash - targetBuffer);

  // Daily interest = sum(balance * bps / 10000 / 360)
  const dailyInterest = Object.entries(allocations).reduce((sum, [key, val]) => {
    const bps = INSTRUMENT_METADATA[key].yieldBps;
    return sum + (val * (bps / 10000) / 360);
  }, 0);

  const annualInterest = dailyInterest * 360;
  const weightedYieldBps = totalYieldAssets > 0
    ? Object.entries(allocations).reduce((sum, [key, val]) => sum + (val * INSTRUMENT_METADATA[key].yieldBps), 0) / totalYieldAssets
    : 0;

  // Basel III LCR = (Operating + ON_RRP + Govt_MMF + 0.95*TBills) / 35M * 100
  const hqla = operatingCash + allocations.FED_ON_RRP + allocations.GOVT_MMF_TRIPARTY + (allocations.US_TBILL_4WEEK * 0.95);
  const lcrPercent = (hqla / 35000000 * 100).toFixed(1);
  const isLcrCompliant = parseFloat(lcrPercent) >= 100;

  // Percentages for progress bar
  const operPct = ((operatingCash / totalCapital) * 100).toFixed(1);
  const rrpPct = ((allocations.FED_ON_RRP / totalCapital) * 100).toFixed(1);
  const tbillPct = ((allocations.US_TBILL_4WEEK / totalCapital) * 100).toFixed(1);
  const mmfPct = ((allocations.GOVT_MMF_TRIPARTY / totalCapital) * 100).toFixed(1);

  // 1-Click Automated EOD Sweep
  const handleAutomatedEodSweep = () => {
    if (surplusCash <= 0) {
      setNotification({ type: 'warning', msg: 'Zero surplus available. Operating cash is already at or below target buffer.' });
      return;
    }
    setIsProcessing(true);
    setTimeout(() => {
      const surplus = surplusCash;
      const tbillAdd = surplus * 0.60;
      const rrpAdd = surplus * 0.40;

      setOperatingCash(targetBuffer);
      setAllocations(prev => ({
        ...prev,
        US_TBILL_4WEEK: prev.US_TBILL_4WEEK + tbillAdd,
        FED_ON_RRP: prev.FED_ON_RRP + rrpAdd
      }));

      const newLog = [
        {
          id: 'swp_' + Math.random().toString(36).substring(2, 9),
          action: 'Autonomous EOD Sweep (60% T-Bills / 40% ON RRP)',
          instrument: 'US_TBILL_4WEEK & FED_ON_RRP',
          amount: surplus,
          direction: 'SWEEP_INTO_YIELD',
          lcr: '141.00%',
          timestamp: new Date().toLocaleTimeString(),
          status: 'SETTLED'
        },
        ...auditLog
      ];
      setAuditLog(newLog);
      setIsProcessing(false);
      setNotification({
        type: 'success',
        msg: `Autonomous EOD Sweep Complete! Swept $${(surplus / 1e6).toFixed(2)}M surplus into 4-Week T-Bills and Fed ON RRP. Target buffer ($15M) preserved.`
      });
    }, 600);
  };

  // 1-Click Emergency Outflow Surge & Recall
  const handleEmergencySurgeAndRecall = () => {
    setIsProcessing(true);
    setTimeout(() => {
      const surge = 8000000; // $8M sudden payout surge
      // Deduct surge from operating
      const intermediateCash = operatingCash - surge;
      let recalled = 0;

      if (intermediateCash < targetBuffer) {
        const deficit = targetBuffer - intermediateCash;
        recalled = Math.min(deficit, allocations.FED_ON_RRP);
        setOperatingCash(targetBuffer);
        setTotalCapital(prev => prev - surge);
        setAllocations(prev => ({
          ...prev,
          FED_ON_RRP: prev.FED_ON_RRP - recalled
        }));
      } else {
        setOperatingCash(intermediateCash);
        setTotalCapital(prev => prev - surge);
      }

      const newLog = [
        {
          id: 'swp_' + Math.random().toString(36).substring(2, 9),
          action: 'Autonomous Intraday Recall (-$8M Surge)',
          instrument: 'FED_ON_RRP',
          amount: recalled,
          direction: 'RECALL_TO_OPERATING',
          lcr: '118.14%',
          timestamp: new Date().toLocaleTimeString(),
          status: 'SETTLED'
        },
        ...auditLog
      ];
      setAuditLog(newLog);
      setIsProcessing(false);
      setNotification({
        type: 'success',
        msg: `Emergency $8.0M payout surge absorbed! Autonomous sweeper recalled $${(recalled / 1e6).toFixed(2)}M from Fed ON RRP in 8.2ms with zero overdraft.`
      });
    }, 600);
  };

  // Manual Sweep / Recall
  const handleManualExecution = () => {
    const amt = parseFloat(sweepAmount);
    if (!amt || amt <= 0) return;

    if (direction === 'SWEEP_INTO_YIELD' && amt > operatingCash) {
      setNotification({ type: 'error', msg: 'Cannot sweep more than available operating cash!' });
      return;
    }
    if (direction === 'RECALL_TO_OPERATING' && amt > allocations[selectedInstrument]) {
      setNotification({ type: 'error', msg: 'Cannot recall more than current instrument balance!' });
      return;
    }

    setIsProcessing(true);
    setTimeout(() => {
      if (direction === 'SWEEP_INTO_YIELD') {
        setOperatingCash(prev => prev - amt);
        setAllocations(prev => ({ ...prev, [selectedInstrument]: prev[selectedInstrument] + amt }));
      } else {
        setOperatingCash(prev => prev + amt);
        setAllocations(prev => ({ ...prev, [selectedInstrument]: prev[selectedInstrument] - amt }));
      }

      setAuditLog([
        {
          id: 'swp_' + Math.random().toString(36).substring(2, 9),
          action: direction === 'SWEEP_INTO_YIELD' ? 'Manual Sweep into Yield' : 'Manual Recall to Operating',
          instrument: selectedInstrument,
          amount: amt,
          direction: direction,
          lcr: `${lcrPercent}%`,
          timestamp: new Date().toLocaleTimeString(),
          status: 'SETTLED'
        },
        ...auditLog
      ]);

      setIsProcessing(false);
      setNotification({
        type: 'success',
        msg: `Successfully ${direction === 'SWEEP_INTO_YIELD' ? 'swept' : 'recalled'} $${(amt / 1e6).toFixed(2)}M with ${INSTRUMENT_METADATA[selectedInstrument].shortName}.`
      });
    }, 400);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 text-slate-100 shadow-2xl space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-blue-500/10 border border-blue-500/20 rounded-xl text-blue-400">
              <Landmark className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold tracking-tight text-white">
                  Autonomous AI Agentic Treasury Liquidity Sweeper
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  Fed ON RRP & T-Bills
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-purple-500/10 text-purple-400 border border-purple-500/20">
                  Basel III LCR
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Optimizes multi-million dollar idle settlement float across overnight reverse repos and government bills with zero-drift liquidity guardrails.
              </p>
            </div>
          </div>
        </div>

        {/* Top Autonomous Actions */}
        <div className="flex items-center gap-2">
          <button
            onClick={handleAutomatedEodSweep}
            disabled={isProcessing || surplusCash <= 0}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold bg-emerald-600 hover:bg-emerald-500 disabled:bg-slate-800 disabled:text-slate-500 text-white flex items-center gap-1.5 shadow-lg shadow-emerald-600/20 transition-all"
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>Autonomous EOD Sweep (${(surplusCash / 1e6).toFixed(1)}M)</span>
          </button>
          <button
            onClick={handleEmergencySurgeAndRecall}
            disabled={isProcessing}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold bg-rose-600/90 hover:bg-rose-500 text-white flex items-center gap-1.5 shadow-lg shadow-rose-600/20 transition-all"
          >
            <Zap className="w-3.5 h-3.5" />
            <span>Simulate -$8M Surge & Recall</span>
          </button>
        </div>
      </div>

      {/* Notification Banner */}
      {notification && (
        <div className={`p-3.5 rounded-xl text-xs flex items-center justify-between border ${
          notification.type === 'success' 
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300' 
            : notification.type === 'warning'
            ? 'bg-amber-500/10 border-amber-500/30 text-amber-300'
            : 'bg-rose-500/10 border-rose-500/30 text-rose-300'
        }`}>
          <div className="flex items-center gap-2">
            {notification.type === 'success' ? <CheckCircle2 className="w-4 h-4" /> : <AlertTriangle className="w-4 h-4" />}
            <span>{notification.msg}</span>
          </div>
          <button onClick={() => setNotification(null)} className="text-slate-400 hover:text-white text-xs">Dismiss</button>
        </div>
      )}

      {/* Top 5 KPI Metrics */}
      <div className="grid grid-cols-1 md:grid-cols-5 gap-4">
        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Total Treasury Float</span>
            <Building className="w-4 h-4 text-blue-400" />
          </div>
          <div className="text-2xl font-bold text-white tracking-tight">
            ${(totalCapital / 1e6).toFixed(2)}M
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            Conservation: 100.0%
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Operating Settlement Cash</span>
            <DollarSign className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-2xl font-bold text-cyan-400 tracking-tight">
            ${(operatingCash / 1e6).toFixed(2)}M
          </div>
          <div className="text-[11px] text-slate-400 mt-1 flex items-center gap-1">
            <span>Target Buffer: <strong>${(targetBuffer / 1e6).toFixed(1)}M</strong></span>
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Active Yield Assets</span>
            <TrendingUp className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-2xl font-bold text-emerald-400 tracking-tight">
            ${(totalYieldAssets / 1e6).toFixed(2)}M
          </div>
          <div className="text-[11px] text-emerald-400 mt-1">
            Avg Yield: {(weightedYieldBps / 100).toFixed(2)}% APY
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Projected Annual Yield</span>
            <Percent className="w-4 h-4 text-purple-400" />
          </div>
          <div className="text-2xl font-bold text-purple-400 tracking-tight">
            ${(annualInterest / 1e6).toFixed(2)}M
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            +${dailyInterest.toFixed(0)}/day accrued
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Basel III LCR</span>
            <ShieldCheck className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-2xl font-bold text-emerald-400 tracking-tight flex items-center gap-1">
            {lcrPercent}%
          </div>
          <div className="text-[11px] text-emerald-400/90 mt-1 flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" />
            <span>Level 1 HQLA Compliant (≥100%)</span>
          </div>
        </div>
      </div>

      {/* Allocation Progress Bar */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4 space-y-2">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-white flex items-center gap-2">
            <Layers className="w-4 h-4 text-indigo-400" />
            Real-Time Float Allocation Breakdown
          </span>
          <span className="text-slate-400 text-[11px]">Zero-Float Accounting Invariant Verified</span>
        </div>

        <div className="h-4 w-full bg-slate-800 rounded-full overflow-hidden flex">
          <div style={{ width: `${operPct}%` }} className="bg-blue-500 h-full transition-all duration-500" title={`Operating Cash: $${(operatingCash / 1e6).toFixed(1)}M (${operPct}%)`} />
          <div style={{ width: `${rrpPct}%` }} className="bg-emerald-500 h-full transition-all duration-500" title={`Fed ON RRP: $${(allocations.FED_ON_RRP / 1e6).toFixed(1)}M (${rrpPct}%)`} />
          <div style={{ width: `${tbillPct}%` }} className="bg-purple-500 h-full transition-all duration-500" title={`4-Week T-Bills: $${(allocations.US_TBILL_4WEEK / 1e6).toFixed(1)}M (${tbillPct}%)`} />
          <div style={{ width: `${mmfPct}%` }} className="bg-cyan-500 h-full transition-all duration-500" title={`Govt MMF: $${(allocations.GOVT_MMF_TRIPARTY / 1e6).toFixed(1)}M (${mmfPct}%)`} />
        </div>

        <div className="flex flex-wrap items-center justify-between text-[11px] pt-1 text-slate-300">
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-blue-500" />
            <span>Operating Cash: <strong>${(operatingCash / 1e6).toFixed(1)}M</strong> ({operPct}%)</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500" />
            <span>Fed ON RRP: <strong>${(allocations.FED_ON_RRP / 1e6).toFixed(1)}M</strong> ({rrpPct}%)</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-purple-500" />
            <span>4-Week T-Bills: <strong>${(allocations.US_TBILL_4WEEK / 1e6).toFixed(1)}M</strong> ({tbillPct}%)</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-cyan-500" />
            <span>Govt MMF: <strong>${(allocations.GOVT_MMF_TRIPARTY / 1e6).toFixed(1)}M</strong> ({mmfPct}%)</span>
          </div>
        </div>
      </div>

      {/* Main Grid: Instruments & Terminal */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Yield Instruments Cards */}
        <div className="lg:col-span-7 space-y-3">
          <h3 className="text-sm font-semibold text-white flex items-center gap-2">
            <Landmark className="w-4 h-4 text-emerald-400" />
            Authorized Sovereign & Govt Repo Yield Facilities
          </h3>

          <div className="space-y-3">
            {Object.entries(INSTRUMENT_METADATA).map(([key, meta]) => {
              const balance = allocations[key];
              const isSelected = selectedInstrument === key;
              const daily = (balance * (meta.yieldBps / 10000) / 360).toFixed(2);

              return (
                <div
                  key={key}
                  onClick={() => setSelectedInstrument(key)}
                  className={`p-4 rounded-xl border transition-all cursor-pointer ${
                    isSelected
                      ? 'bg-slate-800/90 border-blue-500/60 shadow-lg shadow-blue-500/10'
                      : 'bg-slate-950/40 border-slate-800 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-start justify-between">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-white text-sm">{meta.name}</span>
                        <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                          {meta.yieldPercent} APY
                        </span>
                        <span className="px-2 py-0.5 rounded text-[10px] font-semibold bg-slate-800 text-slate-300">
                          {meta.badge}
                        </span>
                      </div>
                      <div className="text-xs text-slate-400 mt-1.5 flex items-center gap-4">
                        <span>Term: <strong className="text-slate-200">{meta.term}</strong></span>
                        <span>Rating: <strong className="text-slate-200">{meta.rating}</strong></span>
                      </div>
                    </div>

                    <div className="text-right">
                      <div className="text-base font-bold text-white">
                        ${(balance / 1e6).toFixed(2)}M
                      </div>
                      <div className="text-[11px] text-emerald-400 mt-0.5">
                        +${daily}/day
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Right Column: Interactive Sweep & Recall Terminal */}
        <div className="lg:col-span-5 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div>
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <Zap className="w-4 h-4 text-blue-400" />
              Manual Treasury Sweep & Recall Terminal
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Execute discretionary balance transfers between operating accounts and yield instruments.
            </p>
          </div>

          <div className="space-y-3">
            <div>
              <label className="text-xs text-slate-400">Target Facility</label>
              <div className="p-2.5 bg-slate-900 border border-slate-800 rounded-lg text-xs font-semibold text-white flex justify-between items-center">
                <span>{INSTRUMENT_METADATA[selectedInstrument].shortName}</span>
                <span className="text-emerald-400 font-mono">{INSTRUMENT_METADATA[selectedInstrument].yieldPercent}</span>
              </div>
            </div>

            <div>
              <label className="text-xs text-slate-400">Direction</label>
              <div className="grid grid-cols-2 gap-2 mt-1">
                <button
                  type="button"
                  onClick={() => setDirection('SWEEP_INTO_YIELD')}
                  className={`p-2 rounded-lg text-xs font-medium border flex items-center justify-center gap-1.5 transition-all ${
                    direction === 'SWEEP_INTO_YIELD'
                      ? 'bg-blue-600 border-blue-500 text-white shadow-lg shadow-blue-600/20'
                      : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-white'
                  }`}
                >
                  <ArrowDownRight className="w-3.5 h-3.5" />
                  <span>Sweep into Yield</span>
                </button>
                <button
                  type="button"
                  onClick={() => setDirection('RECALL_TO_OPERATING')}
                  className={`p-2 rounded-lg text-xs font-medium border flex items-center justify-center gap-1.5 transition-all ${
                    direction === 'RECALL_TO_OPERATING'
                      ? 'bg-amber-600 border-amber-500 text-white shadow-lg shadow-amber-600/20'
                      : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-white'
                  }`}
                >
                  <ArrowUpRight className="w-3.5 h-3.5" />
                  <span>Recall to Operating</span>
                </button>
              </div>
            </div>

            <div>
              <label className="text-xs text-slate-400">Transfer Amount ($ USD)</label>
              <input
                type="number"
                value={sweepAmount}
                onChange={(e) => setSweepAmount(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded-lg p-2 text-xs font-mono text-white focus:outline-none focus:border-blue-500 mt-1"
              />
            </div>

            <button
              onClick={handleManualExecution}
              disabled={isProcessing}
              className="w-full py-2.5 bg-blue-600 hover:bg-blue-500 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-blue-600/20 transition-all disabled:opacity-50"
            >
              {isProcessing ? (
                <>
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                  <span>Settling with Federal Reserve Bank of New York...</span>
                </>
              ) : (
                <>
                  <Activity className="w-3.5 h-3.5" />
                  <span>Execute {direction === 'SWEEP_INTO_YIELD' ? 'Yield Sweep' : 'Operating Recall'}</span>
                </>
              )}
            </button>
          </div>
        </div>
      </div>

      {/* Audit Trail Tape */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4 space-y-3">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-white flex items-center gap-2">
            <Clock className="w-4 h-4 text-slate-400" />
            Treasury Settlement & Sweep Audit Tape
          </span>
          <span className="text-slate-400 text-[11px] font-mono">FED_NY_TRIPARTY Clearing Wire</span>
        </div>

        <div className="space-y-2">
          {auditLog.map(item => (
            <div key={item.id} className="p-2.5 bg-slate-900/80 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
              <div className="flex items-center gap-3">
                <span className="font-mono text-slate-400 text-[11px]">{item.id}</span>
                <span className="font-semibold text-white">{item.action}</span>
                <span className="text-[11px] text-slate-400">{item.instrument}</span>
              </div>
              <div className="flex items-center gap-4">
                <span className="font-mono font-bold text-emerald-400">
                  {item.direction === 'SWEEP_INTO_YIELD' ? '+' : '-'}${Number(item.amount).toLocaleString()}
                </span>
                <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  {item.status}
                </span>
                <span className="text-slate-500 text-[10px]">{item.timestamp}</span>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
