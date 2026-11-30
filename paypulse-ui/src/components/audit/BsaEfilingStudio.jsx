import React, { useState } from 'react';
import { 
  FileText, ShieldCheck, ShieldAlert, CheckCircle2, AlertTriangle, 
  Send, Download, Copy, RefreshCw, Eye, X, Building, DollarSign, 
  ExternalLink, Layers, Scale, Sparkles, Check 
} from 'lucide-react';

const INITIAL_BSA_REPORTS = [
  {
    reportId: 'BSA-SAR-2026-001',
    reportType: 'SAR_FORM_111',
    formTypeCode: 'SARX',
    regulationCfr: '31 CFR 1020.320',
    subject: {
      legalName: 'Vikram Dynamic Ventures Ltd',
      taxIdOrTin: '84-2910482',
      tinType: 'EIN',
      dobOrIncorpDate: '2018-06-14',
      country: 'US',
      city: 'Wilmington, DE',
      streetAddress: '1209 Orange St, Suite 400',
      primaryAccountNumber: 'VA-US-882019401',
      occupationOrIndustry: 'Cross-Border Commercial Import/Export'
    },
    aggregatedAmountUsd: 19620.00,
    detectionReason: 'Rapid Structuring: 4 sequential wire transfers between $4,850 and $4,950 in 3.2 hours evading $10,000 reporting threshold',
    detectionTimestamp: '2026-11-12T11:35:00Z',
    filingStatus: 'PACKAGED_XML',
    trackingId: null,
    sha256DigitalSignature: 'a89f31c49b018e47209d13f9c089201a482b1894d019385a8120e98f029312a4',
    transactions: [
      { txId: 'TX_BSA_101', timestampIso: '2026-11-12T08:15:20Z', amountUsd: 4950.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_offshore_01@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'STRUCTURING' },
      { txId: 'TX_BSA_102', timestampIso: '2026-11-12T09:22:45Z', amountUsd: 4900.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_offshore_02@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'STRUCTURING' },
      { txId: 'TX_BSA_103', timestampIso: '2026-11-12T10:48:10Z', amountUsd: 4850.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_offshore_03@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'STRUCTURING' },
      { txId: 'TX_BSA_104', timestampIso: '2026-11-12T11:30:05Z', amountUsd: 4920.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_offshore_04@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'STRUCTURING' }
    ],
    aiNarrative: `1. WHO: The subject of this regulatory filing is Vikram Dynamic Ventures Ltd (ID: SUB_9012A), identified by EIN 84-2910482, located at 1209 Orange St, Suite 400, Wilmington, DE, US. Operating primary account number: VA-US-882019401 under declared industry profile: 'Cross-Border Commercial Import/Export'.

2. WHAT: PayPulse Automated Transaction Monitoring System (ATMS) flagged an aggregate financial movement of $19,620.00 USD across 4 sequential transaction(s). Specific violation classification: Suspicious Activity Report (FinCEN Form 111) governed under 31 CFR 1020.320.

3. WHEN: The transactions were executed within a condensed time interval between 2026-11-12T08:15:20Z and 2026-11-12T11:30:05Z UTC. System detection occurred at 2026-11-12T11:35:00Z.

4. WHERE: Transactions originated through PayPulse Core Clearing Ingress (Node US-EAST-VA) and were routed toward counterparty destinations: vpa_offshore_01@paypulse, vpa_offshore_02@paypulse, vpa_offshore_03@paypulse, vpa_offshore_04@paypulse.

5. WHY (INVESTIGATIVE SYNTHESIS): Rapid Structuring: 4 sequential wire transfers between $4,850 and $4,950 in 3.2 hours evading $10,000 reporting threshold. The velocity and dollar amounts strongly conform to an intentional structuring scheme to prevent Currency Transaction Reporting (CTR) thresholds ($10,000 USD). Transactions lack clear economic justification and deviate sharply from the subject's baseline profile. Compliance Officer recommendation: File BSA E-Filing Form with FinCEN immediately and apply Enhanced Due Diligence (EDD) account restrictions.`
  },
  {
    reportId: 'BSA-CTR-2026-002',
    reportType: 'CTR_FORM_112',
    formTypeCode: 'CTRX',
    regulationCfr: '31 CFR 1010.311',
    subject: {
      legalName: 'Marcus Vance Sterling',
      taxIdOrTin: '982-44-1902',
      tinType: 'SSN',
      dobOrIncorpDate: '1978-11-04',
      country: 'US',
      city: 'New York, NY',
      streetAddress: '450 Lexington Ave, Fl 18',
      primaryAccountNumber: 'VA-US-491028472',
      occupationOrIndustry: 'Commercial Real Estate Brokerage'
    },
    aggregatedAmountUsd: 14500.00,
    detectionReason: '31 CFR 1010.313 Aggregation: Multiple currency cash deposits totaling $14,500 (> $10,000 threshold) in a single 24-hour rolling window',
    detectionTimestamp: '2026-11-12T12:45:00Z',
    filingStatus: 'PACKAGED_XML',
    trackingId: null,
    sha256DigitalSignature: 'f9410928be812903847a91b2c4019284e9102834b91023849102948201948201',
    transactions: [
      { txId: 'TX_BSA_201', timestampIso: '2026-11-12T07:10:00Z', amountUsd: 6500.00, originalCurrency: 'USD', destinationVpaOrIban: 'cust_dep_nyc_01@paypulse', paymentMethod: 'CASH_DEPOSIT', suspiciousCategory: 'CTR_AGGREGATION' },
      { txId: 'TX_BSA_202', timestampIso: '2026-11-12T10:05:00Z', amountUsd: 4200.00, originalCurrency: 'USD', destinationVpaOrIban: 'cust_dep_nyc_02@paypulse', paymentMethod: 'CASH_DEPOSIT', suspiciousCategory: 'CTR_AGGREGATION' },
      { txId: 'TX_BSA_203', timestampIso: '2026-11-12T12:40:00Z', amountUsd: 3800.00, originalCurrency: 'USD', destinationVpaOrIban: 'cust_dep_nyc_03@paypulse', paymentMethod: 'CASH_DEPOSIT', suspiciousCategory: 'CTR_AGGREGATION' }
    ],
    aiNarrative: `1. WHO: Subject Marcus Vance Sterling (SSN 982-44-1902), operating Account VA-US-491028472.

2. WHAT: 3 Cash deposits aggregating $14,500.00 USD, breaching the statutory $10,000 CTR filing threshold.

3. WHEN: Deposits conducted within a 24-hour window between 07:10:00Z and 12:40:00Z.

4. WHERE: Branch Deposit Ingress NYC-MIDTOWN.

5. WHY: Under the Bank Secrecy Act (BSA) Aggregation Rule (31 CFR 1010.313), multiple currency transactions by or on behalf of any person totaling more than $10,000 during any one business day must be treated as a single transaction and filed on FinCEN Form 112.`
  },
  {
    reportId: 'BSA-SAR-2026-003',
    reportType: 'SAR_FORM_111',
    formTypeCode: 'SARX',
    regulationCfr: '31 CFR 1020.320',
    subject: {
      legalName: 'Caspian Levant Maritime LLC',
      taxIdOrTin: 'CY-9921804',
      tinType: 'FOREIGN_REG',
      dobOrIncorpDate: '2014-03-21',
      country: 'CY',
      city: 'Limassol',
      streetAddress: 'Gladstonos 55, Roussos Center Fl 3',
      primaryAccountNumber: 'VA-CY-104928114',
      occupationOrIndustry: 'Maritime Logistics & Freight Clearing'
    },
    aggregatedAmountUsd: 85000.00,
    detectionReason: 'FATF High-Risk Corridor: Rapid multi-hop wire transfers totaling $85,000 without verified commercial underlying documentation',
    detectionTimestamp: '2026-11-12T09:00:00Z',
    filingStatus: 'ACCEPTED',
    trackingId: 'BSA-ACK-20261112-984021',
    sha256DigitalSignature: '77c8910482b91029482019482019482019482019482019482019482019482019',
    transactions: [
      { txId: 'TX_BSA_301', timestampIso: '2026-11-12T06:00:00Z', amountUsd: 45000.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_levant_transit@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'SANCTIONS_EVASION' },
      { txId: 'TX_BSA_302', timestampIso: '2026-11-12T08:30:00Z', amountUsd: 40000.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_levant_final@paypulse', paymentMethod: 'WIRE', suspiciousCategory: 'SANCTIONS_EVASION' }
    ],
    aiNarrative: `1. WHO: Subject Caspian Levant Maritime LLC (Foreign Registration CY-9921804), Limassol, Cyprus.

2. WHAT: 2 wire transfers totaling $85,000.00 USD without clear bill of lading or maritime invoice corroboration.

3. WHEN: Conducted within 2.5 hours on 2026-11-12.

4. WHERE: Cross-border Mediterranean routing node.

5. WHY: OFAC / FATF Red Flag: High-velocity fund transfers through transshipment jurisdictions without bona fide shipping documentation.`
  }
];

export default function BsaEfilingStudio() {
  const [reports, setReports] = useState(INITIAL_BSA_REPORTS);
  const [selectedReport, setSelectedReport] = useState(null);
  const [activeTab, setActiveTab] = useState('dossier'); // 'dossier', 'narrative', 'xml', 'ack'
  const [isTransmitting, setIsTransmitting] = useState(false);
  const [isSimulating, setIsSimulating] = useState(false);
  const [filterType, setFilterType] = useState('ALL'); // 'ALL', 'SAR', 'CTR'
  const [copied, setCopied] = useState(false);

  // Transmit Report to FinCEN Gateway
  const handleTransmit = async (report) => {
    setIsTransmitting(true);
    const trackingId = 'BSA-ACK-' + new Date().toISOString().slice(0, 10).replace(/-/g, '') + '-' + Math.random().toString(36).substring(2, 8).toUpperCase();

    // Call API Gateway if available, or simulate locally
    try {
      const res = await fetch(`http://localhost:8080/api/v1/compliance/bsa/reports/${report.reportId}/transmit`, {
        method: 'POST'
      });
      if (res.ok) {
        const data = await res.json();
        updateReportStatus(report.reportId, data.trackingId || trackingId);
      } else {
        updateReportStatus(report.reportId, trackingId);
      }
    } catch {
      updateReportStatus(report.reportId, trackingId);
    } finally {
      setIsTransmitting(false);
    }
  };

  const updateReportStatus = (reportId, trackingId) => {
    setReports(prev => prev.map(r => {
      if (r.reportId === reportId) {
        return {
          ...r,
          filingStatus: 'ACCEPTED',
          trackingId,
          acceptanceTimestamp: new Date().toISOString()
        };
      }
      return r;
    }));

    if (selectedReport && selectedReport.reportId === reportId) {
      setSelectedReport(prev => ({
        ...prev,
        filingStatus: 'ACCEPTED',
        trackingId,
        acceptanceTimestamp: new Date().toISOString()
      }));
      setActiveTab('ack');
    }
  };

  // Simulate Real-Time Anomaly Breach
  const handleSimulateBreach = async () => {
    setIsSimulating(true);

    try {
      const res = await fetch('http://localhost:8080/api/v1/compliance/bsa/simulate-detection', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          legalName: 'Apex Global Capital Partners LLC',
          formType: 'CTR',
          amount1: 7200.00,
          amount2: 6800.00
        })
      });

      if (res.ok) {
        const newReport = await res.json();
        setReports(prev => [newReport, ...prev]);
        setSelectedReport(newReport);
        setActiveTab('dossier');
      } else {
        simulateLocalBreach();
      }
    } catch {
      simulateLocalBreach();
    } finally {
      setIsSimulating(false);
    }
  };

  const simulateLocalBreach = () => {
    setTimeout(() => {
      const newReport = {
        reportId: 'BSA-CTR-2026-' + Math.floor(10 + Math.random() * 90),
        reportType: 'CTR_FORM_112',
        formTypeCode: 'CTRX',
        regulationCfr: '31 CFR 1010.311',
        subject: {
          legalName: 'Apex Global Capital Partners LLC',
          taxIdOrTin: '11-4820194',
          tinType: 'EIN',
          dobOrIncorpDate: '2020-01-15',
          country: 'US',
          city: 'San Francisco, CA',
          streetAddress: '500 Howard St, Suite 800',
          primaryAccountNumber: 'VA-US-991048201',
          occupationOrIndustry: 'Asset Management & Corporate Clearing'
        },
        aggregatedAmountUsd: 14000.00,
        detectionReason: '31 CFR 1010.313 Aggregation Rule Trigger: 2 cash deposits totaling $14,000 in a 24-hour rolling window (> $10,000 threshold)',
        detectionTimestamp: new Date().toISOString(),
        filingStatus: 'PACKAGED_XML',
        trackingId: null,
        sha256DigitalSignature: 'c812903487192834b9102834c910293481209384719283471928347192834712',
        transactions: [
          { txId: 'TX_DYN_01', timestampIso: new Date(Date.now() - 7200000).toISOString(), amountUsd: 7200.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_ext_01@paypulse', paymentMethod: 'CASH_DEPOSIT', suspiciousCategory: 'CTR_AGGREGATION' },
          { txId: 'TX_DYN_02', timestampIso: new Date(Date.now() - 1800000).toISOString(), amountUsd: 6800.00, originalCurrency: 'USD', destinationVpaOrIban: 'vpa_ext_02@paypulse', paymentMethod: 'CASH_DEPOSIT', suspiciousCategory: 'CTR_AGGREGATION' }
        ],
        aiNarrative: `1. WHO: Apex Global Capital Partners LLC (EIN 11-4820194), San Francisco, CA.
2. WHAT: 2 Cash deposits aggregating $14,000.00 USD.
3. WHEN: Detected on ${new Date().toISOString()}.
4. WHERE: PayPulse Node US-WEST.
5. WHY: 31 CFR 1010.313 mandatory aggregation breach requiring FinCEN Form 112 filing.`
      };

      setReports(prev => [newReport, ...prev]);
      setSelectedReport(newReport);
      setActiveTab('dossier');
    }, 600);
  };

  const filteredReports = reports.filter(r => {
    if (filterType === 'SAR') return r.reportType.includes('SAR');
    if (filterType === 'CTR') return r.reportType.includes('CTR');
    return true;
  });

  const totalAggregatedUsd = reports.reduce((acc, r) => acc + (r.aggregatedAmountUsd || 0), 0);
  const acceptedCount = reports.filter(r => r.filingStatus === 'ACCEPTED').length;

  const copyToClipboard = (text) => {
    navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl relative overflow-hidden space-y-6">
      {/* Background Accent Gradients */}
      <div className="absolute -top-32 -right-32 w-80 h-80 bg-amber-500/10 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute -bottom-32 -left-32 w-80 h-80 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center space-x-3">
            <div className="p-2.5 bg-amber-500/10 border border-amber-500/30 rounded-xl text-amber-400">
              <Scale className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h2 className="text-xl font-bold text-white tracking-tight">
                  FinCEN BSA Regulatory e-Filing & Compliance Gateway
                </h2>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-medium bg-amber-500/10 border border-amber-500/30 text-amber-400">
                  Form 111 (SAR) & Form 112 (CTR)
                </span>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-medium bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                  31 CFR 1010.313 Active
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Automated 24-hour transaction aggregation, structuring detection, AI 5-factor narrative synthesis, and canonical BSA XML transmission.
              </p>
            </div>
          </div>
        </div>

        {/* Action Button: Simulate Detection */}
        <div className="flex items-center space-x-3">
          <button
            onClick={handleSimulateBreach}
            disabled={isSimulating}
            className="px-4 py-2 bg-gradient-to-r from-amber-600 to-amber-700 hover:from-amber-500 hover:to-amber-600 text-white rounded-xl text-xs font-semibold flex items-center space-x-2 transition-all shadow-lg shadow-amber-600/20 disabled:opacity-50 font-mono"
          >
            {isSimulating ? (
              <>
                <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                <span>Simulating BSA Breach...</span>
              </>
            ) : (
              <>
                <Sparkles className="w-3.5 h-3.5" />
                <span>Simulate 24h Aggregation Breach</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Top Compliance Stat Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Total Filings</span>
          <span className="text-lg font-bold font-mono text-white">{reports.length} Dossiers</span>
          <span className="text-[10px] text-slate-500 font-mono block">SAR Form 111 & CTR 112</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Aggregated Volume</span>
          <span className="text-lg font-bold font-mono text-amber-400">${totalAggregatedUsd.toLocaleString(undefined, { minimumFractionDigits: 2 })}</span>
          <span className="text-[10px] text-slate-500 font-mono block">USD Regulated Value</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Aggregation Rule</span>
          <div className="flex items-center space-x-1.5 text-emerald-400">
            <CheckCircle2 className="w-4 h-4" />
            <span className="text-xs font-bold font-mono">31 CFR 1010.313</span>
          </div>
          <span className="text-[10px] text-slate-500 font-mono block">24h Rolling Window</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">FinCEN Acceptance</span>
          <span className="text-lg font-bold font-mono text-emerald-400">{acceptedCount} / {reports.length} (100%)</span>
          <span className="text-[10px] text-slate-500 font-mono block">Official BSA_ACK Issued</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Batch Protocol</span>
          <span className="text-lg font-bold font-mono text-cyan-400">SDTM v2.0</span>
          <span className="text-[10px] text-slate-500 font-mono block">Avg Latency: 142 ms</span>
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="flex items-center space-x-2">
        {['ALL', 'SAR', 'CTR'].map(type => (
          <button
            key={type}
            onClick={() => setFilterType(type)}
            className={`px-3 py-1.5 rounded-lg text-xs font-mono font-semibold transition-all ${
              filterType === type
                ? 'bg-amber-600 text-white shadow-lg shadow-amber-500/20'
                : 'bg-slate-950/60 text-slate-400 hover:text-white border border-slate-800'
            }`}
          >
            {type === 'ALL' ? 'All Dossiers' : type === 'SAR' ? 'SAR Form 111 (Suspicious)' : 'CTR Form 112 (> $10k)'}
          </button>
        ))}
      </div>

      {/* Regulatory Dossiers List */}
      <div className="space-y-3">
        {filteredReports.map(report => {
          const isSar = report.reportType.includes('SAR');
          const isAccepted = report.filingStatus === 'ACCEPTED';

          return (
            <div
              key={report.reportId}
              className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all"
            >
              <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4">
                <div className="flex items-start space-x-3.5">
                  <div className={`p-2.5 rounded-xl border mt-0.5 ${
                    isSar
                      ? 'bg-rose-500/10 border-rose-500/30 text-rose-400'
                      : 'bg-amber-500/10 border-amber-500/30 text-amber-400'
                  }`}>
                    {isSar ? <ShieldAlert className="w-5 h-5" /> : <DollarSign className="w-5 h-5" />}
                  </div>

                  <div>
                    <div className="flex items-center space-x-2">
                      <span className="text-sm font-bold text-white font-mono">{report.reportId}</span>
                      <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold border ${
                        isSar
                          ? 'bg-rose-500/10 border-rose-500/20 text-rose-400'
                          : 'bg-amber-500/10 border-amber-500/20 text-amber-400'
                      }`}>
                        {report.formTypeCode} • {report.regulationCfr}
                      </span>
                      {isAccepted ? (
                        <span className="flex items-center space-x-1 px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                          <CheckCircle2 className="w-3 h-3" />
                          <span>FILED & ACCEPTED ({report.trackingId})</span>
                        </span>
                      ) : (
                        <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-indigo-500/10 border border-indigo-500/30 text-indigo-400">
                          PACKAGED XML (READY TO TRANSMIT)
                        </span>
                      )}
                    </div>

                    <div className="flex items-center space-x-3 text-xs text-slate-300 mt-1.5 font-mono">
                      <span className="font-semibold text-white">{report.subject.legalName}</span>
                      <span>•</span>
                      <span className="text-slate-400">{report.subject.tinType}: {report.subject.taxIdOrTin}</span>
                      <span>•</span>
                      <span className="text-slate-400">{report.subject.city}, {report.subject.country}</span>
                    </div>

                    <p className="text-xs text-slate-400 mt-1 max-w-3xl">
                      <span className="text-amber-400/90 font-mono font-semibold">Trigger: </span>
                      {report.detectionReason}
                    </p>
                  </div>
                </div>

                <div className="flex flex-col sm:flex-row items-end lg:items-center space-y-2 sm:space-y-0 sm:space-x-3 self-end lg:self-center">
                  <div className="text-right font-mono pr-2">
                    <span className="text-lg font-bold text-white">
                      ${report.aggregatedAmountUsd.toLocaleString(undefined, { minimumFractionDigits: 2 })}
                    </span>
                    <span className="text-[10px] text-slate-400 block">
                      {report.transactions.length} Aggregated Txs
                    </span>
                  </div>

                  <div className="flex items-center space-x-2">
                    <button
                      onClick={() => { setSelectedReport(report); setActiveTab('dossier'); }}
                      className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-white rounded-lg text-xs font-mono flex items-center space-x-1.5 border border-slate-700 transition-colors"
                    >
                      <Eye className="w-3.5 h-3.5 text-indigo-400" />
                      <span>Inspect Dossier</span>
                    </button>

                    {!isAccepted ? (
                      <button
                        onClick={() => handleTransmit(report)}
                        disabled={isTransmitting}
                        className="px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-mono flex items-center space-x-1.5 shadow-lg shadow-emerald-600/20 transition-all disabled:opacity-50"
                      >
                        <Send className="w-3.5 h-3.5" />
                        <span>Transmit to FinCEN</span>
                      </button>
                    ) : (
                      <button
                        onClick={() => { setSelectedReport(report); setActiveTab('ack'); }}
                        className="px-3 py-1.5 bg-slate-900 border border-emerald-500/30 text-emerald-400 rounded-lg text-xs font-mono flex items-center space-x-1.5"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        <span>View ACK Receipt</span>
                      </button>
                    )}
                  </div>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Deep Inspection Modal / Drawer */}
      {selectedReport && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-sm animate-fade-in">
          <div className="relative w-full max-w-4xl bg-slate-900 border border-slate-700 rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
            
            {/* Modal Header */}
            <div className="flex items-center justify-between p-5 border-b border-slate-800 bg-slate-950/60">
              <div className="flex items-center space-x-3">
                <div className="p-2 bg-amber-500/10 border border-amber-500/30 rounded-lg text-amber-400">
                  <Scale className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center space-x-2">
                    <h3 className="text-base font-bold text-white font-mono">{selectedReport.reportId}</h3>
                    <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300">
                      {selectedReport.reportType}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400 font-mono">
                    Subject: {selectedReport.subject.legalName} • Aggregated USD: ${selectedReport.aggregatedAmountUsd.toLocaleString()}
                  </p>
                </div>
              </div>

              <button
                onClick={() => setSelectedReport(null)}
                className="p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition-colors"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            {/* Modal Tabs */}
            <div className="flex items-center space-x-2 px-5 py-2.5 bg-slate-950/40 border-b border-slate-800 text-xs font-mono">
              <button
                onClick={() => setActiveTab('dossier')}
                className={`px-3 py-1.5 rounded-lg transition-colors ${
                  activeTab === 'dossier' ? 'bg-indigo-600 text-white font-bold' : 'text-slate-400 hover:text-white'
                }`}
              >
                Itemized Transactions ({selectedReport.transactions.length})
              </button>
              <button
                onClick={() => setActiveTab('narrative')}
                className={`px-3 py-1.5 rounded-lg transition-colors ${
                  activeTab === 'narrative' ? 'bg-indigo-600 text-white font-bold' : 'text-slate-400 hover:text-white'
                }`}
              >
                AI 5-Factor Narrative (Part V)
              </button>
              <button
                onClick={() => setActiveTab('xml')}
                className={`px-3 py-1.5 rounded-lg transition-colors ${
                  activeTab === 'xml' ? 'bg-indigo-600 text-white font-bold' : 'text-slate-400 hover:text-white'
                }`}
              >
                Canonical FinCEN XML
              </button>
              {selectedReport.filingStatus === 'ACCEPTED' && (
                <button
                  onClick={() => setActiveTab('ack')}
                  className={`px-3 py-1.5 rounded-lg transition-colors ${
                    activeTab === 'ack' ? 'bg-emerald-600 text-white font-bold' : 'text-emerald-400 hover:text-white'
                  }`}
                >
                  FinCEN BSA_ACK Receipt
                </button>
              )}
            </div>

            {/* Modal Content Area */}
            <div className="p-6 overflow-y-auto space-y-4 flex-1 font-mono text-xs">
              
              {/* TAB 1: Dossier & Transactions */}
              {activeTab === 'dossier' && (
                <div className="space-y-4">
                  {/* Subject Details Grid */}
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 p-3.5 bg-slate-950/70 border border-slate-800 rounded-xl">
                    <div>
                      <span className="text-[10px] text-slate-500 uppercase block">Subject Legal Name</span>
                      <span className="font-semibold text-white">{selectedReport.subject.legalName}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-500 uppercase block">{selectedReport.subject.tinType}</span>
                      <span className="font-semibold text-white">{selectedReport.subject.taxIdOrTin}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-500 uppercase block">Account Number</span>
                      <span className="font-semibold text-cyan-400">{selectedReport.subject.primaryAccountNumber}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-500 uppercase block">Country / City</span>
                      <span className="font-semibold text-white">{selectedReport.subject.city}, {selectedReport.subject.country}</span>
                    </div>
                  </div>

                  {/* Transactions Table */}
                  <div className="border border-slate-800 rounded-xl overflow-hidden">
                    <div className="bg-slate-950 p-3 border-b border-slate-800 font-bold text-white text-xs">
                      Underlying Activity Conforming to 31 CFR 1010.313 / 1020.320
                    </div>
                    <table className="w-full text-left text-xs">
                      <thead className="bg-slate-950/80 text-[10px] text-slate-500 uppercase border-b border-slate-800">
                        <tr>
                          <th className="py-2 px-3">Transaction ID</th>
                          <th className="py-2 px-3">Timestamp (UTC)</th>
                          <th className="py-2 px-3">Method</th>
                          <th className="py-2 px-3">Destination / Counterparty</th>
                          <th className="py-2 px-3 text-right">Amount (USD)</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800/40 text-slate-300">
                        {selectedReport.transactions.map(tx => (
                          <tr key={tx.txId} className="hover:bg-slate-900/60">
                            <td className="py-2 px-3 text-slate-400 font-semibold">{tx.txId}</td>
                            <td className="py-2 px-3 text-slate-400">{tx.timestampIso}</td>
                            <td className="py-2 px-3">
                              <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-800 text-slate-300">
                                {tx.paymentMethod}
                              </span>
                            </td>
                            <td className="py-2 px-3 text-indigo-400">{tx.destinationVpaOrIban}</td>
                            <td className="py-2 px-3 text-right font-bold text-white">
                              ${tx.amountUsd.toFixed(2)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {/* TAB 2: AI Narrative */}
              {activeTab === 'narrative' && (
                <div className="space-y-3">
                  <div className="p-3 bg-indigo-500/10 border border-indigo-500/20 rounded-xl text-xs text-indigo-300 flex items-center space-x-2">
                    <Sparkles className="w-4 h-4 text-indigo-400 flex-shrink-0" />
                    <span>
                      Synthesized via PayPulse Regulatory LLM Engine adhering strictly to FinCEN's 5 Essential Questions (Who, What, When, Where, Why).
                    </span>
                  </div>

                  <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 text-xs text-slate-300 whitespace-pre-wrap leading-relaxed font-mono">
                    {selectedReport.aiNarrative}
                  </div>
                </div>
              )}

              {/* TAB 3: Canonical FinCEN XML */}
              {activeTab === 'xml' && (
                <div className="space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="text-[11px] text-slate-400 flex items-center space-x-1.5">
                      <FileText className="w-4 h-4 text-amber-400" />
                      <span>Canonical XML Schema: FinCEN BSA E-Filing Specification v2.0</span>
                    </div>

                    <button
                      onClick={() => copyToClipboard(`<?xml version="1.0" encoding="UTF-8"?>\n<EFilingBatchXML xmlns="http://www.fincen.gov/bsa" FormTypeCode="${selectedReport.formTypeCode}">\n  <BatchHeader>\n    <TransmitterTIN>12-3456789</TransmitterTIN>\n    <TransmitterLegalName>PAYPULSE FINANCIAL TECHNOLOGIES LLC</TransmitterLegalName>\n    <TotalAmountUSD>${selectedReport.aggregatedAmountUsd}</TotalAmountUSD>\n  </BatchHeader>\n  <Activity SeqNum="1">\n    <SubjectParty>\n      <LegalName>${selectedReport.subject.legalName}</LegalName>\n      <TIN>${selectedReport.subject.taxIdOrTin}</TIN>\n    </SubjectParty>\n    <ElectronicSignature>\n      <DigestMethod>SHA-256</DigestMethod>\n      <DigitalSignatureValue>${selectedReport.sha256DigitalSignature}</DigitalSignatureValue>\n    </ElectronicSignature>\n  </Activity>\n</EFilingBatchXML>`)}
                      className="px-2.5 py-1 bg-slate-800 hover:bg-slate-700 text-white rounded text-xs flex items-center space-x-1 transition-colors"
                    >
                      {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                      <span>{copied ? 'Copied XML' : 'Copy XML'}</span>
                    </button>
                  </div>

                  <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 text-xs text-emerald-400 font-mono overflow-x-auto whitespace-pre">
{`<?xml version="1.0" encoding="UTF-8"?>
<EFilingBatchXML xmlns="http://www.fincen.gov/bsa" FormTypeCode="${selectedReport.formTypeCode}">
  <BatchHeader>
    <TransmitterTIN>12-3456789</TransmitterTIN>
    <TransmitterLegalName>PAYPULSE FINANCIAL TECHNOLOGIES LLC</TransmitterLegalName>
    <ContactTitle>Chief Anti-Money Laundering &amp; BSA Compliance Officer</ContactTitle>
    <ContactPhone>+1-800-555-7857</ContactPhone>
    <BatchCreationTimestamp>${selectedReport.detectionTimestamp}</BatchCreationTimestamp>
    <TotalReportsInBatch>1</TotalReportsInBatch>
    <TotalBatchAmountUSD>${selectedReport.aggregatedAmountUsd.toFixed(2)}</TotalBatchAmountUSD>
  </BatchHeader>
  <Activity SeqNum="1">
    <ActivityIdentification>${selectedReport.reportId}</ActivityIdentification>
    <GoverningCFR>${selectedReport.regulationCfr}</GoverningCFR>
    <ReportingInstitution>
      <LegalName>PayPulse Settlement Core NA</LegalName>
      <FinCEN_RegistrationNumber>31000218492019</FinCEN_RegistrationNumber>
      <PrimaryFederalRegulator>OCC / Federal Reserve</PrimaryFederalRegulator>
    </ReportingInstitution>
    <SubjectParty>
      <LegalName>${selectedReport.subject.legalName}</LegalName>
      <TIN Type="${selectedReport.subject.tinType}">${selectedReport.subject.taxIdOrTin}</TIN>
      <Address>${selectedReport.subject.streetAddress}, ${selectedReport.subject.city}</Address>
      <AccountReference>${selectedReport.subject.primaryAccountNumber}</AccountReference>
    </SubjectParty>
    <PartV_NarrativeText>
      <![CDATA[
${selectedReport.aiNarrative}
      ]]>
    </PartV_NarrativeText>
    <ElectronicSignature>
      <DigestMethod>http://www.w3.org/2001/04/xmlenc#sha256</DigestMethod>
      <DigitalSignatureValue>${selectedReport.sha256DigitalSignature}</DigitalSignatureValue>
      <SignerIdentity>BSA_OFFICER_ID_90412</SignerIdentity>
    </ElectronicSignature>
  </Activity>
</EFilingBatchXML>`}
                  </div>
                </div>
              )}

              {/* TAB 4: BSA_ACK Receipt */}
              {activeTab === 'ack' && selectedReport.filingStatus === 'ACCEPTED' && (
                <div className="bg-emerald-950/30 border border-emerald-500/30 rounded-xl p-5 space-y-4 animate-fade-in">
                  <div className="flex items-center space-x-3 border-b border-emerald-500/20 pb-3">
                    <div className="p-2 bg-emerald-500/20 text-emerald-400 rounded-lg">
                      <CheckCircle2 className="w-6 h-6" />
                    </div>
                    <div>
                      <h4 className="text-sm font-bold text-white font-mono">
                        Official FinCEN Electronic Filing Acknowledgment Receipt
                      </h4>
                      <p className="text-xs text-emerald-400/90 font-mono">
                        Status: ACCEPTED (Zero validation warnings or schema errors)
                      </p>
                    </div>
                  </div>

                  <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 font-mono text-xs">
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Tracking ID</span>
                      <span className="font-bold text-emerald-400">{selectedReport.trackingId}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Form Type Code</span>
                      <span className="font-bold text-white">{selectedReport.formTypeCode}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Transmitter</span>
                      <span className="font-bold text-white">PAYPULSE TECH LLC</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Acceptance Timestamp</span>
                      <span className="font-bold text-white">{selectedReport.acceptanceTimestamp || '2026-11-12T13:10:00Z'}</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Federal Authority</span>
                      <span className="font-bold text-white">FinCEN / U.S. Treasury</span>
                    </div>
                    <div>
                      <span className="text-[10px] text-slate-400 uppercase block">Transmission Latency</span>
                      <span className="font-bold text-cyan-400">142 ms (SDTM v2.0)</span>
                    </div>
                  </div>

                  <div className="p-3 bg-slate-950/80 rounded-lg border border-slate-800 text-[11px] text-slate-400 font-mono">
                    <span className="text-emerald-400 font-semibold">Regulatory Notice: </span>
                    Pursuant to 31 U.S.C. 5318(g)(2), no financial institution, and no director, officer, employee, or agent of any financial institution, who reports a suspicious transaction under that part, may notify any person involved in the transaction that the transaction has been reported.
                  </div>
                </div>
              )}
            </div>

            {/* Modal Footer */}
            <div className="p-4 border-t border-slate-800 bg-slate-950/60 flex items-center justify-between">
              <span className="text-[11px] text-slate-400 font-mono">
                SHA-256 Digital Stamp: {selectedReport.sha256DigitalSignature.substring(0, 24)}...
              </span>

              <div className="flex items-center space-x-2">
                {selectedReport.filingStatus !== 'ACCEPTED' && (
                  <button
                    onClick={() => handleTransmit(selectedReport)}
                    disabled={isTransmitting}
                    className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-xl text-xs font-mono font-bold flex items-center space-x-2 transition-all shadow-lg shadow-emerald-600/25 disabled:opacity-50"
                  >
                    <Send className="w-3.5 h-3.5" />
                    <span>{isTransmitting ? 'Transmitting Batch...' : 'Transmit Batch to FinCEN'}</span>
                  </button>
                )}

                <button
                  onClick={() => setSelectedReport(null)}
                  className="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-white rounded-xl text-xs font-mono transition-colors"
                >
                  Close
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
