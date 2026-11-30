'use client';

import React from 'react';

export default function DashboardPage() {
  return (
    <div className="space-y-6">
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-6 bg-slate-900/60 border border-slate-800 rounded-2xl backdrop-blur-sm">
        <div>
          <h1 className="text-2xl font-bold text-white tracking-tight">Institutional Settlement Console</h1>
          <p className="text-sm text-slate-400 mt-1">
            Real-time Liquidity Rails, Dual-Control Approvals & Cryptographic Ledger Audit
          </p>
        </div>
        <div className="flex items-center gap-2">
          <span className="px-3 py-1 text-xs font-mono rounded-lg bg-emerald-500/10 text-emerald-400 border border-emerald-500/30">
            SESSION ACTIVE (7-DAY LEASE)
          </span>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="p-5 bg-slate-900/40 border border-slate-800/80 rounded-xl">
          <div className="text-xs font-mono text-slate-400 uppercase tracking-wider mb-1">Settlement Volume (24h)</div>
          <div className="text-2xl font-bold text-white">₹ 4,820,950.00</div>
          <div className="text-xs text-emerald-400 mt-2 font-mono">100% Finality &middot; 0 Overdrafts</div>
        </div>

        <div className="p-5 bg-slate-900/40 border border-slate-800/80 rounded-xl">
          <div className="text-xs font-mono text-slate-400 uppercase tracking-wider mb-1">Multi-Rail Liquidity</div>
          <div className="text-2xl font-bold text-cyan-400">₹ 25,000,000.00</div>
          <div className="text-xs text-slate-400 mt-2 font-mono">CRDT PN-Counter Converged</div>
        </div>

        <div className="p-5 bg-slate-900/40 border border-slate-800/80 rounded-xl">
          <div className="text-xs font-mono text-slate-400 uppercase tracking-wider mb-1">Auth Credentials</div>
          <div className="text-2xl font-bold text-slate-200">WebAuthn / L3</div>
          <div className="text-xs text-cyan-400 mt-2 font-mono">Biometric Passkey Verified</div>
        </div>
      </div>

      <div className="p-6 bg-slate-900/30 border border-slate-800/60 rounded-2xl">
        <h2 className="text-sm font-semibold text-white uppercase tracking-wider mb-4 font-mono">
          Settlement Ledger Audit Trail
        </h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm text-slate-400 font-mono">
            <thead className="bg-slate-950/60 text-slate-400 uppercase text-xs border-b border-slate-800">
              <tr>
                <th className="px-4 py-3">Tx ID</th>
                <th className="px-4 py-3">Sender</th>
                <th className="px-4 py-3">Receiver</th>
                <th className="px-4 py-3">Amount</th>
                <th className="px-4 py-3">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              <tr>
                <td className="px-4 py-3 text-cyan-400">tx_7f8a9b2c</td>
                <td className="px-4 py-3">HDFC Bank Wholesale</td>
                <td className="px-4 py-3">ICICI Settlement Pool</td>
                <td className="px-4 py-3 text-white font-semibold">₹ 1,500,000.00</td>
                <td className="px-4 py-3"><span className="text-xs text-emerald-400 bg-emerald-950/60 px-2 py-0.5 rounded border border-emerald-800/50">FINALIZED</span></td>
              </tr>
              <tr>
                <td className="px-4 py-3 text-cyan-400">tx_3e4d5a6b</td>
                <td className="px-4 py-3">Axis Liquidity Node</td>
                <td className="px-4 py-3">SBI Central Clearing</td>
                <td className="px-4 py-3 text-white font-semibold">₹ 750,000.00</td>
                <td className="px-4 py-3"><span className="text-xs text-emerald-400 bg-emerald-950/60 px-2 py-0.5 rounded border border-emerald-800/50">FINALIZED</span></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}