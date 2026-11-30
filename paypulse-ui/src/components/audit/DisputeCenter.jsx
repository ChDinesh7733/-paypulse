import React, { useState } from 'react';
import { ShieldAlert, AlertTriangle, CheckCircle2, Clock, Upload, FileCheck, ArrowRight, XCircle, RefreshCw } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

const INITIAL_DISPUTES = [
  {
    id: 'dsp_981a',
    txRef: 'PAY-20261111-006',
    customerName: 'Aarav Sharma (HDFC)',
    amount: 14500.00,
    reason: 'Unrecognized Transaction (Fraudulent Card Swipe Claim)',
    status: 'NEEDS_RESPONSE',
    deadline: '3 days left',
    evidenceSubmitted: false,
    cardNetwork: 'Visa Secure',
    filingDate: '2026-11-10'
  },
  {
    id: 'dsp_882b',
    txRef: 'PAY-20261111-007',
    customerName: 'Priya Mehta (ICICI)',
    amount: 8200.00,
    reason: 'Merchandise/Service Non-Delivery Claim',
    status: 'UNDER_REVIEW',
    deadline: 'Arbitration pending',
    evidenceSubmitted: true,
    cardNetwork: 'Mastercard ID Check',
    filingDate: '2026-11-08'
  },
  {
    id: 'dsp_773c',
    txRef: 'PAY-20261111-008',
    customerName: 'Rohan Gupta (Axis)',
    amount: 35000.00,
    reason: 'Suspected Session Hijacking / Velocity Surge',
    status: 'WON',
    deadline: 'Resolved',
    evidenceSubmitted: true,
    cardNetwork: 'RuPay EMV 3DS',
    filingDate: '2026-11-04'
  },
  {
    id: 'dsp_664d',
    txRef: 'PAY-20261111-009',
    customerName: 'Ananya Verma (SBI)',
    amount: 2500.00,
    reason: 'Duplicate Charge On Interbank Retry',
    status: 'LOST_REFUNDED',
    deadline: 'Settled',
    evidenceSubmitted: false,
    cardNetwork: 'UPI Autopay',
    filingDate: '2026-11-01'
  }
];

export default function DisputeCenter() {
  const { sendPayment } = useWallet();
  const [disputes, setDisputes] = useState(INITIAL_DISPUTES);
  const [selectedDispute, setSelectedDispute] = useState(null);
  const [actionAlert, setActionAlert] = useState(null);
  const [isProcessing, setIsProcessing] = useState(false);

  const totalAtRisk = disputes
    .filter(d => d.status === 'NEEDS_RESPONSE' || d.status === 'UNDER_REVIEW')
    .reduce((acc, curr) => acc + curr.amount, 0);

  const handleSubmitEvidence = async (dispute) => {
    setIsProcessing(true);
    await new Promise(r => setTimeout(r, 650));

    setDisputes(prev => prev.map(d => {
      if (d.id === dispute.id) {
        return {
          ...d,
          evidenceSubmitted: true,
          status: 'UNDER_REVIEW',
          deadline: 'Arbitration underway (48h)'
        };
      }
      return d;
    }));

    setActionAlert({
      type: 'success',
      message: `Cryptographic PDF receipt and KYC audit log submitted to ${dispute.cardNetwork} arbitration panel for case ${dispute.id}.`
    });

    setIsProcessing(false);
  };

  const handleSimulateArbitrationWin = async (dispute) => {
    setIsProcessing(true);
    await new Promise(r => setTimeout(r, 650));

    setDisputes(prev => prev.map(d => {
      if (d.id === dispute.id) {
        return {
          ...d,
          status: 'WON',
          deadline: 'Arbitration Won (Collateral Restored)'
        };
      }
      return d;
    }));

    setActionAlert({
      type: 'success',
      message: `Arbitration Decision: WON! Network verified valid 2FA authentication and proof of delivery for ${dispute.id}. ₹${dispute.amount.toLocaleString()} restored from escrow.`
    });

    setIsProcessing(false);
  };

  const handleAcceptDispute = async (dispute) => {
    setIsProcessing(true);
    await new Promise(r => setTimeout(r, 650));

    sendPayment({
      recipient: `Chargeback Settlement: ${dispute.customerName}`,
      amount: dispute.amount,
      description: `Accepted chargeback case ${dispute.id} - Disputed amount returned to cardholder`
    });

    setDisputes(prev => prev.map(d => {
      if (d.id === dispute.id) {
        return {
          ...d,
          status: 'LOST_REFUNDED',
          deadline: 'Refunded via Ledger'
        };
      }
      return d;
    }));

    setActionAlert({
      type: 'info',
      message: `Dispute accepted. Full refund of ₹${dispute.amount.toLocaleString()} issued to customer with automatic double-entry ledger offset.`
    });

    setIsProcessing(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-rose-500/10 border border-rose-500/20 text-rose-400 rounded-xl">
            <ShieldAlert className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Dispute & Chargeback Resolution Hub
              </h3>
              <span className="text-[10px] font-mono bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 px-2 py-0.5 rounded-full">
                Visa/Mastercard 3DS
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Automated arbitration defense, evidence submission, and collateral escrow management
            </p>
          </div>
        </div>

        {/* Dispute Rate Metric */}
        <div className="flex items-center space-x-2 font-mono text-xs">
          <div className="bg-slate-950 px-3.5 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="text-slate-400">Dispute Rate:</span>
            <span className="text-emerald-400 font-bold">0.07%</span>
            <span className="text-slate-500 text-[10px]">(Visa limit: 0.90%)</span>
          </div>
        </div>
      </div>

      {/* Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="text-[10px] font-mono uppercase text-slate-400">Escrow Hold Balance</div>
          <div className="text-base font-bold text-amber-400 font-mono mt-1">
            ₹{totalAtRisk.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">Under Active Dispute Review</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="text-[10px] font-mono uppercase text-slate-400">Merchant Win Rate</div>
          <div className="text-base font-bold text-emerald-400 font-mono mt-1">
            82.4%
          </div>
          <div className="text-[10px] text-emerald-400/80 font-mono mt-0.5">With Automated Digital Proofs</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="text-[10px] font-mono uppercase text-slate-400">Arbitration Turnaround</div>
          <div className="text-base font-bold text-indigo-300 font-mono mt-1">
            4.2 Days
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">Industry Average: 21 Days</div>
        </div>
      </div>

      {/* Action Notification Alert */}
      {actionAlert && (
        <div className={`p-3.5 rounded-xl border text-xs flex items-center justify-between animate-fade-in ${
          actionAlert.type === 'success'
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
            : 'bg-indigo-500/10 border-indigo-500/30 text-indigo-300'
        }`}>
          <div className="flex items-center space-x-2">
            <CheckCircle2 className="w-4 h-4 flex-shrink-0" />
            <span>{actionAlert.message}</span>
          </div>
          <button
            onClick={() => setActionAlert(null)}
            className="text-slate-400 hover:text-white ml-2 text-xs"
          >
            ✕
          </button>
        </div>
      )}

      {/* Dispute Cases Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {disputes.map((caseItem) => {
          const isPending = caseItem.status === 'NEEDS_RESPONSE';
          const isUnderReview = caseItem.status === 'UNDER_REVIEW';
          const isWon = caseItem.status === 'WON';
          const isLost = caseItem.status === 'LOST_REFUNDED';

          return (
            <div
              key={caseItem.id}
              className="bg-slate-950/60 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-3 relative overflow-hidden"
            >
              {/* Header */}
              <div className="flex items-start justify-between">
                <div>
                  <div className="flex items-center space-x-2">
                    <span className="text-sm font-semibold text-white tracking-tight">{caseItem.customerName}</span>
                    <span className="text-[10px] font-mono bg-slate-800 text-slate-400 px-1.5 py-0.5 rounded">
                      {caseItem.cardNetwork}
                    </span>
                  </div>
                  <p className="text-[11px] text-slate-400 font-mono mt-0.5">
                    Case Ref: <span className="text-indigo-400">{caseItem.id}</span> • Tx: {caseItem.txRef}
                  </p>
                </div>

                <span className={`text-[10px] font-mono px-2 py-0.5 rounded-full border ${
                  isWon
                    ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-400'
                    : isLost
                    ? 'bg-rose-500/10 border-rose-500/30 text-rose-400'
                    : isUnderReview
                    ? 'bg-indigo-500/10 border-indigo-500/30 text-indigo-400'
                    : 'bg-amber-500/10 border-amber-500/30 text-amber-400 animate-pulse'
                }`}>
                  {caseItem.status.replace('_', ' ')}
                </span>
              </div>

              {/* Dispute Details */}
              <div className="bg-slate-900/80 p-3 rounded-lg border border-slate-800/80 space-y-1.5 text-xs font-mono">
                <div className="flex justify-between items-center">
                  <span className="text-slate-400 text-[10px] uppercase">Disputed Amount</span>
                  <span className="text-sm font-bold text-white">
                    ₹{caseItem.amount.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                  </span>
                </div>
                <div className="text-[11px] text-slate-300 font-sans">
                  <strong>Reason:</strong> {caseItem.reason}
                </div>
                <div className="flex justify-between items-center text-[10px] text-slate-400 pt-1 border-t border-slate-800/80">
                  <span>Filed: {caseItem.filingDate}</span>
                  <span className="text-indigo-300">{caseItem.deadline}</span>
                </div>
              </div>

              {/* Actions */}
              <div className="flex flex-wrap items-center justify-end gap-2 pt-1 text-xs">
                {isPending && (
                  <>
                    <button
                      onClick={() => handleAcceptDispute(caseItem)}
                      disabled={isProcessing}
                      className="px-3 py-1 bg-slate-800 hover:bg-slate-700 text-slate-300 border border-slate-700 rounded-lg transition-colors text-[11px]"
                    >
                      Accept & Refund
                    </button>
                    <button
                      onClick={() => handleSubmitEvidence(caseItem)}
                      disabled={isProcessing}
                      className="flex items-center space-x-1 px-3.5 py-1 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg transition-colors font-medium text-[11px] shadow-sm"
                    >
                      <Upload className="w-3 h-3" />
                      <span>Submit Digital Evidence</span>
                    </button>
                  </>
                )}

                {isUnderReview && (
                  <button
                    onClick={() => handleSimulateArbitrationWin(caseItem)}
                    disabled={isProcessing}
                    className="flex items-center space-x-1.5 px-3.5 py-1 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg transition-colors font-medium text-[11px] shadow-sm"
                  >
                    <CheckCircle2 className="w-3 h-3" />
                    <span>Simulate Arbitration Verdict (Win)</span>
                  </button>
                )}

                {(isWon || isLost) && (
                  <span className="text-[11px] text-slate-400 font-mono flex items-center space-x-1">
                    <FileCheck className="w-3.5 h-3.5 text-slate-400" />
                    <span>Case Closed & Archived</span>
                  </span>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
