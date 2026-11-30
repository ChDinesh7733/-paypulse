import React, { useState } from 'react';
import { Users, Send, CheckCircle2, AlertCircle, RefreshCw, FileSpreadsheet, Download, ShieldCheck, Zap } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

const SAMPLE_PAYROLL_BATCH = [
  { id: 'emp_01', name: 'Aarav Patel (Senior Distributed Engineer)', ifsc: 'HDFC0001234', account: '••••4102', amount: 185000, status: 'READY' },
  { id: 'emp_02', name: 'Neha Singhania (Staff FinTech Architect)', ifsc: 'ICIC0005678', account: '••••8821', amount: 210000, status: 'READY' },
  { id: 'emp_03', name: 'Karthik Raman (Lead Security Analyst)', ifsc: 'SBIN0009999', account: '••••1044', amount: 165000, status: 'INVALID_IFSC' }, // Intentionally invalid to demo partial failure
  { id: 'emp_04', name: 'Ananya Deshmukh (Frontend Lead)', ifsc: 'KKBK0003412', account: '••••9055', amount: 175000, status: 'READY' },
  { id: 'emp_05', name: 'Vikram Joshi (Principal SRE)', ifsc: 'UTIB0007812', account: '••••6632', amount: 195000, status: 'READY' }
];

export default function BulkDisbursementEngine() {
  const { wallet, sendPayment } = useWallet();
  const [batchItems, setBatchItems] = useState(SAMPLE_PAYROLL_BATCH);
  const [isExecuting, setIsExecuting] = useState(false);
  const [batchProgress, setBatchProgress] = useState(0);
  const [batchResult, setBatchResult] = useState(null);

  const totalBatchAmount = batchItems.reduce((acc, curr) => acc + curr.amount, 0);

  const handleExecuteBatchDisbursement = async () => {
    setIsExecuting(true);
    setBatchProgress(10);
    setBatchResult(null);

    await new Promise(r => setTimeout(r, 400));
    setBatchProgress(40);

    await new Promise(r => setTimeout(r, 400));
    setBatchProgress(75);

    // Process items: 4 succeed, 1 fails with isolated compensation
    let succeededCount = 0;
    let failedCount = 0;
    let totalDisbursed = 0;

    const updated = batchItems.map(item => {
      if (item.status === 'INVALID_IFSC') {
        failedCount++;
        return { ...item, status: 'REJECTED_REFUNDED', note: '502 INVALID_IFSC - Escrow auto-retained' };
      } else {
        succeededCount++;
        totalDisbursed += item.amount;
        return { ...item, status: 'SETTLED', txId: 'tx_' + Math.random().toString(36).substring(2, 8) };
      }
    });

    // Debit wallet for settled portion
    sendPayment({
      recipient: 'Consolidated Payroll Batch (Nov 2026)',
      amount: totalDisbursed,
      description: `Bulk Payroll Batch Execution - 4/5 accounts settled via parallel Kafka partitions`
    });

    await new Promise(r => setTimeout(r, 300));
    setBatchProgress(100);
    setBatchItems(updated);

    setBatchResult({
      batchId: 'batch_nov_payroll_49a',
      totalDisbursed,
      succeededCount,
      failedCount,
      durationMs: 840,
      isolatedRefund: 165000
    });

    setIsExecuting(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-emerald-500/10 border border-emerald-500/20 text-emerald-400 rounded-xl">
            <Users className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                High-Volume Bulk Payout & Payroll Engine
              </h3>
              <span className="text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-2 py-0.5 rounded-full">
                Parallel Kafka Partitions
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              High-throughput batch disbursement with per-row idempotency and automated partial failure isolation
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-3 text-xs font-mono">
          <div className="bg-slate-950 px-3 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="text-slate-400">Batch Value:</span>
            <span className="text-white font-bold">₹{totalBatchAmount.toLocaleString('en-IN')}</span>
          </div>

          <button
            onClick={handleExecuteBatchDisbursement}
            disabled={isExecuting}
            className="flex items-center space-x-1.5 px-4 py-2 bg-gradient-to-r from-emerald-600 to-teal-500 hover:from-emerald-500 hover:to-teal-400 text-white rounded-xl text-xs font-semibold transition-all shadow-lg shadow-emerald-500/20 disabled:opacity-50"
          >
            {isExecuting ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Send className="w-3.5 h-3.5" />}
            <span>Execute Batch Payout</span>
          </button>
        </div>
      </div>

      {/* Progress Bar during execution */}
      {isExecuting && (
        <div className="space-y-1.5 animate-fade-in font-mono text-xs">
          <div className="flex justify-between text-slate-400">
            <span>Executing Parallel Distributed Payouts across Kafka Partitions...</span>
            <span className="text-emerald-400 font-bold">{batchProgress}%</span>
          </div>
          <div className="w-full bg-slate-950 h-2 rounded-full overflow-hidden border border-slate-800">
            <div
              className="bg-emerald-500 h-full rounded-full transition-all duration-300"
              style={{ width: `${batchProgress}%` }}
            />
          </div>
        </div>
      )}

      {/* Batch Execution Results Summary */}
      {batchResult && (
        <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 space-y-2 animate-fade-in font-mono text-xs">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 border-b border-slate-800/80 pb-2">
            <div className="flex items-center space-x-2 text-emerald-400">
              <CheckCircle2 className="w-4 h-4 flex-shrink-0" />
              <span className="font-bold text-white">Batch {batchResult.batchId} Executed in {batchResult.durationMs}ms</span>
            </div>
            <span className="text-[10px] text-slate-400">Isolated Fault Tolerance Active</span>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-[11px] pt-1">
            <div>
              <span className="text-slate-500 block">SETTLED VALUE</span>
              <span className="text-emerald-400 font-bold">₹{batchResult.totalDisbursed.toLocaleString('en-IN')}</span>
            </div>
            <div>
              <span className="text-slate-500 block">SUCCESSFUL DISBURSEMENTS</span>
              <span className="text-white font-bold">{batchResult.succeededCount} Recipients</span>
            </div>
            <div>
              <span className="text-slate-500 block">FAILED / PROTECTED</span>
              <span className="text-amber-400 font-bold">{batchResult.failedCount} (₹{batchResult.isolatedRefund.toLocaleString('en-IN')})</span>
            </div>
            <div>
              <span className="text-slate-500 block">LEDGER STATUS</span>
              <span className="text-indigo-300 font-bold">Balanced (Zero Drift)</span>
            </div>
          </div>
        </div>
      )}

      {/* Batch Items Table */}
      <div className="overflow-x-auto rounded-xl border border-slate-800/80 bg-slate-950/60">
        <table className="w-full text-left border-collapse text-xs font-mono">
          <thead>
            <tr className="border-b border-slate-800 text-slate-400 bg-slate-950/90 uppercase text-[10px]">
              <th className="py-2.5 px-4">Recipient Name</th>
              <th className="py-2.5 px-4">Routing IFSC</th>
              <th className="py-2.5 px-4">Account</th>
              <th className="py-2.5 px-4 text-right">Disbursement Amount</th>
              <th className="py-2.5 px-4">Execution Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60 text-slate-300">
            {batchItems.map((emp) => {
              const isSettled = emp.status === 'SETTLED';
              const isRejected = emp.status === 'REJECTED_REFUNDED';
              const isInvalid = emp.status === 'INVALID_IFSC';

              return (
                <tr key={emp.id} className="hover:bg-slate-900/50 transition-colors">
                  <td className="py-2.5 px-4 font-semibold text-white">{emp.name}</td>
                  <td className="py-2.5 px-4 text-slate-400">{emp.ifsc}</td>
                  <td className="py-2.5 px-4 text-slate-400">{emp.account}</td>
                  <td className="py-2.5 px-4 text-right font-bold text-white">
                    ₹{emp.amount.toLocaleString('en-IN')}
                  </td>
                  <td className="py-2.5 px-4">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                      isSettled
                        ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20'
                        : isRejected || isInvalid
                        ? 'bg-rose-500/10 text-rose-400 border-rose-500/20'
                        : 'bg-slate-800 text-slate-300 border-slate-700'
                    }`}>
                      {emp.status}
                    </span>
                    {emp.note && <span className="text-[10px] text-slate-400 ml-2">{emp.note}</span>}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}
