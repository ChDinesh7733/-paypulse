import React, { useState, useMemo } from 'react';
import { 
  Terminal, 
  Search, 
  Filter, 
  Copy, 
  Check, 
  Trash2, 
  ShieldCheck, 
  AlertTriangle, 
  Info, 
  CheckCircle2, 
  Layers, 
  ExternalLink,
  ChevronDown,
  ChevronRight,
  Code2,
  RefreshCw,
  Zap,
  Activity
} from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

export default function SystemLogsStudio() {
  const { systemLogs, addSystemLog, clearSystemLogs } = useWallet();

  const [searchTerm, setSearchTerm] = useState('');
  const [selectedService, setSelectedService] = useState('ALL');
  const [selectedLevel, setSelectedLevel] = useState('ALL');
  const [expandedRowIndex, setExpandedRowIndex] = useState(null);
  const [copiedTraceId, setCopiedTraceId] = useState(null);
  const [copiedAll, setCopiedAll] = useState(false);

  // Available Services for Filter
  const SERVICES = [
    'ALL',
    'command-gateway',
    'rate-limiter',
    'policy-engine',
    'idempotency-filter',
    'maker-checker-gateway',
    'maker-checker-checker',
    'ledger-service',
    'outbox-worker',
    'instant-clearing-rail'
  ];

  // Available Levels for Filter
  const LEVELS = ['ALL', 'INFO', 'SECURITY', 'WARN', 'ERROR'];

  // Filtered Logs
  const filteredLogs = useMemo(() => {
    return systemLogs.filter((log) => {
      const matchService = selectedService === 'ALL' || log.service === selectedService;
      const matchLevel = selectedLevel === 'ALL' || log.level === selectedLevel;
      const matchSearch = !searchTerm || 
        log.msg.toLowerCase().includes(searchTerm.toLowerCase()) ||
        log.traceId.toLowerCase().includes(searchTerm.toLowerCase()) ||
        log.service.toLowerCase().includes(searchTerm.toLowerCase());
      return matchService && matchLevel && matchSearch;
    });
  }, [systemLogs, selectedService, selectedLevel, searchTerm]);

  // Statistics
  const stats = useMemo(() => {
    const total = systemLogs.length;
    const securityCount = systemLogs.filter(l => l.level === 'SECURITY').length;
    const warnCount = systemLogs.filter(l => l.level === 'WARN').length;
    const infoCount = systemLogs.filter(l => l.level === 'INFO').length;
    return { total, securityCount, warnCount, infoCount };
  }, [systemLogs]);

  const handleCopyTrace = (traceId, e) => {
    e.stopPropagation();
    navigator.clipboard?.writeText(traceId);
    setCopiedTraceId(traceId);
    setTimeout(() => setCopiedTraceId(null), 1800);
  };

  const handleCopyAll = () => {
    navigator.clipboard?.writeText(JSON.stringify(filteredLogs, null, 2));
    setCopiedAll(true);
    setTimeout(() => setCopiedAll(false), 2000);
  };

  const handleSimulateLogBurst = () => {
    const traceId = 'trc_' + Math.random().toString(36).substring(2, 9);
    addSystemLog({
      level: 'INFO',
      service: 'command-gateway',
      msg: 'Ingested simulated payment intent for ₹42,500.00 via ICICI VPA',
      traceId,
      metadata: { route: '/api/v1/payments/execute', rail: 'UPI_2.0' }
    });
    setTimeout(() => {
      addSystemLog({
        level: 'INFO',
        service: 'policy-engine',
        msg: 'Policy evaluated: Corridors and agent budget within threshold.',
        traceId,
        metadata: { verdict: 'APPROVED', riskScore: 0.12 }
      });
    }, 120);
    setTimeout(() => {
      addSystemLog({
        level: 'INFO',
        service: 'ledger-service',
        msg: 'Event PAYMENT_DEBITED appended to immutable ledger stream. 0 SQL UPDATEs.',
        traceId,
        metadata: { amount: 42500, stream: 'wallet:usr_demo' }
      });
    }, 280);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 rounded-xl bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
            <Terminal className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-bold text-white tracking-tight">Structured Logging & Distributed Tracing</h3>
              <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 font-semibold">
                OpenTelemetry / W3C TraceContext
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Enterprise Observability • Correlated Trace IDs across Gateway, Mutex, Policy & Ledger Microservices
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2 self-start sm:self-auto font-mono text-xs">
          <button
            onClick={handleSimulateLogBurst}
            className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white font-medium transition-all shadow-md shadow-indigo-600/20"
          >
            <Zap className="w-3.5 h-3.5 text-amber-300 fill-amber-300" />
            <span>Emit Test Trace</span>
          </button>

          <button
            onClick={handleCopyAll}
            className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white transition-all"
            title="Copy Filtered Logs as Formatted JSON"
          >
            {copiedAll ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5 text-slate-400" />}
            <span>{copiedAll ? 'Copied JSON' : 'Export JSON'}</span>
          </button>

          <button
            onClick={clearSystemLogs}
            className="p-1.5 rounded-xl bg-slate-800 hover:bg-rose-950/60 hover:text-rose-400 text-slate-400 transition-all border border-transparent hover:border-rose-500/30"
            title="Clear Log Buffer"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Metrics Row */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 font-mono text-xs">
        <div className="p-3 rounded-xl bg-slate-950/80 border border-slate-800/80">
          <span className="text-[10px] text-slate-400 block uppercase">Total Ingested Traces</span>
          <span className="text-base font-bold text-white">{stats.total} Logs</span>
        </div>
        <div className="p-3 rounded-xl bg-indigo-950/30 border border-indigo-500/20">
          <span className="text-[10px] text-indigo-400 block uppercase">INFO Commands</span>
          <span className="text-base font-bold text-indigo-300">{stats.infoCount} Spans</span>
        </div>
        <div className="p-3 rounded-xl bg-purple-950/30 border border-purple-500/20">
          <span className="text-[10px] text-purple-400 block uppercase">Dual-Control Audit</span>
          <span className="text-base font-bold text-purple-300">{stats.securityCount} Audits</span>
        </div>
        <div className="p-3 rounded-xl bg-amber-950/30 border border-amber-500/20">
          <span className="text-[10px] text-amber-400 block uppercase">Idempotency & Replays</span>
          <span className="text-base font-bold text-amber-300">{stats.warnCount} Replays</span>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-3 font-mono text-xs">
        <div className="relative">
          <Search className="w-3.5 h-3.5 absolute left-3 top-3 text-slate-500" />
          <input
            type="text"
            placeholder="Search by Trace ID, message, or keyword..."
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl pl-9 pr-3 py-2 text-white placeholder-slate-500 focus:outline-none transition-colors"
          />
        </div>

        <div className="flex items-center space-x-2">
          <label className="text-[11px] text-slate-400 uppercase">Service:</label>
          <select
            value={selectedService}
            onChange={(e) => setSelectedService(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3 py-2 text-slate-300 focus:outline-none"
          >
            {SERVICES.map((s) => (
              <option key={s} value={s}>{s === 'ALL' ? 'All Services' : s}</option>
            ))}
          </select>
        </div>

        <div className="flex items-center space-x-2">
          <label className="text-[11px] text-slate-400 uppercase">Level:</label>
          <select
            value={selectedLevel}
            onChange={(e) => setSelectedLevel(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3 py-2 text-slate-300 focus:outline-none"
          >
            {LEVELS.map((lvl) => (
              <option key={lvl} value={lvl}>{lvl === 'ALL' ? 'All Levels' : lvl}</option>
            ))}
          </select>
        </div>
      </div>

      {/* Logs Feed Container */}
      <div className="space-y-2">
        <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 px-1">
          <span>Active Log Stream ({filteredLogs.length} matching events)</span>
          <span className="text-slate-500">Click any row to inspect formatted JSON</span>
        </div>

        {filteredLogs.length === 0 ? (
          <div className="p-8 text-center bg-slate-950/60 border border-slate-800 rounded-xl text-slate-400 font-mono text-xs">
            No system log records match the current filter query.
          </div>
        ) : (
          <div className="space-y-1.5 max-h-[560px] overflow-y-auto pr-1">
            {filteredLogs.map((log, idx) => {
              const isExpanded = expandedRowIndex === idx;
              const isSecurity = log.level === 'SECURITY';
              const isWarn = log.level === 'WARN';
              const isError = log.level === 'ERROR';
              const isInfo = log.level === 'INFO';

              // Format time: 08:24:11.402
              let timeStr = log.timestamp;
              if (log.timestamp && log.timestamp.includes('T')) {
                timeStr = log.timestamp.slice(11, 23);
              }

              return (
                <div
                  key={idx}
                  className={`rounded-xl border transition-all cursor-pointer font-mono text-xs ${
                    isExpanded 
                      ? 'bg-slate-950 border-indigo-500/50 shadow-md' 
                      : 'bg-slate-950/60 border-slate-800/80 hover:bg-slate-900/60 hover:border-slate-700'
                  }`}
                  onClick={() => setExpandedRowIndex(isExpanded ? null : idx)}
                >
                  {/* Summary Bar */}
                  <div className="p-3 flex flex-col md:flex-row md:items-center justify-between gap-2">
                    <div className="flex items-center space-x-2.5 overflow-hidden">
                      {isExpanded ? (
                        <ChevronDown className="w-3.5 h-3.5 text-indigo-400 flex-shrink-0" />
                      ) : (
                        <ChevronRight className="w-3.5 h-3.5 text-slate-500 flex-shrink-0" />
                      )}

                      {/* Precise Timestamp */}
                      <span className="text-slate-500 text-[11px] whitespace-nowrap">
                        {timeStr}
                      </span>

                      {/* Level Badge */}
                      <span className={`px-2 py-0.5 rounded text-[10px] font-bold tracking-wider uppercase flex-shrink-0 ${
                        isSecurity
                          ? 'bg-purple-500/20 text-purple-300 border border-purple-500/30'
                          : isWarn
                          ? 'bg-amber-500/20 text-amber-300 border border-amber-500/30'
                          : isError
                          ? 'bg-rose-500/20 text-rose-300 border border-rose-500/30'
                          : 'bg-indigo-500/20 text-indigo-300 border border-indigo-500/30'
                      }`}>
                        {log.level}
                      </span>

                      {/* Service Tag */}
                      <span className="text-slate-400 text-[11px] font-semibold whitespace-nowrap">
                        [{log.service}]
                      </span>

                      {/* Message */}
                      <span className="text-white text-xs truncate">
                        {log.msg}
                      </span>
                    </div>

                    {/* Right: Trace ID & Copy */}
                    <div className="flex items-center space-x-2 pl-6 md:pl-0 flex-shrink-0">
                      <div 
                        onClick={(e) => handleCopyTrace(log.traceId, e)}
                        className="flex items-center space-x-1 px-2 py-0.5 rounded bg-slate-900 hover:bg-slate-800 border border-slate-800 text-cyan-300 text-[11px] transition-colors"
                        title="Click to copy Trace ID"
                      >
                        <span className="text-slate-500">trace:</span>
                        <span className="font-bold">{log.traceId}</span>
                        {copiedTraceId === log.traceId ? (
                          <Check className="w-3 h-3 text-emerald-400" />
                        ) : (
                          <Copy className="w-3 h-3 text-slate-500 hover:text-white" />
                        )}
                      </div>
                    </div>
                  </div>

                  {/* Expanded JSON Inspector */}
                  {isExpanded && (
                    <div className="p-3.5 bg-slate-950 border-t border-slate-800 text-slate-300 space-y-2 animate-fade-in">
                      <div className="flex items-center justify-between text-[11px] text-slate-400 pb-1">
                        <span className="font-semibold text-indigo-300 flex items-center space-x-1.5">
                          <Code2 className="w-3.5 h-3.5" />
                          <span>Structured JSON Payload (W3C Standard)</span>
                        </span>
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            navigator.clipboard?.writeText(JSON.stringify(log, null, 2));
                          }}
                          className="text-[10px] text-slate-400 hover:text-white flex items-center space-x-1"
                        >
                          <Copy className="w-3 h-3" />
                          <span>Copy Raw JSON</span>
                        </button>
                      </div>

                      <pre className="p-3 rounded-lg bg-slate-900/90 border border-slate-800 text-[11px] text-emerald-300 overflow-x-auto font-mono leading-relaxed">
                        {JSON.stringify(log, null, 2)}
                      </pre>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Observability Architectural Insight */}
      <div className="p-4 rounded-xl bg-slate-950 border border-slate-800 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 text-xs font-mono">
        <div className="flex items-center space-x-2 text-slate-300">
          <Activity className="w-4 h-4 text-indigo-400 flex-shrink-0" />
          <span>
            <strong className="text-white">Observability Standard:</strong> Correlating every payment with an immutable <code className="text-cyan-300">traceId</code> eliminates distributed system blind spots.
          </span>
        </div>
        <span className="text-[10px] px-2.5 py-1 rounded-full bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 whitespace-nowrap">
          OpenTelemetry v1.30 Compatible
        </span>
      </div>

    </div>
  );
}
