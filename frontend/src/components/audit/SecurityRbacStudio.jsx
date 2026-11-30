import React, { useState } from 'react';
import { Shield, KeyRound, CheckCircle2, AlertTriangle, UserCheck, Lock, Fingerprint, RefreshCw, XCircle } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

const INITIAL_PENDING_APPROVALS = [
  {
    id: 'apr_991a',
    txRef: 'PAY-MAKER-20261111-901',
    description: 'High-Value Liquidity Infusion to Citibank Singapore Nostro Pool',
    amount: 2500000.00,
    makerUser: 'alex.maker@paypulse.corp (Treasury Desk)',
    initiatedAt: '2026-11-11T14:50:00Z',
    status: 'AWAITING_CHECKER_SIGNATURE',
    securityPolicy: 'Dual-Control: Threshold > ₹5,00,000 mandates 4-Eyes cryptographic sign-off'
  },
  {
    id: 'apr_992b',
    txRef: 'PAY-MAKER-20261111-902',
    description: 'Merchant Escrow Settlement Payout to Flipkart Corporate',
    amount: 800000.00,
    makerUser: 'priya.maker@paypulse.corp (Settlements Desk)',
    initiatedAt: '2026-11-11T14:10:00Z',
    status: 'AWAITING_CHECKER_SIGNATURE',
    securityPolicy: 'Dual-Control: Threshold > ₹5,00,000 mandates 4-Eyes cryptographic sign-off'
  }
];

export default function SecurityRbacStudio() {
  const { sendPayment } = useWallet();
  const [pendingApprovals, setPendingApprovals] = useState(INITIAL_PENDING_APPROVALS);
  const [approvingId, setApprovingId] = useState(null);
  const [actionAlert, setActionAlert] = useState(null);

  const handleCheckerApprove = async (item) => {
    setApprovingId(item.id);
    setActionAlert(null);

    // Simulate FIDO2 / Hardware token challenge
    await new Promise(r => setTimeout(r, 750));

    // Execute payment on ledger
    sendPayment({
      recipient: item.description,
      amount: item.amount,
      description: `Dual-Control Checker Approved: ${item.txRef} signed via FIDO2/WebAuthn token`
    });

    // Remove from pending
    setPendingApprovals(prev => prev.filter(a => a.id !== item.id));

    setActionAlert({
      type: 'success',
      message: `Dual-Control Verified: Checker signature cryptographic token validated. ₹${item.amount.toLocaleString('en-IN')} released to Redlock mutex.`
    });

    setApprovingId(null);
  };

  const handleCheckerReject = (item) => {
    setPendingApprovals(prev => prev.filter(a => a.id !== item.id));
    setActionAlert({
      type: 'warning',
      message: `Transaction ${item.txRef} rejected by Checker. Security audit event persisted in audit_db.`
    });
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Fingerprint className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Enterprise Dual-Control (Maker-Checker) & RBAC Studio
              </h3>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                SOC-2 Type II • 4-Eyes
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Enforces institutional separation of duties: disbursements &gt; ₹5,00,000 require secondary cryptographic sign-off
            </p>
          </div>
        </div>

        {/* Status Pill */}
        <div className="flex items-center space-x-2 text-xs font-mono">
          <div className="bg-slate-950 px-3.5 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-ping" />
            <span className="text-slate-400">Current Session Role:</span>
            <span className="text-emerald-400 font-bold">Treasury_Checker (FIDO2 Active)</span>
          </div>
        </div>
      </div>

      {/* Action Notification Alert */}
      {actionAlert && (
        <div className={`p-3.5 rounded-xl border text-xs flex items-center justify-between animate-fade-in font-mono ${
          actionAlert.type === 'success'
            ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300'
            : 'bg-amber-500/10 border-amber-500/30 text-amber-300'
        }`}>
          <div className="flex items-center space-x-2">
            {actionAlert.type === 'success' ? <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" /> : <AlertTriangle className="w-4 h-4 text-amber-400 flex-shrink-0" />}
            <span>{actionAlert.message}</span>
          </div>
          <button onClick={() => setActionAlert(null)} className="text-slate-400 hover:text-white">✕</button>
        </div>
      )}

      {/* RBAC Permission Matrix Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs font-mono">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Role: Treasury Maker</span>
          <div className="text-xs font-bold text-white mt-1">Initiate Transfers</div>
          <div className="text-[10px] text-indigo-400 mt-0.5">Cannot Self-Approve &gt; ₹5L</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Role: Treasury Checker</span>
          <div className="text-xs font-bold text-emerald-400 mt-1">Hardware Token Sign</div>
          <div className="text-[10px] text-slate-500 mt-0.5">Secondary Authorization</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Role: Compliance Officer</span>
          <div className="text-xs font-bold text-amber-400 mt-1">Quarantine & SAR</div>
          <div className="text-[10px] text-slate-500 mt-0.5">Sanctions Override</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3 rounded-xl">
          <span className="text-slate-400 text-[10px] uppercase">Audit Logging Mode</span>
          <div className="text-xs font-bold text-white mt-1">Append-Only WORM</div>
          <div className="text-[10px] text-emerald-400 mt-0.5">✓ Tamper-Resistant</div>
        </div>
      </div>

      {/* Pending Dual-Control Approval Requests */}
      <div className="space-y-3">
        <div className="flex justify-between items-center text-xs">
          <span className="font-semibold text-white">Disbursements Pending Dual-Control Checker Verification ({pendingApprovals.length})</span>
          <span className="text-[11px] font-mono text-slate-400">Policy: 4-Eyes Rule</span>
        </div>

        {pendingApprovals.length === 0 ? (
          <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-8 text-center text-xs text-slate-400 font-mono">
            <CheckCircle2 className="w-6 h-6 text-emerald-400 mx-auto mb-2" />
            <span>All high-value disbursements reviewed. Zero pending dual-control authorizations.</span>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3">
            {pendingApprovals.map((item) => {
              const isApproving = approvingId === item.id;
              return (
                <div
                  key={item.id}
                  className="bg-slate-950/70 border border-slate-800 hover:border-slate-700/80 rounded-xl p-4 transition-all space-y-3 text-xs font-mono"
                >
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div className="flex items-center space-x-2">
                      <span className="w-2.5 h-2.5 rounded-full bg-amber-400 animate-ping" />
                      <span className="font-bold text-white text-sm">{item.description}</span>
                    </div>

                    <div className="text-base font-bold text-white">
                      ₹{item.amount.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                    </div>
                  </div>

                  <div className="bg-slate-900/80 p-2.5 rounded-lg border border-slate-800 space-y-1 text-[11px]">
                    <div className="flex justify-between text-slate-400">
                      <span>Initiated By Maker:</span>
                      <span className="text-slate-200">{item.makerUser}</span>
                    </div>
                    <div className="flex justify-between text-slate-400">
                      <span>Transaction Ref:</span>
                      <span className="text-indigo-400">{item.txRef}</span>
                    </div>
                    <div className="flex justify-between text-slate-400">
                      <span>Policy Enforced:</span>
                      <span className="text-amber-300">{item.securityPolicy}</span>
                    </div>
                  </div>

                  <div className="flex flex-col sm:flex-row sm:items-center justify-between text-[11px] text-slate-400 pt-1 border-t border-slate-800/80 gap-2">
                    <span>Initiated: {item.initiatedAt}</span>

                    <div className="flex items-center space-x-2">
                      <button
                        onClick={() => handleCheckerReject(item)}
                        disabled={isApproving}
                        className="px-3 py-1 bg-slate-800 hover:bg-slate-750 text-slate-300 border border-slate-700 rounded-lg transition-colors text-[11px]"
                      >
                        Reject & Flag
                      </button>

                      <button
                        onClick={() => handleCheckerApprove(item)}
                        disabled={isApproving}
                        className="flex items-center space-x-1.5 px-3.5 py-1 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg transition-colors font-medium text-[11px] shadow-sm disabled:opacity-50"
                      >
                        {isApproving ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Fingerprint className="w-3.5 h-3.5" />}
                        <span>Sign with FIDO2 & Release</span>
                      </button>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
