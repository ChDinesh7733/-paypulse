import React, { useState } from 'react';
import { Calendar, Clock, RefreshCw, CheckCircle2, AlertCircle, Play, Shield, Code, ChevronDown, ChevronUp, Zap, Sparkles } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

const INITIAL_SUBSCRIPTIONS = [
  {
    id: 'sub_aws_eks',
    service: 'AWS Infrastructure Cloud',
    category: 'Cloud & Infrastructure',
    icon: '☁️',
    amountInr: 19920,
    amountUsd: 240.00,
    cadence: 'Monthly (1st of month)',
    cron: '0 0 0 1 * ?',
    nextDue: '2026-12-01',
    daysLeft: 4,
    autoDebit: true,
    status: 'ACTIVE',
    lastExecution: '2026-11-01T00:00:15Z',
    settlementAccount: 'act_aws_clearing_01'
  },
  {
    id: 'sub_bloomberg',
    service: 'Bloomberg Market Data Feed',
    category: 'Market Telemetry',
    icon: '📈',
    amountInr: 166000,
    amountUsd: 2000.00,
    cadence: 'Monthly (15th of month)',
    cron: '0 0 0 15 * ?',
    nextDue: '2026-11-15',
    daysLeft: 4,
    autoDebit: true,
    status: 'ACTIVE',
    lastExecution: '2026-10-15T00:00:10Z',
    settlementAccount: 'act_bloomberg_ny'
  },
  {
    id: 'sub_datadog',
    service: 'Datadog APM & Trace Ingestion',
    category: 'SaaS Observability',
    icon: '🐶',
    amountInr: 12450,
    amountUsd: 150.00,
    cadence: 'Monthly (20th of month)',
    cron: '0 0 0 20 * ?',
    nextDue: '2026-11-20',
    daysLeft: 9,
    autoDebit: true,
    status: 'ACTIVE',
    lastExecution: '2026-10-20T00:00:08Z',
    settlementAccount: 'act_datadog_us'
  },
  {
    id: 'sub_stripe_escrow',
    service: 'Stripe Interbank Escrow Clearing',
    category: 'Treasury Settlement',
    icon: '💳',
    amountInr: 6640,
    amountUsd: 80.00,
    cadence: 'Weekly (Every Monday)',
    cron: '0 0 0 ? * MON',
    nextDue: '2026-11-17',
    daysLeft: 6,
    autoDebit: false,
    status: 'PAUSED',
    lastExecution: '2026-11-10T00:00:05Z',
    settlementAccount: 'act_stripe_escrow_in'
  }
];

export default function RecurringPayments() {
  const { sendPayment, formatAmount, wallet } = useWallet();
  const [subscriptions, setSubscriptions] = useState(INITIAL_SUBSCRIPTIONS);
  const [simulatingId, setSimulatingId] = useState(null);
  const [showCodeSnippet, setShowCodeSnippet] = useState(false);
  const [lastExecutedAlert, setLastExecutedAlert] = useState(null);

  const toggleAutoDebit = (id) => {
    setSubscriptions(prev => prev.map(sub => {
      if (sub.id === id) {
        const nextState = !sub.autoDebit;
        return {
          ...sub,
          autoDebit: nextState,
          status: nextState ? 'ACTIVE' : 'PAUSED'
        };
      }
      return sub;
    }));
  };

  const handleSimulateCycle = async (sub) => {
    setSimulatingId(sub.id);
    setLastExecutedAlert(null);

    // Simulate network delay & lock acquisition
    await new Promise(r => setTimeout(r, 700));

    if (wallet.balanceInr < sub.amountInr) {
      setLastExecutedAlert({
        type: 'error',
        message: `Insufficient Treasury liquidity to auto-debit ₹${sub.amountInr.toLocaleString('en-IN')}. Please top up wallet balance.`
      });
      setSimulatingId(null);
      return;
    }

    const success = sendPayment({
      recipient: sub.service,
      amount: sub.amountInr,
      description: `Automated Scheduled Recurring Debit [Cron: ${sub.cron}] - Ref #${Math.floor(100000 + Math.random() * 900000)}`
    });

    if (success) {
      const nowIso = new Date().toISOString();
      setSubscriptions(prev => prev.map(item => {
        if (item.id === sub.id) {
          return {
            ...item,
            lastExecution: nowIso,
            daysLeft: 30
          };
        }
        return item;
      }));

      setLastExecutedAlert({
        type: 'success',
        service: sub.service,
        amount: sub.amountInr,
        txId: 'tx_' + Math.random().toString(36).substring(2, 8),
        message: `Scheduled settlement executed successfully for ${sub.service} via Spring @Scheduled Redlock mutex.`
      });
    }

    setSimulatingId(null);
  };

  const totalMonthlyCommitment = subscriptions
    .filter(s => s.status === 'ACTIVE')
    .reduce((acc, curr) => acc + curr.amountInr, 0);

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Calendar className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Scheduled & Recurring Settlements
              </h3>
              <span className="text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-2 py-0.5 rounded-full flex items-center space-x-1">
                <Zap className="w-3 h-3" />
                <span>Spring Cron Active</span>
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Automated corporate subscription clearing with Redlock distributed locking
            </p>
          </div>
        </div>

        {/* Commitment Summary Pill */}
        <div className="flex items-center space-x-3 text-xs font-mono">
          <div className="bg-slate-950 px-3.5 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="text-slate-400">Active Monthly Run-rate:</span>
            <span className="text-indigo-300 font-bold">
              ₹{totalMonthlyCommitment.toLocaleString('en-IN')}
            </span>
          </div>

          <button
            onClick={() => setShowCodeSnippet(prev => !prev)}
            className="flex items-center space-x-1.5 px-3 py-1.5 bg-slate-800/80 hover:bg-slate-700/80 border border-slate-700 text-slate-300 rounded-xl transition-colors"
          >
            <Code className="w-3.5 h-3.5 text-indigo-400" />
            <span>Architecture Code</span>
            {showCodeSnippet ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
          </button>
        </div>
      </div>

      {/* Spring Cron Code Snippet Dropdown */}
      {showCodeSnippet && (
        <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2 animate-fade-in font-mono text-xs">
          <div className="flex items-center justify-between text-slate-400 border-b border-slate-800/80 pb-2">
            <span className="text-indigo-400 font-semibold">Java 17 • RecurringSettlementEngine.java</span>
            <span className="text-[10px] text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20">
              Distributed Mutex Protected
            </span>
          </div>
          <pre className="text-slate-300 text-[11px] overflow-x-auto p-2 bg-slate-900/60 rounded-lg">
{`@Scheduled(cron = "0 0 0 1 * ?") // 1st of every month at midnight UTC
@SchedulerLock(name = "recurring_settlement_worker", lockAtMostFor = "15m", lockAtLeastFor = "30s")
public void processScheduledCorporateSubscriptions() {
    RLock lock = redissonClient.getFairLock("lock:recurring:settlements");
    if (lock.tryLock(5, 300, TimeUnit.SECONDS)) {
        try {
            subscriptionRepository.findAllActive().forEach(sub -> {
                paymentSagaOrchestrator.dispatchScheduledDisbursement(sub);
            });
        } finally {
            lock.unlock();
        }
    }
}`}
          </pre>
        </div>
      )}

      {/* Execution Alert Toast */}
      {lastExecutedAlert && (
        <div className={`p-3.5 rounded-xl border text-xs flex items-center justify-between animate-fade-in ${
          lastExecutedAlert.type === 'success'
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
            : 'bg-rose-500/10 border-rose-500/30 text-rose-300'
        }`}>
          <div className="flex items-center space-x-2">
            {lastExecutedAlert.type === 'success' ? (
              <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" />
            ) : (
              <AlertCircle className="w-4 h-4 text-rose-400 flex-shrink-0" />
            )}
            <span>{lastExecutedAlert.message}</span>
          </div>
          {lastExecutedAlert.type === 'success' && (
            <span className="font-mono text-[10px] bg-emerald-500/20 px-2 py-0.5 rounded text-white ml-2 flex-shrink-0">
              {lastExecutedAlert.txId}
            </span>
          )}
        </div>
      )}

      {/* Subscription Cards List */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {subscriptions.map((sub) => {
          const isSimulating = simulatingId === sub.id;
          return (
            <div
              key={sub.id}
              className="bg-slate-950/60 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-3 relative overflow-hidden"
            >
              {/* Card Header */}
              <div className="flex items-start justify-between">
                <div className="flex items-center space-x-3">
                  <div className="w-10 h-10 rounded-xl bg-slate-900 border border-slate-800 flex items-center justify-center text-lg shadow-inner">
                    {sub.icon}
                  </div>
                  <div>
                    <h4 className="text-sm font-semibold text-white tracking-tight">
                      {sub.service}
                    </h4>
                    <p className="text-[11px] text-slate-400 font-mono">
                      {sub.category} • <span className="text-indigo-400">{sub.cadence}</span>
                    </p>
                  </div>
                </div>

                <div className="flex items-center space-x-2">
                  <span className={`text-[10px] font-mono px-2 py-0.5 rounded-full border ${
                    sub.status === 'ACTIVE'
                      ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-400'
                      : 'bg-amber-500/10 border-amber-500/30 text-amber-400'
                  }`}>
                    {sub.status}
                  </span>
                </div>
              </div>

              {/* Amount & Cadence Details */}
              <div className="bg-slate-900/80 p-3 rounded-lg border border-slate-800/80 flex items-center justify-between text-xs">
                <div>
                  <span className="text-slate-400 text-[10px] uppercase font-mono block">Debit Amount</span>
                  <div className="text-sm font-bold text-white font-mono mt-0.5">
                    ₹{sub.amountInr.toLocaleString('en-IN')}{' '}
                    <span className="text-xs text-slate-400 font-normal">(${sub.amountUsd.toFixed(2)})</span>
                  </div>
                </div>

                <div className="text-right">
                  <span className="text-slate-400 text-[10px] uppercase font-mono block">Cron Expression</span>
                  <div className="font-mono text-indigo-300 text-[11px] mt-0.5 bg-indigo-500/10 px-2 py-0.5 rounded border border-indigo-500/20 inline-block">
                    {sub.cron}
                  </div>
                </div>
              </div>

              {/* Timing & Action Row */}
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-1 text-xs">
                <div className="flex items-center space-x-2 text-slate-400 text-[11px] font-mono">
                  <Clock className="w-3.5 h-3.5 text-indigo-400" />
                  <span>Next due: <span className="text-slate-200">{sub.nextDue}</span> ({sub.daysLeft}d left)</span>
                </div>

                <div className="flex items-center space-x-2.5">
                  {/* Auto-debit toggle */}
                  <button
                    onClick={() => toggleAutoDebit(sub.id)}
                    className={`text-[11px] px-2.5 py-1 rounded-lg border transition-all ${
                      sub.autoDebit
                        ? 'bg-slate-800 text-slate-300 border-slate-700 hover:bg-slate-750'
                        : 'bg-amber-500/10 text-amber-300 border-amber-500/30 hover:bg-amber-500/20'
                    }`}
                  >
                    {sub.autoDebit ? 'Auto-Debit On' : 'Paused'}
                  </button>

                  {/* Simulate Cron Execution */}
                  <button
                    onClick={() => handleSimulateCycle(sub)}
                    disabled={isSimulating}
                    className="flex items-center space-x-1.5 px-3 py-1 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg font-medium text-xs transition-colors shadow-sm disabled:opacity-50"
                  >
                    {isSimulating ? (
                      <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                    ) : (
                      <Play className="w-3.5 h-3.5 fill-current" />
                    )}
                    <span>Simulate Execution</span>
                  </button>
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
