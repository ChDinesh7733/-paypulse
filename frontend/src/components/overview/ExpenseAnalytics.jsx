import React, { useState } from 'react';
import { PieChart, Pie, Cell, ResponsiveContainer, Tooltip } from 'recharts';
import { PieChart as PieIcon, ShieldAlert, ArrowUpRight, TrendingDown, Layers, Sparkles } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

const EXPENSE_CATEGORIES = [
  {
    id: 'cat_cloud',
    name: 'Cloud Infra & Kubernetes',
    amount: 142800,
    percentage: 34,
    color: '#6366f1', // Indigo
    subtext: 'AWS EKS, Kafka MSK, S3',
    txCount: 42,
    trend: '+2.4%'
  },
  {
    id: 'cat_clearing',
    name: 'Interbank Settlement & Corridors',
    amount: 118000,
    percentage: 28,
    color: '#10b981', // Emerald
    subtext: 'JPMC Fedwire, Citibank RTGS',
    txCount: 88,
    trend: '-1.1%'
  },
  {
    id: 'cat_saas',
    name: 'Observability & Market Feeds',
    amount: 89500,
    percentage: 21,
    color: '#f59e0b', // Amber
    subtext: 'Datadog APM, Bloomberg Terminal',
    txCount: 16,
    trend: '+0.5%'
  },
  {
    id: 'cat_payroll',
    name: 'Merchant Payouts & Treasury',
    amount: 71200,
    percentage: 17,
    color: '#06b6d4', // Cyan
    subtext: 'Escrow buffer & P2P payouts',
    txCount: 114,
    trend: '-3.2%'
  }
];

const CustomPieTooltip = ({ active, payload }) => {
  if (active && payload && payload.length) {
    const data = payload[0].payload;
    return (
      <div className="bg-slate-900 border border-slate-700/80 rounded-xl p-3 shadow-xl backdrop-blur-md">
        <div className="flex items-center space-x-2 mb-1">
          <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: data.color }} />
          <p className="text-xs font-semibold text-white">{data.name}</p>
        </div>
        <p className="text-sm font-mono font-bold text-white">
          ₹{data.amount.toLocaleString('en-IN')}
        </p>
        <p className="text-[11px] font-mono text-slate-400 mt-0.5">
          {data.percentage}% of total disbursements ({data.txCount} transactions)
        </p>
      </div>
    );
  }
  return null;
};

export default function ExpenseAnalytics() {
  const { formatAmount } = useWallet();
  const [activeIndex, setActiveIndex] = useState(null);

  const totalSpent = EXPENSE_CATEGORIES.reduce((acc, curr) => acc + curr.amount, 0);

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <PieIcon className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Automated Expense Categorization & Spend Intelligence
              </h3>
              <span className="text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-2 py-0.5 rounded-full">
                AI Tagged
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Machine-classified corporate disbursements across infrastructure, clearing, and treasury
            </p>
          </div>
        </div>

        {/* Total Spend Badge */}
        <div className="flex items-center space-x-2 font-mono text-xs">
          <div className="bg-slate-950 px-3.5 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="text-slate-400">Total Run-rate:</span>
            <span className="text-emerald-400 font-bold">
              ₹{totalSpent.toLocaleString('en-IN')}
            </span>
          </div>
        </div>
      </div>

      {/* Main Grid: Donut Chart + Category Cards */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
        {/* Left: Donut Chart with Center Legend */}
        <div className="lg:col-span-5 h-64 relative flex items-center justify-center">
          <ResponsiveContainer width="100%" height="100%">
            <PieChart>
              <Tooltip content={<CustomPieTooltip />} />
              <Pie
                data={EXPENSE_CATEGORIES}
                cx="50%"
                cy="50%"
                innerRadius={68}
                outerRadius={95}
                paddingAngle={4}
                dataKey="amount"
                onMouseEnter={(_, index) => setActiveIndex(index)}
                onMouseLeave={() => setActiveIndex(null)}
              >
                {EXPENSE_CATEGORIES.map((entry, index) => (
                  <Cell
                    key={`cell-${index}`}
                    fill={entry.color}
                    stroke="#020617"
                    strokeWidth={2}
                    className="transition-all duration-300 cursor-pointer"
                    opacity={activeIndex === null || activeIndex === index ? 1 : 0.4}
                  />
                ))}
              </Pie>
            </PieChart>
          </ResponsiveContainer>

          {/* Donut Center Display */}
          <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none text-center">
            <span className="text-[11px] font-mono text-slate-400 uppercase tracking-wider">
              {activeIndex !== null ? EXPENSE_CATEGORIES[activeIndex].percentage + '%' : 'Total'}
            </span>
            <span className="text-base font-bold font-mono text-white">
              {activeIndex !== null
                ? `₹${(EXPENSE_CATEGORIES[activeIndex].amount / 1000).toFixed(1)}k`
                : `₹${(totalSpent / 100000).toFixed(2)}L`}
            </span>
          </div>
        </div>

        {/* Right: Breakdown Cards */}
        <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 gap-3">
          {EXPENSE_CATEGORIES.map((cat, idx) => {
            const isHovered = activeIndex === idx;
            return (
              <div
                key={cat.id}
                onMouseEnter={() => setActiveIndex(idx)}
                onMouseLeave={() => setActiveIndex(null)}
                className={`bg-slate-950/70 border rounded-xl p-3.5 transition-all cursor-pointer ${
                  isHovered
                    ? 'border-indigo-500 shadow-md shadow-indigo-500/10 bg-slate-900'
                    : 'border-slate-800/80 hover:border-slate-700'
                }`}
              >
                <div className="flex items-center justify-between mb-1.5">
                  <div className="flex items-center space-x-2">
                    <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: cat.color }} />
                    <span className="text-xs font-semibold text-slate-200 truncate max-w-[140px]">
                      {cat.name}
                    </span>
                  </div>
                  <span className="text-[10px] font-mono text-slate-400 bg-slate-900 px-1.5 py-0.5 rounded border border-slate-800">
                    {cat.percentage}%
                  </span>
                </div>

                <div className="flex items-baseline justify-between mt-2">
                  <span className="text-sm font-bold font-mono text-white">
                    ₹{cat.amount.toLocaleString('en-IN')}
                  </span>
                  <span className={`text-[10px] font-mono flex items-center space-x-0.5 ${
                    cat.trend.startsWith('+') ? 'text-amber-400' : 'text-emerald-400'
                  }`}>
                    {cat.trend.startsWith('+') ? (
                      <ArrowUpRight className="w-3 h-3" />
                    ) : (
                      <TrendingDown className="w-3 h-3" />
                    )}
                    <span>{cat.trend}</span>
                  </span>
                </div>

                <p className="text-[10px] text-slate-400 font-mono mt-1 truncate">
                  {cat.subtext}
                </p>
              </div>
            );
          })}
        </div>
      </div>

      {/* AI Anomaly Intelligence Strip */}
      <div className="bg-slate-950 p-3.5 rounded-xl border border-slate-800 flex items-center justify-between text-xs font-mono text-slate-400">
        <div className="flex items-center space-x-2.5">
          <Sparkles className="w-4 h-4 text-emerald-400 flex-shrink-0" />
          <span>
            <strong className="text-emerald-400">AI Spend Anomaly Engine:</strong> All corporate cost centers within 99.2% expected variance; zero anomalous spikes detected across billing nodes.
          </span>
        </div>
        <span className="text-[10px] text-slate-400 hidden sm:inline-block">
          Heuristic Model: v2.4-Active
        </span>
      </div>
    </div>
  );
}
