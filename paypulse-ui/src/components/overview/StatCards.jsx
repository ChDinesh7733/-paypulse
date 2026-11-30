import React from 'react';
import { TrendingUp, CheckCircle, Lock, Zap } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

export default function StatCards() {
  const { wallet, formatAmount } = useWallet();

  const stats = [
    {
      label: '24h Settled Volume',
      value: formatAmount(wallet.balanceInr * 1.8, wallet.balanceUsd * 1.8),
      change: '+18.4%',
      trend: 'up',
      detail: '14,290 successful disbursements',
      icon: TrendingUp,
      accent: 'emerald'
    },
    {
      label: 'Saga Success Rate',
      value: '99.98%',
      change: '14,288/14,290',
      trend: 'neutral',
      detail: '2 compensated rollbacks handled',
      icon: CheckCircle,
      accent: 'indigo'
    },
    {
      label: 'Redlock Mutex Latency',
      value: '4.2 ms',
      change: '0 deadlocks',
      trend: 'up',
      detail: 'Redisson lexicographical ordering',
      icon: Lock,
      accent: 'amber'
    },
    {
      label: 'Kafka KRaft Throughput',
      value: '18,400 /s',
      change: 'Zero Lag',
      trend: 'up',
      detail: '3 partitions (payment-events)',
      icon: Zap,
      accent: 'indigo'
    }
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {stats.map((stat, idx) => {
        const Icon = stat.icon;
        return (
          <div
            key={idx}
            className="bg-slate-900/80 border border-slate-800/80 hover:border-slate-700/80 rounded-2xl p-5 backdrop-blur-sm transition-all duration-200 hover:shadow-lg hover:shadow-indigo-500/5 group"
          >
            <div className="flex items-center justify-between mb-3">
              <span className="text-xs font-mono uppercase tracking-wider text-slate-400">
                {stat.label}
              </span>
              <div className={`p-2 rounded-xl bg-slate-800/80 group-hover:bg-slate-800 transition-colors ${
                stat.accent === 'emerald' ? 'text-emerald-400' :
                stat.accent === 'amber' ? 'text-amber-400' : 'text-indigo-400'
              }`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>

            <div className="flex items-baseline space-x-2 mb-2">
              <span className="text-2xl font-bold font-mono tracking-tight text-white">
                {stat.value}
              </span>
              <span className={`text-xs font-mono px-1.5 py-0.5 rounded font-semibold ${
                stat.accent === 'emerald' ? 'text-emerald-400 bg-emerald-500/10' :
                stat.accent === 'amber' ? 'text-amber-400 bg-amber-500/10' : 'text-indigo-300 bg-indigo-500/10'
              }`}>
                {stat.change}
              </span>
            </div>

            <div className="text-xs text-slate-400 font-sans flex items-center justify-between">
              <span>{stat.detail}</span>
            </div>
          </div>
        );
      })}
    </div>
  );
}
