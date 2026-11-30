import React, { useState } from 'react';
import { useRbac } from '../../context/RbacContext';
import { 
  ShieldCheck, 
  Lock, 
  KeyRound, 
  UserCheck, 
  AlertTriangle, 
  CheckCircle2, 
  Copy, 
  Check, 
  X, 
  Fingerprint, 
  Terminal, 
  ExternalLink 
} from 'lucide-react';

export default function RbacLoginModal({ isOpen, onClose }) {
  const { activeRole, switchRole, roles, jwtToken } = useRbac();
  const [copiedToken, setCopiedToken] = useState(false);
  const [showRawToken, setShowRawToken] = useState(false);

  if (!isOpen) return null;

  const handleCopyJwt = () => {
    navigator.clipboard?.writeText(jwtToken);
    setCopiedToken(true);
    setTimeout(() => setCopiedToken(false), 2000);
  };

  const getRoleBadgeClasses = (roleId) => {
    switch (roleId) {
      case 'TREASURY_OFFICER':
        return 'bg-indigo-500/10 text-indigo-400 border-indigo-500/30';
      case 'SETTLEMENT_CHECKER':
        return 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30';
      case 'COMPLIANCE_AUDITOR':
        return 'bg-amber-500/10 text-amber-400 border-amber-500/30';
      case 'DEVOPS_SRE':
        return 'bg-rose-500/10 text-rose-400 border-rose-500/30';
      case 'CHIEF_RISK_OFFICER':
        return 'bg-purple-500/10 text-purple-400 border-purple-500/30';
      default:
        return 'bg-slate-800 text-slate-300 border-slate-700';
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-md animate-fade-in">
      <div className="bg-slate-900 border border-slate-800 rounded-3xl max-w-4xl w-full p-6 md:p-8 space-y-6 shadow-2xl relative max-h-[92vh] overflow-y-auto">
        
        {/* Close Button */}
        <button
          onClick={onClose}
          className="absolute top-6 right-6 p-2 rounded-xl bg-slate-800/60 hover:bg-slate-800 text-slate-400 hover:text-white transition-all"
        >
          <X className="w-5 h-5" />
        </button>

        {/* Modal Header */}
        <div className="flex items-center space-x-3.5">
          <div className="p-3 rounded-2xl bg-gradient-to-tr from-indigo-600 to-emerald-400 text-slate-950 font-bold shadow-lg shadow-indigo-500/20">
            <Lock className="w-6 h-6 text-slate-950" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h2 className="text-xl font-bold text-white tracking-tight">Institutional RBAC & Identity Center</h2>
              <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                OIDC / OAuth2 Active
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Zero-Trust Principle of Least Privilege • Dual-Control Maker-Checker Separation
            </p>
          </div>
        </div>

        {/* Role Selector Grid */}
        <div className="space-y-3">
          <div className="text-xs font-mono uppercase tracking-wider text-slate-400">
            Select Active Institutional Persona:
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
            {Object.values(roles).map((role) => {
              const isCurrent = activeRole.id === role.id;
              return (
                <button
                  key={role.id}
                  onClick={() => switchRole(role.id)}
                  className={`p-4 rounded-2xl border text-left transition-all relative overflow-hidden group ${
                    isCurrent
                      ? 'bg-slate-800/90 border-indigo-500/80 shadow-lg shadow-indigo-500/10 ring-1 ring-indigo-500/30'
                      : 'bg-slate-950/60 border-slate-800 hover:border-slate-700 hover:bg-slate-900/60'
                  }`}
                >
                  {isCurrent && (
                    <div className="absolute top-2 right-2 flex items-center space-x-1 text-[10px] font-mono text-emerald-400 font-bold">
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      <span>ACTIVE</span>
                    </div>
                  )}

                  <div className="flex items-center space-x-3 mb-2.5">
                    <div className="w-9 h-9 rounded-xl bg-slate-800 border border-slate-700 flex items-center justify-center font-bold text-xs text-white">
                      {role.avatar}
                    </div>
                    <div>
                      <div className="text-xs font-bold text-white group-hover:text-indigo-300 transition-colors">
                        {role.name}
                      </div>
                      <div className="text-[11px] font-mono text-slate-400 truncate max-w-[170px]">
                        {role.user}
                      </div>
                    </div>
                  </div>

                  <span className={`inline-block text-[10px] font-mono px-2 py-0.5 rounded border ${getRoleBadgeClasses(role.id)}`}>
                    {role.badge}
                  </span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Current Role Scope & Restrictions Breakdown */}
        <div className="bg-slate-950/80 border border-slate-800 rounded-2xl p-5 space-y-4 font-mono text-xs">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-3 border-b border-slate-800">
            <div>
              <span className="text-slate-400">Authenticated Subject:</span>{' '}
              <span className="text-white font-bold">{activeRole.user}</span>
            </div>
            <div>
              <span className="text-slate-400">Designation:</span>{' '}
              <span className="text-indigo-300">{activeRole.title}</span>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* Permitted Scopes */}
            <div className="space-y-2">
              <div className="flex items-center space-x-1.5 text-emerald-400 font-semibold text-[11px]">
                <ShieldCheck className="w-4 h-4" />
                <span>Granted RBAC Scopes ({activeRole.permissions.length}):</span>
              </div>
              <ul className="space-y-1 text-[11px]">
                {activeRole.permissions.map((perm, idx) => (
                  <li key={idx} className="flex items-center space-x-1.5 text-slate-300">
                    <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" />
                    <span>{perm}</span>
                  </li>
                ))}
              </ul>
            </div>

            {/* Mandatory Invariants & Restrictions */}
            <div className="space-y-2">
              <div className="flex items-center space-x-1.5 text-amber-400 font-semibold text-[11px]">
                <AlertTriangle className="w-4 h-4" />
                <span>Enforced Invariants & Boundaries:</span>
              </div>
              <ul className="space-y-1 text-[11px]">
                {activeRole.restrictions.map((rst, idx) => (
                  <li key={idx} className="flex items-start space-x-1.5 text-slate-400">
                    <span className="text-amber-400 mt-0.5">⚠️</span>
                    <span className="leading-tight">{rst}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>

        {/* Live Cryptographic Session JWT Token Preview */}
        <div className="bg-slate-950 border border-slate-800 rounded-2xl p-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-2 text-xs font-mono text-slate-400">
              <KeyRound className="w-3.5 h-3.5 text-indigo-400" />
              <span>Signed Session Authorization Bearer Token (RFC 7519):</span>
            </div>
            <div className="flex items-center space-x-2">
              <button
                onClick={() => setShowRawToken(!showRawToken)}
                className="text-[11px] font-mono text-slate-400 hover:text-white transition-colors underline"
              >
                {showRawToken ? 'Formatted JSON' : 'Raw Compact JWT'}
              </button>
              <button
                onClick={handleCopyJwt}
                className="flex items-center space-x-1 px-2.5 py-1 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg text-xs font-mono transition-colors"
              >
                {copiedToken ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copiedToken ? 'Copied' : 'Copy'}</span>
              </button>
            </div>
          </div>

          {showRawToken ? (
            <div className="p-3 bg-slate-900 rounded-xl font-mono text-[11px] text-indigo-300 break-all select-all border border-slate-800">
              {jwtToken}
            </div>
          ) : (
            <div className="p-3 bg-slate-900 rounded-xl font-mono text-[11px] text-slate-300 space-y-1 border border-slate-800">
              <div><span className="text-slate-500">// Header:</span> {"{\"alg\":\"HS256\",\"typ\":\"JWT\"}"}</div>
              <div><span className="text-slate-500">// Payload:</span> {JSON.stringify({ sub: activeRole.user, role: activeRole.id, scopes: activeRole.permissions })}</div>
              <div><span className="text-slate-500">// HMAC-SHA256:</span> [Verified Cryptographic Signature Over Payload]</div>
            </div>
          )}
        </div>

        {/* Modal Actions */}
        <div className="flex items-center justify-end space-x-3 pt-2">
          <button
            onClick={onClose}
            className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white font-medium text-xs shadow-lg shadow-indigo-600/30 transition-all"
          >
            Confirm & Continue as {activeRole.name.split(' ')[0]}
          </button>
        </div>

      </div>
    </div>
  );
}
