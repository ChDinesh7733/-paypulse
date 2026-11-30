import React, { useState } from 'react';
import { AreaChart, Area, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { VOLUME_CHART_DATA } from '../../api/mockData';
import { ArrowUpRight, ShieldAlert, Activity } from 'lucide-react';

const CustomTooltip = ({ active, payload, label }) => {
  if (active && payload && payload.length) {
    const settledVal = payload.find(p => p.dataKey === 'settled')?.value || 0;
    const failedVal = payload.find(p => p.dataKey === 'failedHeld')?.value || 0;
    const grossVal = payload.find(p => p.dataKey === 'volume')?.value || (settledVal + failedVal);
    const successRate = grossVal > 0 ? ((settledVal / grossVal) * 100).toFixed(2) : '100.00';

    return (
      <div className="bg-slate-900/95 border border-slate-700/90 rounded-xl p-3.5 shadow-2xl backdrop-blur-xl font-mono text-xs space-y-2 min-w-[210px]">
        <div className="flex items-center justify-between border-b border-slate-800 pb-1.5">
          <span className="text-slate-400 font-semibold">Time: {label}:00 UTC</span>
          <span className="px-1.5 py-0.5 rounded bg-cyan-950 text-cyan-400 border border-cyan-500/30 text-[10px]">
            {successRate}% Cleared
          </span>
        </div>

        <div className="space-y-1.5">
          {/* Settled / Successful Velocity */}
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-cyan-400 shadow-sm shadow-cyan-400/50" />
              <span className="text-slate-300">Settled Velocity:</span>
            </div>
            <span className="font-bold text-cyan-300">
              ₹{settledVal.toLocaleString('en-IN')}
            </span>
          </div>

          {/* Failed / Held Transactions */}
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-rose-500 shadow-sm shadow-rose-500/50" />
              <span className="text-slate-300">Failed / Held:</span>
            </div>
            <span className="font-bold text-rose-400">
              ₹{failedVal.toLocaleString('en-IN')}
            </span>
          </div>

          {/* Gross Ingress */}
          <div className="flex items-center justify-between pt-1 border-t border-slate-800 text-[11px]">
            <span className="text-slate-400">Gross Ingress:</span>
            <span className="text-slate-200">
              ₹{grossVal.toLocaleString('en-IN')}
            </span>
          </div>
        </div>
      </div>
    );
  }
  return null;
};

export default function BalanceChart() {
  const [timeRange, setTimeRange] = useState('1D');

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
        <div>
          <div className="flex items-center space-x-2">
            <h3 className="text-base font-semibold text-white tracking-tight">
              Intraday Settlement Velocity
            </h3>
            <span className="flex items-center space-x-1 text-cyan-400 text-xs font-mono bg-cyan-500/10 px-2.5 py-0.5 rounded-full border border-cyan-500/20">
              <Activity className="w-3 h-3 text-cyan-400 animate-pulse" />
              <span>Real-time Velocity Stream</span>
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-1">
            High-speed settlement throughput vs policy-held/failed transaction divergence
          </p>
        </div>

        {/* Range Switcher */}
        <div className="flex bg-slate-950/80 border border-slate-800 rounded-lg p-1 text-xs font-mono">
          {['1D', '7D', '1M', '1Y'].map((range) => (
            <button
              key={range}
              onClick={() => setTimeRange(range)}
              className={`px-3 py-1 rounded-md transition-all ${
                timeRange === range
                  ? 'bg-cyan-600 text-white font-semibold shadow-md shadow-cyan-600/30'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              {range}
            </button>
          ))}
        </div>
      </div>

      {/* Chart Canvas */}
      <div className="h-72 w-full">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={VOLUME_CHART_DATA} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
            <defs>
              {/* Cyan gradient fill for visual depth underneath the line */}
              <linearGradient id="cyanGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#06b6d4" stopOpacity={0.45}/>
                <stop offset="50%" stopColor="#0891b2" stopOpacity={0.15}/>
                <stop offset="95%" stopColor="#06b6d4" stopOpacity={0.0}/>
              </linearGradient>

              {/* Faint red gradient fill for failed / held volume */}
              <linearGradient id="failedGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="#f43f5e" stopOpacity={0.25}/>
                <stop offset="95%" stopColor="#f43f5e" stopOpacity={0.0}/>
              </linearGradient>
            </defs>

            <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" vertical={false} />
            <XAxis 
              dataKey="time" 
              stroke="#64748b" 
              fontSize={11} 
              tickLine={false} 
              axisLine={false} 
            />
            <YAxis 
              stroke="#64748b" 
              fontSize={11} 
              tickLine={false} 
              axisLine={false}
              tickFormatter={(v) => `₹${(v / 100000).toFixed(1)}L`} 
            />
            <Tooltip content={<CustomTooltip />} />

            {/* Primary Solid Cyan Line with Depth Gradient Fill */}
            <Area 
              type="monotone" 
              dataKey="settled" 
              stroke="#06b6d4" 
              strokeWidth={2.5} 
              fillOpacity={1} 
              fill="url(#cyanGrad)" 
            />

            {/* Secondary Faint Red Line for Failed / Held Transactions */}
            <Area 
              type="monotone" 
              dataKey="failedHeld" 
              stroke="#f43f5e" 
              strokeWidth={1.5} 
              strokeDasharray="4 4"
              strokeOpacity={0.75}
              fillOpacity={1} 
              fill="url(#failedGrad)" 
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>

      {/* Legend / Footer info */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-4 border-t border-slate-800/80 text-xs text-slate-400">
        <div className="flex items-center space-x-5">
          <div className="flex items-center space-x-2">
            <span className="w-3 h-1 bg-cyan-400 rounded-full" />
            <span className="text-slate-200 font-medium">Intraday Settlement Velocity (Cyan)</span>
          </div>
          <div className="flex items-center space-x-2">
            <span className="w-3 h-1 bg-rose-500 rounded-full border-t border-dashed" />
            <span className="text-rose-400 font-medium">Failed / Held Transactions (Faint Red)</span>
          </div>
        </div>
        <div className="font-mono text-[11px] text-slate-400 flex items-center space-x-2">
          <span className="w-2 h-2 rounded-full bg-emerald-400 animate-ping" />
          <span>WebSocket Stream Synchronized • Zero Replay Drift</span>
        </div>
      </div>
    </div>
  );
}

