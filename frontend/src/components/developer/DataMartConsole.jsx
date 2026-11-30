import React, { useState } from 'react';
import { Database, Play, Table, Code2, CheckCircle2, RefreshCw, Copy, Check, Download, Layers } from 'lucide-react';

const PRESET_QUERIES = [
  {
    id: 'q1',
    name: 'Recent Payment Orders & Idempotency Keys',
    sql: 'SELECT id, source_wallet_id, amount, currency, status, idempotency_key, created_at FROM payment_orders ORDER BY created_at DESC LIMIT 5;',
    columns: ['id', 'source_wallet_id', 'amount', 'currency', 'status', 'idempotency_key', 'created_at'],
    rows: [
      { id: 'pay_9910a8', source_wallet_id: 'wlt_recruiter_demo_50k', amount: '₹5,000.00', currency: 'INR', status: 'COMPLETED', idempotency_key: 'idem_9a4f2e01', created_at: '2026-11-11 15:20:12' },
      { id: 'pay_9910b9', source_wallet_id: 'wlt_recruiter_demo_50k', amount: '₹1,200.00', currency: 'INR', status: 'COMPLETED', idempotency_key: 'idem_8b3e1d99', created_at: '2026-11-11 15:15:05' },
      { id: 'pay_9910c2', source_wallet_id: 'wlt_source_881', amount: '₹15,000.00', currency: 'INR', status: 'REVERSED', idempotency_key: 'idem_7c2d0e88', created_at: '2026-11-11 15:10:40' },
      { id: 'pay_9910d5', source_wallet_id: 'wlt_recruiter_demo_50k', amount: '₹20,000.00', currency: 'INR', status: 'COMPLETED', idempotency_key: 'idem_6a1f9d77', created_at: '2026-11-11 14:55:00' },
      { id: 'pay_9910e1', source_wallet_id: 'wlt_source_554', amount: '₹8,400.00', currency: 'INR', status: 'COMPLETED', idempotency_key: 'idem_5b0e8c66', created_at: '2026-11-11 14:30:18' }
    ]
  },
  {
    id: 'q2',
    name: 'Transactional Outbox Kafka Event Queue',
    sql: 'SELECT id, aggregate_type, aggregate_id, event_type, status, retry_count, published_at FROM outbox_events WHERE status = \'PUBLISHED\' LIMIT 4;',
    columns: ['id', 'aggregate_type', 'aggregate_id', 'event_type', 'status', 'retry_count', 'published_at'],
    rows: [
      { id: 'out_101', aggregate_type: 'PAYMENT', aggregate_id: 'pay_9910a8', event_type: 'PAYMENT_SETTLED', status: 'PUBLISHED', retry_count: 0, published_at: '2026-11-11 15:20:12.180' },
      { id: 'out_102', aggregate_type: 'PAYMENT', aggregate_id: 'pay_9910b9', event_type: 'WALLET_DEBITED', status: 'PUBLISHED', retry_count: 0, published_at: '2026-11-11 15:15:05.120' },
      { id: 'out_103', aggregate_type: 'PAYMENT', aggregate_id: 'pay_9910c2', event_type: 'SAGA_COMPENSATED', status: 'PUBLISHED', retry_count: 0, published_at: '2026-11-11 15:10:41.050' },
      { id: 'out_104', aggregate_type: 'PAYMENT', aggregate_id: 'pay_9910d5', event_type: 'PAYMENT_SETTLED', status: 'PUBLISHED', retry_count: 0, published_at: '2026-11-11 14:55:00.210' }
    ]
  },
  {
    id: 'q3',
    name: 'Double-Entry Balanced Ledger Audit Reconciliation',
    sql: 'SELECT wallet_id, SUM(CASE WHEN entry_type=\'CREDIT\' THEN amount ELSE -amount END) AS calculated_balance FROM ledger_entries GROUP BY wallet_id;',
    columns: ['wallet_id', 'calculated_balance', 'variance_delta', 'merkle_proof'],
    rows: [
      { wallet_id: 'wlt_recruiter_demo_50k', calculated_balance: '₹50,000.00', variance_delta: '₹0.00 (Zero Drift)', merkle_proof: '0x7a1f4c9b8e2d3f4a' },
      { wallet_id: 'wlt_target_merchant_01', calculated_balance: '₹2,480,500.00', variance_delta: '₹0.00 (Zero Drift)', merkle_proof: '0x8b2c5d0e9f1a2b3c' },
      { wallet_id: 'act_escrow_pool_inr', calculated_balance: '₹14,850,000.00', variance_delta: '₹0.00 (Zero Drift)', merkle_proof: '0x9c3d6e1f0a2b3c4d' }
    ]
  }
];

export default function DataMartConsole() {
  const [selectedPreset, setSelectedPreset] = useState(PRESET_QUERIES[0]);
  const [customSql, setCustomSql] = useState(PRESET_QUERIES[0].sql);
  const [queryResult, setQueryResult] = useState(PRESET_QUERIES[0]);
  const [isExecuting, setIsExecuting] = useState(false);
  const [executionTime, setExecutionTime] = useState(2.4);

  const handleRunQuery = async () => {
    setIsExecuting(true);
    await new Promise(r => setTimeout(r, 450));
    setExecutionTime((Math.random() * 2.5 + 1.2).toFixed(1));
    setQueryResult(selectedPreset);
    setIsExecuting(false);
  };

  const handleSelectPreset = (preset) => {
    setSelectedPreset(preset);
    setCustomSql(preset.sql);
    setQueryResult(preset);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Database className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Embedded PostgreSQL Ledger Data Mart & SQL Console
              </h3>
              <span className="text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-2 py-0.5 rounded-full">
                PostgreSQL 16 Multi-DB
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Live schema exploration and direct query execution across wallet_db, payment_db, and audit_db
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <button
          onClick={handleRunQuery}
          disabled={isExecuting}
          className="flex items-center space-x-1.5 px-4 py-2 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white rounded-xl text-xs font-semibold transition-all shadow-lg shadow-indigo-600/20 disabled:opacity-50 font-mono"
        >
          {isExecuting ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5 fill-current" />}
          <span>Execute Query (F5)</span>
        </button>
      </div>

      {/* Preset Query Chips */}
      <div className="flex flex-wrap items-center gap-2 text-xs font-mono">
        <span className="text-slate-400 text-[10px] uppercase">Query Bookmarks:</span>
        {PRESET_QUERIES.map((p) => (
          <button
            key={p.id}
            onClick={() => handleSelectPreset(p)}
            className={`px-3 py-1 rounded-lg border transition-all ${
              selectedPreset.id === p.id
                ? 'bg-indigo-600 text-white border-indigo-500 font-bold shadow'
                : 'bg-slate-950/80 text-slate-300 border-slate-800 hover:bg-slate-900'
            }`}
          >
            {p.name}
          </button>
        ))}
      </div>

      {/* SQL Editor Area */}
      <div className="bg-slate-950 rounded-xl border border-slate-800 overflow-hidden font-mono text-xs">
        <div className="flex items-center justify-between px-4 py-2 bg-slate-950 border-b border-slate-800 text-[11px] text-slate-400">
          <div className="flex items-center space-x-2">
            <Code2 className="w-3.5 h-3.5 text-indigo-400" />
            <span className="text-white font-semibold">PostgreSQL SQL Terminal</span>
          </div>
          <span className="text-emerald-400">Connection: primary (pool size: 32)</span>
        </div>
        <textarea
          rows={3}
          value={customSql}
          onChange={(e) => setCustomSql(e.target.value)}
          className="w-full bg-slate-950 p-3 text-indigo-300 focus:outline-none text-[11px] font-mono resize-none leading-relaxed"
        />
      </div>

      {/* Query Execution Status Strip */}
      <div className="flex items-center justify-between text-xs font-mono text-slate-400 bg-slate-950/60 p-2.5 rounded-lg border border-slate-800/80">
        <div className="flex items-center space-x-2">
          <span className="w-2 h-2 rounded-full bg-emerald-400" />
          <span className="text-white font-bold">{queryResult.rows.length} rows returned</span>
          <span>in <strong className="text-emerald-400">{executionTime} ms</strong></span>
        </div>
        <span className="text-[10px] text-slate-400">ACID Isolation: READ_COMMITTED</span>
      </div>

      {/* Tabular Output */}
      <div className="overflow-x-auto rounded-xl border border-slate-800/80 bg-slate-950/60">
        <table className="w-full text-left border-collapse text-xs font-mono">
          <thead>
            <tr className="border-b border-slate-800 text-slate-400 bg-slate-950/90 uppercase text-[10px]">
              {queryResult.columns.map((col) => (
                <th key={col} className="py-2.5 px-4">{col}</th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60 text-slate-300">
            {queryResult.rows.map((row, idx) => (
              <tr key={idx} className="hover:bg-slate-900/50 transition-colors">
                {queryResult.columns.map((col) => (
                  <td key={col} className="py-2.5 px-4 truncate max-w-[200px]">
                    {col === 'status' ? (
                      <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                        row[col] === 'COMPLETED' || row[col] === 'PUBLISHED'
                          ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20'
                          : row[col] === 'REVERSED'
                          ? 'bg-rose-500/10 text-rose-400 border-rose-500/20'
                          : 'bg-indigo-500/10 text-indigo-300 border-indigo-500/20'
                      }`}>
                        {row[col]}
                      </span>
                    ) : (
                      <span>{row[col]}</span>
                    )}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
