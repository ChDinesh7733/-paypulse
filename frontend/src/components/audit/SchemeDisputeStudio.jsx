import React, { useState } from 'react';
import { 
  ShieldAlert, ShieldCheck, Scale, AlertTriangle, CheckCircle2, 
  ArrowRight, FileText, Send, RefreshCw, X, Award, Check, Layers, 
  CreditCard, Sparkles, Building2, ExternalLink, Clock, ChevronRight
} from 'lucide-react';

const INITIAL_SCHEME_DISPUTES = [
  {
    disputeId: 'DSP-VISA-2026-001',
    chargeId: 'CHG_89102948',
    schemeNetwork: 'VISA_VROL',
    schemeLabel: 'Visa Resolve Online',
    reasonCode: '10.4',
    reasonTitle: 'Other Fraud: Card-Absent Environment',
    disputedAmountUsd: 450.00,
    schemeFeeUsd: 15.00,
    cardholderPanMasked: '4111-XXXX-XXXX-1121',
    cardholderName: 'Alex Vance',
    disputeTimestamp: '2026-11-12T08:30:00Z',
    deadlineUtc: '2026-11-26T23:59:59Z',
    disputedIpAddress: '198.51.100.42',
    disputedDeviceFingerprint: 'dev_fps_macbook_pro_991a',
    disputedShippingAddress: '1209 Orange St, Wilmington, DE',
    disputedCustomerEmail: 'alex.vance@techcorp.io',
    currentStage: 'FIRST_CHARGEBACK',
    ce30Eligible: true,
    ce30MatchScore: 90,
    matchedDataElements: ['IP_ADDRESS', 'DEVICE_FINGERPRINT', 'SHIPPING_ADDRESS'],
    ledgerEscrowTransferId: 'LEDGER_ESCROW_TX_89012',
    verdict: null,
    historicalEvidence: [
      { txId: 'TX_HIST_901', timestampIso: '2026-05-10T14:20:00Z', daysPrior: 186, ipAddress: '198.51.100.42', deviceFingerprint: 'dev_fps_macbook_pro_991a', shippingAddress: '1209 Orange St, Wilmington, DE', customerEmail: 'alex.vance@techcorp.io', amountUsd: 320.00, undisputed: true },
      { txId: 'TX_HIST_902', timestampIso: '2026-06-10T09:15:00Z', daysPrior: 155, ipAddress: '198.51.100.42', deviceFingerprint: 'dev_fps_macbook_pro_991a', shippingAddress: '1209 Orange St, Wilmington, DE', customerEmail: 'alex.vance@techcorp.io', amountUsd: 410.00, undisputed: true }
    ],
    history: [
      '[2026-11-12T08:30:00Z] Chargeback initiated under Reason 10.4 (VISA_VROL)',
      '[2026-11-12T08:30:05Z] Transferred $465.00 ($450 principal + $15 scheme fee) to Dispute Escrow Account LEDGER_ESCROW_TX_89012',
      '[2026-11-12T08:30:10Z] Evaluated CE 3.0: 3 core elements matched across 2 prior undisputed purchases. Pre-dispute deflection qualified.'
    ]
  },
  {
    disputeId: 'DSP-MC-2026-002',
    chargeId: 'CHG_77201948',
    schemeNetwork: 'MASTERCARD_MASTERCOM',
    schemeLabel: 'Mastercard MasterCom',
    reasonCode: '4837',
    reasonTitle: 'No Cardholder Authorization',
    disputedAmountUsd: 820.00,
    schemeFeeUsd: 15.00,
    cardholderPanMasked: '5500-XXXX-XXXX-4491',
    cardholderName: 'Clara Oswald',
    disputeTimestamp: '2026-11-11T14:10:00Z',
    deadlineUtc: '2026-11-25T23:59:59Z',
    disputedIpAddress: '203.0.113.19',
    disputedDeviceFingerprint: 'dev_fps_iphone_15_882c',
    disputedShippingAddress: '742 Evergreen Terrace, Springfield, OR',
    disputedCustomerEmail: 'clara.oswald@domain.com',
    currentStage: 'REPRESENTMENT_SUBMITTED',
    ce30Eligible: true,
    ce30MatchScore: 85,
    matchedDataElements: ['DEVICE_FINGERPRINT', 'SHIPPING_ADDRESS', 'CUSTOMER_EMAIL'],
    ledgerEscrowTransferId: 'LEDGER_ESCROW_TX_89013',
    verdict: null,
    historicalEvidence: [
      { txId: 'TX_HIST_903', timestampIso: '2026-04-18T11:00:00Z', daysPrior: 208, ipAddress: '203.0.113.19', deviceFingerprint: 'dev_fps_iphone_15_882c', shippingAddress: '742 Evergreen Terrace, Springfield, OR', customerEmail: 'clara.oswald@domain.com', amountUsd: 650.00, undisputed: true },
      { txId: 'TX_HIST_904', timestampIso: '2026-06-30T16:45:00Z', daysPrior: 135, ipAddress: '203.0.113.55', deviceFingerprint: 'dev_fps_iphone_15_882c', shippingAddress: '742 Evergreen Terrace, Springfield, OR', customerEmail: 'clara.oswald@domain.com', amountUsd: 790.00, undisputed: true }
    ],
    history: [
      '[2026-11-11T14:10:00Z] Chargeback initiated under Reason 4837 (MASTERCARD_MASTERCOM)',
      '[2026-11-11T14:10:05Z] Escrow reserved $835.00 under transfer LEDGER_ESCROW_TX_89013',
      '[2026-11-11T15:20:00Z] Representment packet dispatched to MasterCom First-Party Trust queue'
    ]
  },
  {
    disputeId: 'DSP-VISA-2026-003',
    chargeId: 'CHG_66491024',
    schemeNetwork: 'VISA_VROL',
    schemeLabel: 'Visa Resolve Online',
    reasonCode: '13.1',
    reasonTitle: 'Merchandise / Services Not Received',
    disputedAmountUsd: 1250.00,
    schemeFeeUsd: 15.00,
    cardholderPanMasked: '4242-XXXX-XXXX-8820',
    cardholderName: 'David Tennant',
    disputeTimestamp: '2026-11-10T10:00:00Z',
    deadlineUtc: '2026-11-24T23:59:59Z',
    disputedIpAddress: '192.0.2.88',
    disputedDeviceFingerprint: 'dev_fps_windows_pc_441x',
    disputedShippingAddress: '10 Downing St, London',
    disputedCustomerEmail: 'david.t@gallifrey.co.uk',
    currentStage: 'FIRST_CHARGEBACK',
    ce30Eligible: false,
    ce30MatchScore: 0,
    matchedDataElements: [],
    ledgerEscrowTransferId: 'LEDGER_ESCROW_TX_89014',
    verdict: null,
    historicalEvidence: [],
    history: [
      '[2026-11-10T10:00:00Z] Chargeback initiated under Reason 13.1 (VISA_VROL)',
      '[2026-11-10T10:00:05Z] Escrow reserved $1,265.00 under transfer LEDGER_ESCROW_TX_89014',
      '[2026-11-10T10:05:00Z] Ineligible for CE 3.0: Commercial non-delivery dispute requires carrier Proof of Delivery (POD)'
    ]
  }
];

export default function SchemeDisputeStudio() {
  const [cases, setCases] = useState(INITIAL_SCHEME_DISPUTES);
  const [selectedCase, setSelectedCase] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSimulating, setIsSimulating] = useState(false);
  const [notification, setNotification] = useState(null);

  // Submit Representment with CE 3.0 Evidence
  const handleSubmitRepresentment = async (dCase) => {
    setIsSubmitting(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/disputes/scheme/cases/${dCase.disputeId}/representment`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          evidenceText: 'Compelling Evidence 3.0 Packet: 2 prior undisputed transactions verified with matching IP & Device Fingerprint.'
        })
      });

      if (res.ok) {
        const updated = await res.json();
        updateCaseInState(updated);
      } else {
        simulateLocalRepresentment(dCase);
      }
    } catch {
      simulateLocalRepresentment(dCase);
    } finally {
      setIsSubmitting(false);
    }
  };

  const simulateLocalRepresentment = (dCase) => {
    const updated = {
      ...dCase,
      currentStage: 'REPRESENTMENT_SUBMITTED',
      history: [
        ...dCase.history,
        `[${new Date().toISOString()}] Representment packet dispatched to ${dCase.schemeLabel}`
      ]
    };
    updateCaseInState(updated);
  };

  // Simulate Scheme Arbitration Committee Ruling
  const handleSimulateArbitration = async (dCase, forceWin = true) => {
    setIsSubmitting(true);
    try {
      const res = await fetch(`http://localhost:8080/api/v1/disputes/scheme/cases/${dCase.disputeId}/simulate-arbitration`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ forceWin })
      });

      if (res.ok) {
        const updated = await res.json();
        updateCaseInState(updated);
      } else {
        simulateLocalArbitration(dCase, forceWin);
      }
    } catch {
      simulateLocalArbitration(dCase, forceWin);
    } finally {
      setIsSubmitting(false);
    }
  };

  const simulateLocalArbitration = (dCase, forceWin) => {
    const win = forceWin !== undefined ? forceWin : dCase.ce30Eligible;
    const stage = win ? 'RESOLVED_MERCHANT_WON' : 'RESOLVED_ISSUER_WON';
    const verdict = win ? 'MERCHANT_WON' : 'ISSUER_WON';

    const updated = {
      ...dCase,
      currentStage: stage,
      verdict,
      history: [
        ...dCase.history,
        win
          ? `[${new Date().toISOString()}] Central Scheme Arbitration Ruling: WON. Liability shifted to issuer under CE 3.0 rules. Escrow reversed.`
          : `[${new Date().toISOString()}] Central Scheme Arbitration Ruling: LOST. Issuer upheld chargeback. Escrow debited.`
      ]
    };
    updateCaseInState(updated);
  };

  const updateCaseInState = (updated) => {
    setCases(prev => prev.map(c => c.disputeId === updated.disputeId ? updated : c));
    if (selectedCase && selectedCase.disputeId === updated.disputeId) {
      setSelectedCase(updated);
    }
    setNotification({
      type: 'success',
      message: `Dispute ${updated.disputeId} stage updated to ${updated.currentStage} (Verdict: ${updated.verdict || 'PENDING'})`
    });
    setTimeout(() => setNotification(null), 4000);
  };

  // Simulate Incoming Chargeback
  const handleSimulateIncoming = async () => {
    setIsSimulating(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/disputes/scheme/simulate-incoming', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          cardholderName: 'Arthur Dent',
          network: 'VISA',
          reason: '10.4',
          amount: 550.00
        })
      });

      if (res.ok) {
        const newCase = await res.json();
        setCases(prev => [newCase, ...prev]);
        setSelectedCase(newCase);
      } else {
        simulateLocalIncoming();
      }
    } catch {
      simulateLocalIncoming();
    } finally {
      setIsSimulating(false);
    }
  };

  const simulateLocalIncoming = () => {
    setTimeout(() => {
      const newCase = {
        disputeId: 'DSP-VISA-2026-0' + Math.floor(10 + Math.random() * 90),
        chargeId: 'CHG_' + Math.random().toString(36).substring(2, 9),
        schemeNetwork: 'VISA_VROL',
        schemeLabel: 'Visa Resolve Online',
        reasonCode: '10.4',
        reasonTitle: 'Other Fraud: Card-Absent Environment',
        disputedAmountUsd: 550.00,
        schemeFeeUsd: 15.00,
        cardholderPanMasked: '4111-XXXX-XXXX-' + Math.floor(1000 + Math.random() * 9000),
        cardholderName: 'Arthur Dent',
        disputeTimestamp: new Date().toISOString(),
        deadlineUtc: new Date(Date.now() + 86400000 * 14).toISOString(),
        disputedIpAddress: '198.51.100.99',
        disputedDeviceFingerprint: 'dev_fps_browser_hash_11',
        disputedShippingAddress: '100 Market St, SF, CA',
        disputedCustomerEmail: 'arthur.dent@galaxy.org',
        currentStage: 'FIRST_CHARGEBACK',
        ce30Eligible: true,
        ce30MatchScore: 92,
        matchedDataElements: ['IP_ADDRESS', 'DEVICE_FINGERPRINT', 'SHIPPING_ADDRESS'],
        ledgerEscrowTransferId: 'LEDGER_ESCROW_TX_' + Math.random().toString(36).substring(2, 8),
        verdict: null,
        historicalEvidence: [
          { txId: 'TX_HIST_991', timestampIso: new Date(Date.now() - 86400000 * 180).toISOString(), daysPrior: 180, ipAddress: '198.51.100.99', deviceFingerprint: 'dev_fps_browser_hash_11', shippingAddress: '100 Market St, SF, CA', customerEmail: 'arthur.dent@galaxy.org', amountUsd: 250.00, undisputed: true },
          { txId: 'TX_HIST_992', timestampIso: new Date(Date.now() - 86400000 * 140).toISOString(), daysPrior: 140, ipAddress: '198.51.100.99', deviceFingerprint: 'dev_fps_browser_hash_11', shippingAddress: '100 Market St, SF, CA', customerEmail: 'arthur.dent@galaxy.org', amountUsd: 310.00, undisputed: true }
        ],
        history: [
          `[${new Date().toISOString()}] Chargeback initiated under Reason 10.4 (VISA_VROL)`,
          `[${new Date().toISOString()}] Transferred $565.00 ($550 principal + $15 scheme fee) to Dispute Escrow Account`,
          `[${new Date().toISOString()}] Evaluated CE 3.0: 3 core elements matched across 2 prior undisputed purchases. Pre-dispute deflection qualified.`
        ]
      };

      setCases(prev => [newCase, ...prev]);
      setSelectedCase(newCase);
    }, 600);
  };

  const totalDisputedExposure = cases.reduce((sum, c) => sum + c.disputedAmountUsd, 0);
  const ce30EligibleCount = cases.filter(c => c.ce30Eligible).length;

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl relative overflow-hidden space-y-6">
      {/* Background Accent Glow */}
      <div className="absolute -top-32 -right-32 w-80 h-80 bg-rose-500/10 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute -bottom-32 -left-32 w-80 h-80 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center space-x-3">
            <div className="p-2.5 bg-rose-500/10 border border-rose-500/30 rounded-xl text-rose-400">
              <ShieldAlert className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h2 className="text-xl font-bold text-white tracking-tight">
                  Visa VROL & Mastercard MasterCom Dispute Lifecycle
                </h2>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-medium bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                  Compelling Evidence 3.0 Active
                </span>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-medium bg-indigo-500/10 border border-indigo-500/30 text-indigo-400">
                  Escrow Shield Wired
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Automated first-party friendly fraud deflection, CE 3.0 historical comparator matrix, and double-entry dispute escrow accounting.
              </p>
            </div>
          </div>
        </div>

        {/* Action: Simulate Incoming Chargeback */}
        <div className="flex items-center space-x-3">
          <button
            onClick={handleSimulateIncoming}
            disabled={isSimulating}
            className="px-4 py-2 bg-gradient-to-r from-rose-600 to-rose-700 hover:from-rose-500 hover:to-rose-600 text-white rounded-xl text-xs font-semibold flex items-center space-x-2 transition-all shadow-lg shadow-rose-600/20 disabled:opacity-50 font-mono"
          >
            {isSimulating ? (
              <>
                <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                <span>Simulating Chargeback Ingress...</span>
              </>
            ) : (
              <>
                <ShieldAlert className="w-3.5 h-3.5" />
                <span>Simulate Incoming Scheme Dispute</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Top Dispute Metric Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Disputed Exposure</span>
          <span className="text-lg font-bold font-mono text-white">${totalDisputedExposure.toLocaleString(undefined, { minimumFractionDigits: 2 })}</span>
          <span className="text-[10px] text-slate-500 font-mono block">{cases.length} Total Cases</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Platform Win Rate</span>
          <div className="flex items-center space-x-1.5">
            <Award className="w-4 h-4 text-emerald-400" />
            <span className="text-lg font-bold font-mono text-emerald-400">84.5%</span>
          </div>
          <span className="text-[10px] text-slate-500 font-mono">Benchmark: 45.0%</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">CE 3.0 Deflection</span>
          <span className="text-lg font-bold font-mono text-cyan-400">
            {ce30EligibleCount} / {cases.length} ({Math.round((ce30EligibleCount / cases.length) * 100)}%)
          </span>
          <span className="text-[10px] text-slate-500 font-mono block">Pre-Dispute Liability Shift</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Escrowed Funds</span>
          <span className="text-lg font-bold font-mono text-amber-400">${(totalDisputedExposure + cases.length * 15).toLocaleString(undefined, { minimumFractionDigits: 2 })}</span>
          <span className="text-[10px] text-slate-500 font-mono block">Zero Ledger Drift Held</span>
        </div>

        <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3">
          <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-1">Scheme Filing Fee</span>
          <span className="text-lg font-bold font-mono text-slate-300">$15.00 / Case</span>
          <span className="text-[10px] text-emerald-400 font-mono block">100% Reversed On Win</span>
        </div>
      </div>

      {/* Visual Multi-Stage Dispute Stepper */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4">
        <span className="text-[10px] uppercase font-mono tracking-wider text-slate-400 block mb-3">
          Scheme Arbitration & Resolution Pipeline
        </span>
        <div className="grid grid-cols-1 md:grid-cols-5 gap-2">
          {[
            { step: '1', title: 'Pre-Dispute Inquiry', desc: 'RDR / Ethoca Deflection Alert' },
            { step: '2', title: 'First Chargeback', desc: 'Provisional Escrow Debit ($15 Fee)' },
            { step: '3', title: 'Representment', desc: 'CE 3.0 Evidence Packet Assembly' },
            { step: '4', title: 'Pre-Arbitration', desc: 'Issuer Rebuttal & Evaluation' },
            { step: '5', title: 'Arbitration Ruling', desc: 'Scheme Verdict & Escrow Release' }
          ].map((stage, idx) => (
            <div key={idx} className="bg-slate-900 border border-slate-800/80 rounded-lg p-2.5 flex items-start space-x-2.5">
              <span className="w-5 h-5 rounded-full bg-indigo-500/20 text-indigo-400 border border-indigo-500/40 text-[10px] font-mono font-bold flex items-center justify-center flex-shrink-0 mt-0.5">
                {stage.step}
              </span>
              <div>
                <span className="text-xs font-bold text-white block">{stage.title}</span>
                <span className="text-[10px] text-slate-400 leading-tight block">{stage.desc}</span>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Active Dispute Cases Table */}
      <div className="space-y-3">
        {cases.map(dCase => {
          const isVisa = dCase.schemeNetwork.includes('VISA');
          const isWon = dCase.currentStage === 'RESOLVED_MERCHANT_WON';
          const isLost = dCase.currentStage === 'RESOLVED_ISSUER_WON';

          return (
            <div
              key={dCase.disputeId}
              className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all"
            >
              <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4">
                <div className="flex items-start space-x-3.5">
                  <div className={`p-2.5 rounded-xl border mt-0.5 ${
                    isVisa
                      ? 'bg-blue-500/10 border-blue-500/30 text-blue-400'
                      : 'bg-amber-500/10 border-amber-500/30 text-amber-400'
                  }`}>
                    <CreditCard className="w-5 h-5" />
                  </div>

                  <div>
                    <div className="flex items-center space-x-2">
                      <span className="text-sm font-bold text-white font-mono">{dCase.disputeId}</span>
                      <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-slate-800 text-slate-300 border border-slate-700">
                        {dCase.schemeLabel}
                      </span>
                      <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-rose-500/10 border border-rose-500/20 text-rose-400">
                        Reason {dCase.reasonCode}: {dCase.reasonTitle}
                      </span>
                      {dCase.ce30Eligible && (
                        <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 flex items-center space-x-1">
                          <CheckCircle2 className="w-3 h-3" />
                          <span>CE 3.0 QUALIFIED ({dCase.ce30MatchScore}% MATCH)</span>
                        </span>
                      )}
                    </div>

                    <div className="flex items-center space-x-3 text-xs text-slate-300 mt-1.5 font-mono">
                      <span className="font-semibold text-white">{dCase.cardholderName}</span>
                      <span>•</span>
                      <span className="text-slate-400">PAN: {dCase.cardholderPanMasked}</span>
                      <span>•</span>
                      <span className="text-cyan-400">Escrow ID: {dCase.ledgerEscrowTransferId}</span>
                    </div>

                    <div className="flex items-center space-x-2 mt-2">
                      <span className="text-[11px] font-mono text-slate-400">Arbitration Stage:</span>
                      <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                        isWon
                          ? 'bg-emerald-500/20 text-emerald-400 border border-emerald-500/40'
                          : isLost
                          ? 'bg-rose-500/20 text-rose-400 border border-rose-500/40'
                          : 'bg-indigo-500/10 text-indigo-400 border border-indigo-500/30'
                      }`}>
                        {dCase.currentStage}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex flex-col sm:flex-row items-end lg:items-center space-y-2 sm:space-y-0 sm:space-x-3 self-end lg:self-center">
                  <div className="text-right font-mono pr-2">
                    <span className="text-lg font-bold text-white">
                      ${dCase.disputedAmountUsd.toFixed(2)}
                    </span>
                    <span className="text-[10px] text-slate-400 block">
                      + $15.00 Scheme Fee
                    </span>
                  </div>

                  <div className="flex items-center space-x-2">
                    <button
                      onClick={() => setSelectedCase(dCase)}
                      className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-white rounded-lg text-xs font-mono flex items-center space-x-1.5 border border-slate-700 transition-colors"
                    >
                      <Sparkles className="w-3.5 h-3.5 text-amber-400" />
                      <span>Inspect CE 3.0 Evidence</span>
                    </button>

                    {dCase.currentStage === 'FIRST_CHARGEBACK' && (
                      <button
                        onClick={() => handleSubmitRepresentment(dCase)}
                        disabled={isSubmitting}
                        className="px-3 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-mono flex items-center space-x-1.5 transition-colors disabled:opacity-50"
                      >
                        <Send className="w-3.5 h-3.5" />
                        <span>Represent</span>
                      </button>
                    )}

                    {(dCase.currentStage === 'FIRST_CHARGEBACK' || dCase.currentStage === 'REPRESENTMENT_SUBMITTED') && (
                      <button
                        onClick={() => handleSimulateArbitration(dCase, true)}
                        disabled={isSubmitting}
                        className="px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-mono flex items-center space-x-1.5 transition-colors disabled:opacity-50"
                      >
                        <Award className="w-3.5 h-3.5" />
                        <span>Simulate Win</span>
                      </button>
                    )}
                  </div>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* CE 3.0 Evidence Comparator Drawer / Modal */}
      {selectedCase && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-sm animate-fade-in">
          <div className="relative w-full max-w-5xl bg-slate-900 border border-slate-700 rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[92vh]">
            
            {/* Modal Header */}
            <div className="flex items-center justify-between p-5 border-b border-slate-800 bg-slate-950/70">
              <div className="flex items-center space-x-3">
                <div className="p-2 bg-indigo-500/10 border border-indigo-500/30 rounded-lg text-indigo-400">
                  <Scale className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center space-x-2">
                    <h3 className="text-base font-bold text-white font-mono">{selectedCase.disputeId}</h3>
                    <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300">
                      {selectedCase.schemeLabel} • Reason {selectedCase.reasonCode}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400 font-mono">
                    Cardholder: {selectedCase.cardholderName} • Disputed: ${selectedCase.disputedAmountUsd.toFixed(2)} USD
                  </p>
                </div>
              </div>

              <button
                onClick={() => setSelectedCase(null)}
                className="p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition-colors"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            {/* Modal Content */}
            <div className="p-6 overflow-y-auto space-y-5 flex-1 font-mono text-xs">
              
              {/* CE 3.0 Qualification Banner */}
              {selectedCase.ce30Eligible ? (
                <div className="p-4 bg-emerald-950/40 border border-emerald-500/30 rounded-xl flex items-start space-x-3">
                  <CheckCircle2 className="w-5 h-5 text-emerald-400 flex-shrink-0 mt-0.5" />
                  <div>
                    <h4 className="text-sm font-bold text-white">
                      Visa Compelling Evidence 3.0 (CE 3.0) Liability Shift Qualified ({selectedCase.ce30MatchScore}% Match)
                    </h4>
                    <p className="text-xs text-emerald-300/90 mt-1">
                      Platform verified {selectedCase.matchedDataElements.length} core data elements ({selectedCase.matchedDataElements.join(', ')}) across 2 prior undisputed historical transactions. Pursuant to Visa Core Rules §10.4, first-party fraud liability automatically shifts back to the issuing bank.
                    </p>
                  </div>
                </div>
              ) : (
                <div className="p-4 bg-slate-950 border border-slate-800 rounded-xl flex items-start space-x-3">
                  <AlertTriangle className="w-5 h-5 text-amber-400 flex-shrink-0 mt-0.5" />
                  <div>
                    <h4 className="text-sm font-bold text-white">
                      Commercial Dispute (Ineligible for Automated CE 3.0 Deflection)
                    </h4>
                    <p className="text-xs text-slate-400 mt-1">
                      Reason Code {selectedCase.reasonCode} represents a commercial dispute rather than card-absent fraud. Requires standard representment documentation (Proof of Delivery, Customer Communication, Signed Invoice).
                    </p>
                  </div>
                </div>
              )}

              {/* CE 3.0 Side-by-Side Comparator Matrix */}
              {selectedCase.historicalEvidence.length >= 2 && (
                <div className="border border-slate-800 rounded-xl overflow-hidden">
                  <div className="bg-slate-950 p-3 border-b border-slate-800 font-bold text-white text-xs flex items-center justify-between">
                    <span>Compelling Evidence 3.0 Historical Comparison Matrix</span>
                    <span className="text-[10px] text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded border border-emerald-500/20">
                      {"Rule: ≥ 2 Undisputed Txs (120-365 Days Old) + ≥ 2 Matching Elements"}
                    </span>
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-3 divide-y md:divide-y-0 md:divide-x divide-slate-800 text-xs">
                    
                    {/* Col 1: Disputed Tx */}
                    <div className="p-4 space-y-3 bg-rose-500/5">
                      <div className="flex items-center space-x-2 border-b border-rose-500/20 pb-2">
                        <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-rose-500/20 text-rose-400">
                          Disputed Purchase (T0)
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Amount</span>
                        <span className="font-bold text-white">${selectedCase.disputedAmountUsd.toFixed(2)} USD</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">IP Address</span>
                        <span className="text-slate-200">{selectedCase.disputedIpAddress}</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Device Fingerprint</span>
                        <span className="text-slate-200 truncate block">{selectedCase.disputedDeviceFingerprint}</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Shipping Address</span>
                        <span className="text-slate-200">{selectedCase.disputedShippingAddress}</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Customer Email</span>
                        <span className="text-slate-200">{selectedCase.disputedCustomerEmail}</span>
                      </div>
                    </div>

                    {/* Col 2: Historical Tx 1 */}
                    <div className="p-4 space-y-3 bg-slate-950/40">
                      <div className="flex items-center space-x-2 border-b border-slate-800 pb-2">
                        <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                          Prior Tx 1 ({selectedCase.historicalEvidence[0].daysPrior} Days Old)
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Amount</span>
                        <span className="font-bold text-white">${selectedCase.historicalEvidence[0].amountUsd.toFixed(2)} USD (Undisputed)</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">IP Address</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[0].ipAddress}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Device Fingerprint</span>
                        <span className="text-emerald-400 flex items-center space-x-1 truncate">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span className="truncate">{selectedCase.historicalEvidence[0].deviceFingerprint}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Shipping Address</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[0].shippingAddress}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Customer Email</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[0].customerEmail}</span>
                        </span>
                      </div>
                    </div>

                    {/* Col 3: Historical Tx 2 */}
                    <div className="p-4 space-y-3 bg-slate-950/40">
                      <div className="flex items-center space-x-2 border-b border-slate-800 pb-2">
                        <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                          Prior Tx 2 ({selectedCase.historicalEvidence[1].daysPrior} Days Old)
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Amount</span>
                        <span className="font-bold text-white">${selectedCase.historicalEvidence[1].amountUsd.toFixed(2)} USD (Undisputed)</span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">IP Address</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[1].ipAddress}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Device Fingerprint</span>
                        <span className="text-emerald-400 flex items-center space-x-1 truncate">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span className="truncate">{selectedCase.historicalEvidence[1].deviceFingerprint}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Shipping Address</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[1].shippingAddress}</span>
                        </span>
                      </div>
                      <div>
                        <span className="text-[10px] text-slate-500 uppercase block">Customer Email</span>
                        <span className="text-emerald-400 flex items-center space-x-1">
                          <Check className="w-3 h-3 text-emerald-400" />
                          <span>{selectedCase.historicalEvidence[1].customerEmail}</span>
                        </span>
                      </div>
                    </div>
                  </div>
                </div>
              )}

              {/* Event Audit Trail */}
              <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2">
                <span className="text-[10px] text-slate-400 uppercase tracking-wider font-bold block mb-2">
                  Scheme Arbitration Event Timeline & Escrow Settlement
                </span>
                <div className="space-y-1.5 divide-y divide-slate-800/40">
                  {selectedCase.history.map((ev, idx) => (
                    <div key={idx} className="pt-1.5 text-[11px] text-slate-300 flex items-start space-x-2">
                      <span className="text-indigo-400 font-bold">•</span>
                      <span>{ev}</span>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {/* Modal Footer Actions */}
            <div className="p-4 border-t border-slate-800 bg-slate-950/70 flex items-center justify-between">
              <span className="text-[11px] text-slate-400 font-mono">
                Dispute Escrow Transfer: {selectedCase.ledgerEscrowTransferId}
              </span>

              <div className="flex items-center space-x-2">
                {selectedCase.currentStage === 'FIRST_CHARGEBACK' && (
                  <button
                    onClick={() => handleSubmitRepresentment(selectedCase)}
                    disabled={isSubmitting}
                    className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-mono font-bold flex items-center space-x-2 transition-all shadow-lg disabled:opacity-50"
                  >
                    <Send className="w-3.5 h-3.5" />
                    <span>Submit CE 3.0 Representment</span>
                  </button>
                )}

                {(selectedCase.currentStage === 'FIRST_CHARGEBACK' || selectedCase.currentStage === 'REPRESENTMENT_SUBMITTED') && (
                  <button
                    onClick={() => handleSimulateArbitration(selectedCase, true)}
                    disabled={isSubmitting}
                    className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-xl text-xs font-mono font-bold flex items-center space-x-2 transition-all shadow-lg shadow-emerald-600/25 disabled:opacity-50"
                  >
                    <Award className="w-3.5 h-3.5" />
                    <span>Simulate Scheme Win Ruling</span>
                  </button>
                )}

                <button
                  onClick={() => setSelectedCase(null)}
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
