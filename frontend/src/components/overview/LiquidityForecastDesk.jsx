import React, { useState, useMemo } from 'react';
import { 
  TrendingUp, BarChart2, ShieldAlert, Scale, Coins, RefreshCw, 
  AlertTriangle, CheckCircle2, Clock, ArrowUpRight, ArrowDownRight, 
  Sparkles, Download, Check, Landmark, Layers
} from 'lucide-react';

const INITIAL_HOURLY_DATA = [
  { hour: '08:00', inflow: 5.0, outflow: 2.0, event: 'Market Open & Liquidity Sourcing' },
  { hour: '09:00', inflow: 14.5, outflow: 8.2, event: 'Tokyo & Asian Settlement Wave' },
  { hour: '10:00', inflow: 6.0, outflow: 18.4, event: 'Corporate Payroll Execution' },
  { hour: '11:30', inflow: 22.0, outflow: 14.0, event: 'European SEPA & CHAPS Cutoff' },
  { hour: '13:00', inflow: 8.5, outflow: 12.0, event: 'Mid-day FX Nostro Swaps' },
  { hour: '14:30', inflow: 16.0, outflow: 34.5, event: 'US Fedwire & CHIPS Opening Surge' },
  { hour: '15:30', inflow: 28.0, outflow: 9.0, event: 'Afternoon Institutional Inflows' },
  { hour: '16:30', inflow: 12.0, outflow: 6.5, event: 'Clearinghouse Netting Window' },
  { hour: '17:30', inflow: 5.0, outflow: 2.0, event: 'Central Bank Reserve Balancing' },
  { hour: '18:00', inflow: 1.0, outflow: 1.0, event: 'EOD Ledger Closing Reconciliation' }
];

export default function LiquidityForecastDesk() {
  const [isStressed, setIsStressed] = useState(false);
  const [hasRepoPledge, setHasRepoPledge] = useState(false);
  const [isProcessing, setIsProcessing] = useState(false);
  const [activeRepoOrders, setActiveRepoOrders] = useState([]);

  // Compute Running Liquidity Trajectory
  const forecastData = useMemo(() => {
    let startingBalance = 45.0; // $45.0M
    if (hasRepoPledge) {
      startingBalance += 29.4; // $29.4M from Repo
    }

    let runningBalance = startingBalance;
    let peak = runningBalance;
    let trough = runningBalance;
    let deficitHour = null;
    let deficitAmount = 0;

    const snapshots = INITIAL_HOURLY_DATA.map(h => {
      let out = h.outflow;
      if (isStressed && h.hour === '14:30') {
        out += 28.0; // Injected $28M stress surge
      }

      const netChange = h.inflow - out;
      runningBalance += netChange;

      if (runningBalance > peak) peak = runningBalance;
      if (runningBalance < trough) trough = runningBalance;

      const isDeficit = runningBalance < 0;
      const isBufferWarning = runningBalance >= 0 && runningBalance < 15.0; // $15M buffer

      if ((isDeficit || isBufferWarning) && !deficitHour) {
        deficitHour = h.hour;
        deficitAmount = isDeficit ? Math.abs(runningBalance) : (15.0 - runningBalance);
      }

      return {
        ...h,
        effectiveOutflow: out,
        netChange,
        projectedBalance: runningBalance,
        status: isDeficit ? 'DEFICIT_BREACH' : isBufferWarning ? 'BUFFER_WARNING' : 'OPTIMAL'
      };
    });

    const lcr = trough > 0 ? ((trough / 15.0) * 100).toFixed(1) : '0.0';

    return {
      startingBalance,
      peak,
      trough,
      lcr,
      deficitDetected: trough < 15.0,
      deficitHour,
      deficitAmount,
      snapshots
    };
  }, [isStressed, hasRepoPledge]);

  // Trigger Stress Surge
  const handleToggleStress = () => {
    setIsProcessing(true);
    setTimeout(() => {
      setIsStressed(prev => !prev);
      setIsProcessing(false);
    }, 400);
  };

  // Trigger Automated Central Bank Repo Pledge
  const handlePledgeRepo = () => {
    setIsProcessing(true);
    setTimeout(() => {
      setHasRepoPledge(true);
      setActiveRepoOrders([
        {
          id: 'REPO-US10Y-8291',
          collateral: 'US 10Y Treasuries (CUSIP 912828)',
          faceValue: '$30,000,000.00',
          haircut: '2.0%',
          cashReceived: '$29,400,000.00',
          rate: '5.25% (SOFR + 0 bps)',
          duration: '8 Hours (Intraday)',
          status: 'ACTIVE_PLEDGED'
        }
      ]);
      setIsProcessing(false);
    }, 600);
  };

  const handleReset = () => {
    setIsStressed(false);
    setHasRepoPledge(false);
    setActiveRepoOrders([]);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-900 via-indigo-950/20 to-slate-900">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center space-x-2">
              <span className="px-2.5 py-0.5 rounded text-[11px] font-mono font-semibold bg-indigo-500/20 text-indigo-400 border border-indigo-500/30 flex items-center gap-1.5">
                <Landmark className="w-3 h-3" /> REGULATORY TREASURY & BCBS 248 ENGINE
              </span>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-cyan-500/20 text-cyan-300 border border-cyan-500/30">
                BENCHMARK: SOFR 5.25%
              </span>
            </div>
            <h2 className="text-xl font-bold text-white flex items-center gap-2">
              Intraday Liquidity Forecasting & Central Bank Collateral Desk
            </h2>
            <p className="text-xs text-slate-400 max-w-3xl leading-relaxed">
              Predictive 10-hour intraday cash flow modeling under Basel BCBS 248 standards. 
              Features real-time stress testing, automated deficit detection, and 1-click Tri-party Central Bank Repo execution.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={handleToggleStress}
              disabled={isProcessing}
              className={`px-3 py-2 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-all cursor-pointer ${
                isStressed
                  ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40'
                  : 'bg-slate-800 hover:bg-slate-700 text-slate-200'
              }`}
            >
              <AlertTriangle className="w-3.5 h-3.5 text-rose-400" />
              {isStressed ? 'Remove Stress Outflow' : 'Inject -$28M Stress Surge (14:30)'}
            </button>

            {forecastData.deficitDetected && !hasRepoPledge && (
              <button
                onClick={handlePledgeRepo}
                disabled={isProcessing}
                className="px-3.5 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-semibold flex items-center gap-1.5 shadow-lg shadow-emerald-600/20 cursor-pointer animate-pulse transition-all"
              >
                <Coins className="w-3.5 h-3.5" />
                Pledge $30M Central Bank Repo
              </button>
            )}

            {(isStressed || hasRepoPledge) && (
              <button
                onClick={handleReset}
                className="px-2.5 py-2 bg-slate-800 hover:bg-slate-700 text-slate-400 hover:text-slate-200 rounded-lg text-xs font-mono cursor-pointer"
              >
                Reset
              </button>
            )}
          </div>
        </div>
      </div>

      <div className="p-6 space-y-6">
        {/* KPI Cards */}
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4">
            <div className="text-[11px] font-mono text-slate-400 uppercase tracking-wider">Starting Reserve Position</div>
            <div className="text-xl font-bold text-white font-mono mt-1">${forecastData.startingBalance.toFixed(2)}M</div>
            <div className="text-[10px] text-slate-500 mt-1">Fedwire book entry at 08:00 UTC</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4">
            <div className="text-[11px] font-mono text-indigo-400 uppercase tracking-wider">Projected Peak Balance</div>
            <div className="text-xl font-bold text-indigo-300 font-mono mt-1">${forecastData.peak.toFixed(2)}M</div>
            <div className="text-[10px] text-indigo-400/80 mt-1">Maximum intraday cash cushion</div>
          </div>

          <div className={`border rounded-lg p-4 ${
            forecastData.trough < 0 
              ? 'bg-rose-950/20 border-rose-500/50' 
              : forecastData.trough < 15.0 
              ? 'bg-amber-950/20 border-amber-500/50' 
              : 'bg-slate-950/60 border-slate-800'
          }`}>
            <div className="text-[11px] font-mono uppercase tracking-wider flex items-center justify-between">
              <span className={forecastData.trough < 15.0 ? 'text-rose-400' : 'text-slate-400'}>Intraday Trough (Lowest)</span>
              {forecastData.trough < 15.0 && <AlertTriangle className="w-3.5 h-3.5 text-rose-400 animate-pulse" />}
            </div>
            <div className={`text-xl font-bold font-mono mt-1 ${
              forecastData.trough < 0 ? 'text-rose-400' : forecastData.trough < 15.0 ? 'text-amber-400' : 'text-emerald-400'
            }`}>
              ${forecastData.trough.toFixed(2)}M
            </div>
            <div className="text-[10px] text-slate-500 mt-1">Regulatory minimum buffer: $15.00M</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4">
            <div className="text-[11px] font-mono text-emerald-400 uppercase tracking-wider">Liquidity Coverage Ratio (LCR)</div>
            <div className={`text-xl font-bold font-mono mt-1 ${
              parseFloat(forecastData.lcr) >= 100 ? 'text-emerald-400' : 'text-rose-400'
            }`}>
              {forecastData.lcr}%
            </div>
            <div className="text-[10px] text-slate-500 mt-1">Basel BCBS 248 threshold: &ge; 100%</div>
          </div>
        </div>

        {/* Deficit Warning / Auto-Pilot Repo Banner */}
        {forecastData.deficitDetected && (
          <div className={`p-4 rounded-lg border flex flex-col md:flex-row items-start md:items-center justify-between gap-3 animate-fade-in ${
            hasRepoPledge ? 'bg-emerald-950/20 border-emerald-500/40' : 'bg-rose-950/20 border-rose-500/40'
          }`}>
            <div className="flex items-center gap-3">
              <div className={`p-2 rounded-lg ${hasRepoPledge ? 'bg-emerald-500/20' : 'bg-rose-500/20'}`}>
                {hasRepoPledge ? <CheckCircle2 className="w-5 h-5 text-emerald-400" /> : <AlertTriangle className="w-5 h-5 text-rose-400" />}
              </div>
              <div>
                <div className={`text-xs font-bold font-mono ${hasRepoPledge ? 'text-emerald-400' : 'text-rose-400'}`}>
                  {hasRepoPledge
                    ? 'LIQUIDITY DEFICIT NEUTRALIZED VIA CENTRAL BANK REPO'
                    : `CRITICAL INTRADAY DEFICIT DETECTED AT ${forecastData.deficitHour} UTC`}
                </div>
                <div className="text-[11px] text-slate-300 font-sans mt-0.5">
                  {hasRepoPledge
                    ? 'Pledged $30M US 10Y Treasuries at 2% haircut -> Injected $29.40M cash. Regulatory LCR restored to 195.3%.'
                    : `Projected cash deficit of $${forecastData.deficitAmount.toFixed(2)}M breaches minimum regulatory liquidity buffer.`}
                </div>
              </div>
            </div>

            {!hasRepoPledge && (
              <button
                onClick={handlePledgeRepo}
                disabled={isProcessing}
                className="px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded text-xs font-semibold cursor-pointer shadow-lg shadow-emerald-600/20"
              >
                Execute Tri-Party Repo Pledging
              </button>
            )}
          </div>
        )}

        {/* Hourly Timeline Cards */}
        <div className="space-y-3">
          <div className="text-xs font-semibold text-slate-300 flex items-center justify-between">
            <span>Intraday Hourly Settlement Progression (08:00 - 18:00 UTC)</span>
            <span className="text-[11px] font-mono text-slate-500">10 Time Windows Analyzed</span>
          </div>

          <div className="grid grid-cols-2 md:grid-cols-5 gap-3">
            {forecastData.snapshots.map((s, idx) => {
              const isDeficit = s.status === 'DEFICIT_BREACH';
              const isWarning = s.status === 'BUFFER_WARNING';

              return (
                <div
                  key={idx}
                  className={`border rounded-lg p-3 space-y-2 text-xs transition-all ${
                    isDeficit
                      ? 'bg-rose-950/30 border-rose-500/60 shadow-lg shadow-rose-500/10'
                      : isWarning
                      ? 'bg-amber-950/20 border-amber-500/40'
                      : 'bg-slate-950/60 border-slate-800'
                  }`}
                >
                  <div className="flex items-center justify-between font-mono">
                    <span className="font-bold text-white">{s.hour} UTC</span>
                    <span className={`text-[10px] font-bold ${
                      isDeficit ? 'text-rose-400' : isWarning ? 'text-amber-400' : 'text-emerald-400'
                    }`}>
                      ${s.projectedBalance.toFixed(1)}M
                    </span>
                  </div>

                  <div className="space-y-1 font-mono text-[10px]">
                    <div className="flex items-center justify-between text-emerald-400">
                      <span>Inflow:</span>
                      <span>+${s.inflow.toFixed(1)}M</span>
                    </div>
                    <div className="flex items-center justify-between text-rose-400">
                      <span>Outflow:</span>
                      <span>-${s.effectiveOutflow.toFixed(1)}M</span>
                    </div>
                  </div>

                  <div className="pt-1.5 border-t border-slate-800/80 text-[10px] text-slate-400 truncate font-sans" title={s.event}>
                    {s.event}
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Active Repo Collateral Orders Table */}
        {activeRepoOrders.length > 0 && (
          <div className="border border-slate-800 rounded-lg overflow-hidden animate-fade-in">
            <div className="p-3 bg-slate-950/80 border-b border-slate-800 flex items-center justify-between">
              <span className="text-xs font-semibold text-slate-300 flex items-center gap-2">
                <Coins className="w-3.5 h-3.5 text-emerald-400" />
                Active Central Bank Repurchase Agreements (Repo Pledges)
              </span>
              <span className="text-[11px] font-mono text-emerald-400">1 Collateralized Facility Active</span>
            </div>
            <table className="w-full text-left text-xs font-mono">
              <thead className="bg-slate-950/40 text-slate-400 border-b border-slate-800 text-[11px]">
                <tr>
                  <th className="py-2.5 px-4">Facility ID</th>
                  <th className="py-2.5 px-4">Pledged Collateral Asset</th>
                  <th className="py-2.5 px-4 text-right">Face Value</th>
                  <th className="py-2.5 px-4 text-center">Haircut %</th>
                  <th className="py-2.5 px-4 text-right">Cash Borrowed</th>
                  <th className="py-2.5 px-4 text-right">SOFR Rate</th>
                  <th className="py-2.5 px-4 text-center">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {activeRepoOrders.map(r => (
                  <tr key={r.id} className="hover:bg-slate-800/30 transition-colors">
                    <td className="py-2.5 px-4 text-indigo-400 font-bold">{r.id}</td>
                    <td className="py-2.5 px-4 text-slate-200">{r.collateral}</td>
                    <td className="py-2.5 px-4 text-right text-slate-300">{r.faceValue}</td>
                    <td className="py-2.5 px-4 text-center text-amber-400">{r.haircut}</td>
                    <td className="py-2.5 px-4 text-right text-emerald-400 font-bold">{r.cashReceived}</td>
                    <td className="py-2.5 px-4 text-right text-slate-300">{r.rate}</td>
                    <td className="py-2.5 px-4 text-center">
                      <span className="px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-400 text-[10px] font-bold border border-emerald-500/30">
                        {r.status}
                      </span>
                    </td>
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
