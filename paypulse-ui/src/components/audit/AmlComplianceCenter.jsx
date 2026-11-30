import React, { useState } from 'react';
import { ShieldCheck, ShieldAlert, FileText, AlertTriangle, CheckCircle2, RefreshCw, Zap, Search, Eye, Download, Lock } from 'lucide-react';

const INITIAL_AML_ALERTS = [
  {
    id: 'aml_case_901',
    ruleName: 'Rapid Structuring & Smurfing Detection',
    riskLevel: 'HIGH',
    entityName: 'Vikram Dynamic Ventures Ltd',
    amount: 198000.00,
    trigger: '4 consecutive disbursements of ₹49,500 in 12 minutes (avoiding ₹50k reporting threshold)',
    actionTaken: 'FLAGGED_FOR_EDD',
    status: 'UNDER_INVESTIGATION',
    timestamp: '2026-11-11T14:15:20Z',
    complianceStandard: 'FATF Recommendation 16'
  },
  {
    id: 'aml_case_902',
    ruleName: 'OFAC SDN & Sanctions Fuzzy Match',
    riskLevel: 'CRITICAL',
    entityName: 'Volkov Maritime Logistics Corp',
    amount: 450000.00,
    trigger: '94% phonetic match against OFAC Specially Designated Nationals list (Offshore Node)',
    actionTaken: 'ASSET_FREEZE_QUARANTINE',
    status: 'ASSET_FROZEN',
    timestamp: '2026-11-11T12:30:10Z',
    complianceStandard: 'OFAC 31 CFR Part 500'
  },
  {
    id: 'aml_case_903',
    ruleName: 'Politically Exposed Person (PEP) Tier-2',
    riskLevel: 'MEDIUM',
    entityName: 'Senator Alistair Sterling (Trustee)',
    amount: 85000.00,
    trigger: 'Foreign Senior Political Figure beneficiary identified via LexisNexis KYC feed',
    actionTaken: 'CLEARED_WITH_MONITORING',
    status: 'MONITORED_PASS',
    timestamp: '2026-11-11T09:45:00Z',
    complianceStandard: 'RBI KYC Master Direction §38'
  }
];

export default function AmlComplianceCenter() {
  const [alerts, setAlerts] = useState(INITIAL_AML_ALERTS);
  const [isSimulating, setIsSimulating] = useState(false);
  const [selectedSarReport, setSelectedSarReport] = useState(null);
  const [screeningQuery, setScreeningQuery] = useState('');
  const [queryResult, setQueryResult] = useState(null);

  const handleSimulateSanctionsHit = async () => {
    setIsSimulating(true);
    await new Promise(r => setTimeout(r, 700));

    const newAlert = {
      id: 'aml_case_' + Math.floor(100 + Math.random() * 900),
      ruleName: 'High-Risk Sanctions Intercept (Simulated)',
      riskLevel: 'CRITICAL',
      entityName: 'Caspian Petrochem Holdings SA',
      amount: 1250000.00,
      trigger: 'Immediate match against UN Sanctions List (Security Council Resolution 2231)',
      actionTaken: 'AUTOMATED_ASSET_FREEZE',
      status: 'ASSET_FROZEN',
      timestamp: new Date().toISOString(),
      complianceStandard: 'UNSCR 2231 / FATF Rec 6'
    };

    setAlerts(prev => [newAlert, ...prev]);
    setIsSimulating(false);
  };

  const handlePerformInstantScreening = (e) => {
    e.preventDefault();
    if (!screeningQuery.trim()) return;

    const query = screeningQuery.toLowerCase();
    const isHit = query.includes('volkov') || query.includes('sanction') || query.includes('caspian') || query.includes('iran') || query.includes('syria');

    setQueryResult({
      query: screeningQuery,
      isSanctioned: isHit,
      confidence: isHit ? 96.4 : 0.0,
      matchedList: isHit ? 'OFAC SDN List / UN Sanctions Consortium' : 'Clean (No Active Sanctions)',
      latencyMs: (Math.random() * 1.5 + 0.8).toFixed(2)
    });
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-rose-500/10 border border-rose-500/20 text-rose-400 rounded-xl">
            <Lock className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Anti-Money Laundering (AML) & Sanctions Screening Engine
              </h3>
              <span className="text-[10px] font-mono bg-rose-500/10 text-rose-400 border border-rose-500/20 px-2 py-0.5 rounded-full">
                OFAC • FATF • PEP
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Sub-2ms real-time screening against global sanction watchlists, PEP databases, and smurfing heuristics
            </p>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center space-x-2 text-xs font-mono">
          <button
            onClick={handleSimulateSanctionsHit}
            disabled={isSimulating}
            className="flex items-center space-x-1.5 px-3.5 py-1.5 bg-rose-600 hover:bg-rose-500 text-white rounded-xl transition-all shadow-md shadow-rose-600/20 disabled:opacity-50"
          >
            {isSimulating ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <ShieldAlert className="w-3.5 h-3.5" />}
            <span>Simulate Sanctions Match</span>
          </button>
        </div>
      </div>

      {/* Compliance Metrics Strip */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-xs font-mono">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Screening Engine Latency</span>
          <div className="text-base font-bold text-emerald-400 mt-1">1.8 ms</div>
          <div className="text-[10px] text-slate-500 mt-0.5">In-Memory Bloom Filter</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Watchlist Match Rate</span>
          <div className="text-base font-bold text-white mt-1">0.03%</div>
          <div className="text-[10px] text-emerald-400 mt-0.5">✓ 99.97% Auto-Cleared</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">False Positive Rate</span>
          <div className="text-base font-bold text-indigo-300 mt-1">0.12%</div>
          <div className="text-[10px] text-slate-500 mt-0.5">Double-Metaphone Phonetics</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">SAR / STR Filings</span>
          <div className="text-base font-bold text-amber-400 mt-1">{alerts.length} Cases</div>
          <div className="text-[10px] text-slate-500 mt-0.5">Audit-Ready XML Archive</div>
        </div>
      </div>

      {/* Interactive Entity Screening Sandbox */}
      <div className="bg-slate-950/60 p-4 rounded-xl border border-slate-800/80 space-y-3">
        <span className="text-xs font-semibold text-white">Live Sanctions & PEP Entity Screening Sandbox</span>
        <form onSubmit={handlePerformInstantScreening} className="flex flex-col sm:flex-row gap-2">
          <div className="relative flex-1">
            <Search className="w-3.5 h-3.5 text-slate-500 absolute left-3 top-3" />
            <input
              type="text"
              placeholder="Enter Individual Name, Entity, or Vessel (e.g. Volkov, Caspian, Sterling)..."
              value={screeningQuery}
              onChange={(e) => setScreeningQuery(e.target.value)}
              className="w-full bg-slate-900 border border-slate-800 rounded-xl pl-9 pr-3 py-2 text-xs text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500 font-mono"
            />
          </div>
          <button
            type="submit"
            className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-medium transition-colors shadow-sm font-mono flex-shrink-0"
          >
            Screen Entity
          </button>
        </form>

        {queryResult && (
          <div className={`p-3 rounded-xl border text-xs font-mono flex flex-col sm:flex-row sm:items-center justify-between gap-2 animate-fade-in ${
            queryResult.isSanctioned
              ? 'bg-rose-500/10 border-rose-500/30 text-rose-300'
              : 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
          }`}>
            <div className="flex items-center space-x-2">
              {queryResult.isSanctioned ? <AlertTriangle className="w-4 h-4 text-rose-400 flex-shrink-0" /> : <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" />}
              <span>
                <strong>{queryResult.query}</strong>: {queryResult.isSanctioned ? 'SANCTIONED ENTITY DETECTED' : 'CLEARED - NO MATCH'} ({queryResult.matchedList})
              </span>
            </div>
            <span className="text-[10px] text-slate-400 bg-slate-950 px-2 py-0.5 rounded border border-slate-800">
              Evaluated in {queryResult.latencyMs}ms
            </span>
          </div>
        )}
      </div>

      {/* AML Suspicious Activity Feed */}
      <div className="space-y-3">
        <div className="flex justify-between items-center text-xs">
          <span className="font-semibold text-white">Active Sanctions & Regulatory Suspicious Activity Log</span>
          <span className="text-[11px] font-mono text-slate-400">Total Cases: {alerts.length}</span>
        </div>

        <div className="grid grid-cols-1 gap-3">
          {alerts.map((alert) => {
            const isCritical = alert.riskLevel === 'CRITICAL';
            const isHigh = alert.riskLevel === 'HIGH';

            return (
              <div
                key={alert.id}
                className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-2.5 text-xs font-mono"
              >
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                  <div className="flex items-center space-x-2">
                    <span className={`w-2.5 h-2.5 rounded-full ${
                      isCritical ? 'bg-rose-400 animate-ping' : isHigh ? 'bg-amber-400' : 'bg-indigo-400'
                    }`} />
                    <span className="font-bold text-white text-sm">{alert.entityName}</span>
                    <span className={`text-[10px] px-2 py-0.5 rounded-full border ${
                      isCritical
                        ? 'bg-rose-500/10 border-rose-500/30 text-rose-400'
                        : isHigh
                        ? 'bg-amber-500/10 border-amber-500/30 text-amber-400'
                        : 'bg-indigo-500/10 border-indigo-500/30 text-indigo-400'
                    }`}>
                      {alert.riskLevel} RISK
                    </span>
                  </div>

                  <div className="flex items-center space-x-2 text-[11px]">
                    <span className="text-slate-400">{alert.complianceStandard}</span>
                    <span className="text-slate-600">|</span>
                    <span className="text-white font-bold">₹{alert.amount.toLocaleString('en-IN')}</span>
                  </div>
                </div>

                <div className="text-[11px] text-slate-300 font-sans bg-slate-900/60 p-2.5 rounded-lg border border-slate-800/80">
                  <strong className="text-indigo-400 font-mono text-[10px] uppercase block mb-0.5">Heuristic Rule Triggered</strong>
                  {alert.trigger}
                </div>

                <div className="flex flex-col sm:flex-row sm:items-center justify-between text-[11px] text-slate-400 pt-1 border-t border-slate-800/80 gap-2">
                  <div className="flex items-center space-x-2">
                    <span>Action Taken: <strong className="text-rose-400">{alert.actionTaken}</strong></span>
                    <span>• Case Ref: {alert.id}</span>
                  </div>

                  <button
                    onClick={() => setSelectedSarReport(alert)}
                    className="flex items-center space-x-1 text-indigo-400 hover:text-indigo-300 transition-colors font-medium"
                  >
                    <FileText className="w-3.5 h-3.5" />
                    <span>Inspect Regulatory SAR Filing</span>
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* SAR Regulatory Filing Modal */}
      {selectedSarReport && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-sm animate-fade-in font-mono text-xs">
          <div className="bg-slate-900 border border-slate-700 rounded-2xl max-w-2xl w-full p-6 space-y-4 shadow-2xl">
            <div className="flex justify-between items-center border-b border-slate-800 pb-3">
              <div className="flex items-center space-x-2">
                <FileText className="w-5 h-5 text-indigo-400" />
                <h4 className="text-sm font-bold text-white uppercase">Official Suspicious Activity Report (SAR) Filing</h4>
              </div>
              <button
                onClick={() => setSelectedSarReport(null)}
                className="text-slate-400 hover:text-white"
              >
                ✕
              </button>
            </div>

            <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2 text-[11px] text-slate-300 overflow-y-auto max-h-80">
              <div><span className="text-slate-500">FILING ID:</span> SAR-2026-PAYPULSE-{selectedSarReport.id.toUpperCase()}</div>
              <div><span className="text-slate-500">REPORTING INSTITUTION:</span> PayPulse Financial Technologies Ltd (Reg #IN-FIN-9941A)</div>
              <div><span className="text-slate-500">SUBJECT ENTITY:</span> {selectedSarReport.entityName}</div>
              <div><span className="text-slate-500">TRANSACTION VALUE:</span> INR {selectedSarReport.amount.toFixed(2)}</div>
              <div><span className="text-slate-500">COMPLIANCE DIRECTIVE:</span> {selectedSarReport.complianceStandard}</div>
              <div><span className="text-slate-500">ACTION DISPOSITION:</span> {selectedSarReport.actionTaken}</div>
              <div className="pt-2 border-t border-slate-800/80 text-slate-400">
                <strong className="text-white block mb-1">NARRATIVE DESCRIPTION:</strong>
                Automated heuristic evaluation intercepted a financial transfer exhibiting patterns consistent with high-risk sanctions violations. Funds were quarantined under double-entry ledger lock. System maintains complete immutable audit lineage and cryptographic SHA-256 state digest.
              </div>
            </div>

            <div className="flex justify-end space-x-3 pt-2">
              <button
                onClick={() => setSelectedSarReport(null)}
                className="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-xl transition-colors"
              >
                Close Inspector
              </button>
              <button
                onClick={() => {
                  alert("Regulatory filing digest exported as signed XML.");
                  setSelectedSarReport(null);
                }}
                className="flex items-center space-x-1.5 px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl transition-colors shadow-md"
              >
                <Download className="w-3.5 h-3.5" />
                <span>Export FinCEN / FIU-IND XML</span>
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
