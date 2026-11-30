import React, { useState } from 'react';
import { 
  Database, Table, Key, ShieldCheck, Zap, Copy, Check, 
  ArrowRight, Layers, FileCode, CheckCircle2, Lock, GitBranch
} from 'lucide-react';

const TABLES = [
  {
    id: 'wallets',
    name: 'wallets',
    database: 'wallet_db',
    description: 'Multi-currency ledger accounts with optimistic locking version tokens.',
    rowsApprox: '2,480,000',
    primaryKey: 'id (UUID)',
    columns: [
      { name: 'id', type: 'UUID', constraint: 'PRIMARY KEY', defaultVal: 'gen_random_uuid()', purpose: 'Globally unique account identifier' },
      { name: 'user_id', type: 'UUID', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Owner identity reference' },
      { name: 'currency', type: 'VARCHAR(3)', constraint: 'NOT NULL, CHECK (ISO-3)', defaultVal: "'INR'", purpose: 'Settlement fiat denomination' },
      { name: 'balance', type: 'NUMERIC(19,4)', constraint: 'NOT NULL, CHECK (>= 0)', defaultVal: '0.0000', purpose: 'Available liquidity pool' },
      { name: 'status', type: 'VARCHAR(20)', constraint: 'NOT NULL, CHECK', defaultVal: "'ACTIVE'", purpose: 'Account state (ACTIVE, FROZEN)' },
      { name: 'version', type: 'BIGINT', constraint: 'NOT NULL (@Version)', defaultVal: '0', purpose: 'Optimistic concurrency fencing token' },
      { name: 'created_at', type: 'TIMESTAMPTZ', constraint: 'NOT NULL', defaultVal: 'CURRENT_TIMESTAMP', purpose: 'Account provisioning timestamp' }
    ],
    indexes: [
      { name: 'idx_wallets_user_id', columns: 'user_id', type: 'B-Tree', note: 'Fast owner lookup' },
      { name: 'idx_wallets_status', columns: 'status', type: 'Partial B-Tree', note: "WHERE status = 'ACTIVE'" }
    ]
  },
  {
    id: 'ledger_entries',
    name: 'ledger_entries',
    database: 'wallet_db',
    description: 'Append-only double-entry bookkeeping journal legs with SHA-256 Merkle leaf hashes.',
    rowsApprox: '14,920,000',
    primaryKey: 'id (UUID)',
    columns: [
      { name: 'id', type: 'UUID', constraint: 'PRIMARY KEY', defaultVal: 'gen_random_uuid()', purpose: 'Unique journal leg identifier' },
      { name: 'transaction_id', type: 'UUID', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Distributed payment correlation ID' },
      { name: 'wallet_id', type: 'UUID', constraint: 'REFERENCES wallets(id)', defaultVal: '—', purpose: 'Target account being debited/credited' },
      { name: 'entry_type', type: 'VARCHAR(6)', constraint: "CHECK ('DEBIT', 'CREDIT')", defaultVal: '—', purpose: 'Double-entry leg classification' },
      { name: 'amount', type: 'NUMERIC(19,4)', constraint: 'CHECK (> 0)', defaultVal: '—', purpose: 'Leg monetary volume' },
      { name: 'balance_after', type: 'NUMERIC(19,4)', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Point-in-time balance snapshot' },
      { name: 'merkle_leaf_hash', type: 'VARCHAR(64)', constraint: 'NOT NULL (SHA-256)', defaultVal: '—', purpose: 'Cryptographic tamper-evidence digest' },
      { name: 'created_at', type: 'TIMESTAMPTZ', constraint: 'NOT NULL', defaultVal: 'CURRENT_TIMESTAMP', purpose: 'Audit timestamp' }
    ],
    indexes: [
      { name: 'idx_ledger_transaction_id', columns: 'transaction_id', type: 'B-Tree', note: 'Zero-sum pair reconciliation' },
      { name: 'idx_ledger_wallet_created', columns: 'wallet_id, created_at DESC', type: 'Composite B-Tree', note: 'Historical state reconstruction' },
      { name: 'idx_ledger_merkle_hash', columns: 'merkle_leaf_hash', type: 'Hash Index', note: 'Tamper-verification lookup' }
    ]
  },
  {
    id: 'payment_orders',
    name: 'payment_orders',
    database: 'payment_db',
    description: 'Saga state machine tracking distributed payment lifecycle.',
    rowsApprox: '7,460,000',
    primaryKey: 'id (UUID)',
    columns: [
      { name: 'id', type: 'UUID', constraint: 'PRIMARY KEY', defaultVal: 'gen_random_uuid()', purpose: 'Payment order UUID' },
      { name: 'idempotency_key', type: 'VARCHAR(128)', constraint: 'NOT NULL UNIQUE', defaultVal: '—', purpose: 'Client token preventing double-charging' },
      { name: 'source_wallet_id', type: 'UUID', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Payer account' },
      { name: 'target_wallet_id', type: 'UUID', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Payee account' },
      { name: 'amount', type: 'NUMERIC(19,4)', constraint: 'CHECK (> 0)', defaultVal: '—', purpose: 'Settlement amount' },
      { name: 'status', type: 'VARCHAR(32)', constraint: 'CHECK (Status)', defaultVal: "'PENDING'", purpose: 'Saga state machine' },
      { name: 'saga_step', type: 'VARCHAR(64)', constraint: 'NOT NULL', defaultVal: "'INITIATED'", purpose: 'Current forward/rollback step' }
    ],
    indexes: [
      { name: 'idx_payment_idempotency_key', columns: 'idempotency_key', type: 'Unique B-Tree', note: 'Instant duplicate check (0.8ms)' },
      { name: 'idx_payment_source_wallet', columns: 'source_wallet_id, created_at DESC', type: 'Composite B-Tree', note: 'Customer order history' }
    ]
  },
  {
    id: 'outbox_events',
    name: 'outbox_events',
    database: 'payment_db',
    description: 'Transactional Outbox resolving the dual-write problem between PostgreSQL and Apache Kafka.',
    rowsApprox: '34,000 (Active)',
    primaryKey: 'id (UUID)',
    columns: [
      { name: 'id', type: 'UUID', constraint: 'PRIMARY KEY', defaultVal: 'gen_random_uuid()', purpose: 'Outbox event UUID' },
      { name: 'aggregate_type', type: 'VARCHAR(64)', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Aggregate root (e.g. PAYMENT)' },
      { name: 'aggregate_id', type: 'UUID', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Target entity UUID' },
      { name: 'event_type', type: 'VARCHAR(64)', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Domain event name' },
      { name: 'payload', type: 'JSONB', constraint: 'NOT NULL', defaultVal: '—', purpose: 'Serialized event payload' },
      { name: 'status', type: 'VARCHAR(20)', constraint: "CHECK ('PENDING', 'PROCESSED')", defaultVal: "'PENDING'", purpose: 'Relay status' }
    ],
    indexes: [
      { name: 'idx_outbox_pending_poll', columns: 'created_at ASC', type: 'Partial B-Tree', note: "WHERE status = 'PENDING' (Zero table scan)" }
    ]
  }
];

export default function DatabaseSchemaStudio() {
  const [selectedTableId, setSelectedTableId] = useState('wallets');
  const [copied, setCopied] = useState(false);

  const activeTable = TABLES.find(t => t.id === selectedTableId) || TABLES[0];

  const handleCopyDdl = () => {
    navigator.clipboard?.writeText(`-- PayPulse PostgreSQL FinTech Schema DDL\n-- Table: ${activeTable.name}\n\nSELECT * FROM information_schema.tables WHERE table_name = '${activeTable.name}';`);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 shadow-xl relative font-sans">
      {/* Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-gradient-to-tr from-blue-600 to-indigo-600 text-white rounded-xl shadow-lg">
            <Database className="w-6 h-6 text-white" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">FinTech Relational Schema & ERD Studio</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-blue-950 text-blue-300 border border-blue-700/50">
                PostgreSQL 15
              </span>
            </div>
            <p className="text-xs text-slate-400">
              ACID normalized schemas with append-only immutability triggers, partial outbox indexes, and optimistic versioning
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2">
          <button
            onClick={handleCopyDdl}
            className="flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-mono transition-all"
          >
            {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5 text-slate-400" />}
            <span>{copied ? 'Copied DDL' : 'Export DDL Script'}</span>
          </button>
        </div>
      </div>

      {/* Visual Entity-Relationship Map Ribbon */}
      <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-4 space-y-3">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-white flex items-center space-x-1.5 font-mono">
            <GitBranch className="w-3.5 h-3.5 text-blue-400" />
            <span>Entity Relationship Topology (Cross-Database Microservice Contracts):</span>
          </span>
          <span className="text-slate-400 font-mono text-[11px]">ACID READ_COMMITTED</span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 text-xs font-mono">
          <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800 space-y-1">
            <div className="text-blue-400 font-bold flex items-center justify-between">
              <span>wallets</span>
              <span className="text-[10px] text-slate-500">1</span>
            </div>
            <div className="text-[11px] text-slate-400">Owner balance & @Version</div>
            <div className="text-[10px] text-emerald-400">1 : N with ledger_entries</div>
          </div>

          <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800 space-y-1">
            <div className="text-emerald-400 font-bold flex items-center justify-between">
              <span>ledger_entries</span>
              <span className="text-[10px] text-slate-500">N</span>
            </div>
            <div className="text-[11px] text-slate-400">Append-only DR/CR journal</div>
            <div className="text-[10px] text-amber-400">Zero-Sum ΣDR - ΣCR = 0</div>
          </div>

          <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800 space-y-1">
            <div className="text-cyan-400 font-bold flex items-center justify-between">
              <span>payment_orders</span>
              <span className="text-[10px] text-slate-500">1</span>
            </div>
            <div className="text-[11px] text-slate-400">Idempotency & Saga status</div>
            <div className="text-[10px] text-blue-400">1 : 1 with outbox_events</div>
          </div>

          <div className="p-3 rounded-lg bg-slate-900/80 border border-slate-800 space-y-1">
            <div className="text-purple-400 font-bold flex items-center justify-between">
              <span>outbox_events</span>
              <span className="text-[10px] text-slate-500">1</span>
            </div>
            <div className="text-[11px] text-slate-400">Transactional outbox queue</div>
            <div className="text-[10px] text-rose-400">Relayed to Kafka KRaft</div>
          </div>
        </div>
      </div>

      {/* Table Selection Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-800 pb-2">
        {TABLES.map((tbl) => (
          <button
            key={tbl.id}
            onClick={() => setSelectedTableId(tbl.id)}
            className={`px-3.5 py-1.5 rounded-lg border text-xs font-mono font-medium transition-all ${
              selectedTableId === tbl.id
                ? 'bg-blue-950/80 border-blue-500 text-blue-200 font-bold shadow-md shadow-blue-500/20'
                : 'bg-slate-950/50 border-slate-800 text-slate-400 hover:text-white hover:border-slate-700'
            }`}
          >
            <span>{tbl.name}</span>
            <span className="ml-1.5 text-[10px] text-slate-500">({tbl.database})</span>
          </button>
        ))}
      </div>

      {/* Active Table Schema Explorer */}
      <div className="bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-4">
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 border-b border-slate-800/60 pb-3">
          <div>
            <div className="text-sm font-bold text-white font-mono flex items-center space-x-2">
              <span>TABLE: {activeTable.name}</span>
              <span className="text-xs text-slate-400 font-normal">in database [{activeTable.database}]</span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">{activeTable.description}</p>
          </div>
          <div className="text-right text-xs font-mono">
            <span className="text-slate-400">Approximate Rows: </span>
            <span className="text-blue-400 font-bold">{activeTable.rowsApprox}</span>
          </div>
        </div>

        {/* Columns Explorer Table */}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead className="bg-slate-900/60 text-slate-400 text-[11px] uppercase border-b border-slate-800">
              <tr>
                <th className="py-2.5 px-3">Column Name</th>
                <th className="py-2.5 px-3">Data Type</th>
                <th className="py-2.5 px-3">Constraints</th>
                <th className="py-2.5 px-3">Default</th>
                <th className="py-2.5 px-3">Architectural Purpose</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 text-slate-300">
              {activeTable.columns.map((col, idx) => (
                <tr key={idx} className="hover:bg-slate-900/30 transition-colors">
                  <td className="py-2.5 px-3 font-bold text-white flex items-center space-x-1.5">
                    {col.constraint.includes('PRIMARY') && <Key className="w-3.5 h-3.5 text-amber-400" />}
                    <span>{col.name}</span>
                  </td>
                  <td className="py-2.5 px-3 text-cyan-300 font-semibold">{col.type}</td>
                  <td className="py-2.5 px-3">
                    <span className={`px-1.5 py-0.5 rounded text-[10px] font-mono ${
                      col.constraint.includes('PRIMARY') 
                        ? 'bg-amber-950 text-amber-300 border border-amber-600/40' 
                        : col.constraint.includes('CHECK') || col.constraint.includes('@Version')
                        ? 'bg-indigo-950 text-indigo-300 border border-indigo-600/40'
                        : 'bg-slate-800 text-slate-400'
                    }`}>
                      {col.constraint}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-slate-400">{col.defaultVal}</td>
                  <td className="py-2.5 px-3 text-slate-300 font-sans text-[11px]">{col.purpose}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Indexes Box */}
        <div className="pt-2 border-t border-slate-800/60 space-y-2">
          <div className="text-[11px] font-mono font-semibold uppercase text-slate-400 tracking-wider">
            High-Throughput Indexing Strategy:
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2 text-xs font-mono">
            {activeTable.indexes.map((idx, i) => (
              <div key={i} className="p-2.5 rounded-lg bg-slate-900/60 border border-slate-800 space-y-1">
                <div className="flex items-center justify-between text-indigo-300 font-bold">
                  <span>{idx.name}</span>
                  <span className="text-[10px] text-slate-400 bg-slate-800 px-1.5 py-0.5 rounded">{idx.type}</span>
                </div>
                <div className="text-[11px] text-slate-300">Columns: {idx.columns}</div>
                <div className="text-[10px] text-emerald-400">{idx.note}</div>
              </div>
            ))}
          </div>
        </div>

        {/* Append-Only Trigger Seal (if ledger_entries) */}
        {activeTable.id === 'ledger_entries' && (
          <div className="p-3.5 rounded-xl bg-emerald-950/20 border border-emerald-500/30 text-xs text-emerald-300 flex items-start space-x-3 font-mono">
            <Lock className="w-5 h-5 text-emerald-400 mt-0.5 shrink-0" />
            <div>
              <div className="font-bold text-white uppercase tracking-wider">
                PostgreSQL Trigger trg_ledger_no_mutation Active
              </div>
              <p className="text-[11px] text-emerald-200/90 font-sans mt-0.5">
                BEFORE UPDATE OR DELETE ON ledger_entries triggers PL/pgSQL exception. 
                Guarantees SOX and RBI regulatory compliance through database-enforced immutability.
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
