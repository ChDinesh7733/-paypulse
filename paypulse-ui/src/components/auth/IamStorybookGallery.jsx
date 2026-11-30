import React, { useState } from 'react';
import EnterpriseIamLogin from './EnterpriseIamLogin';
import { Layers, Eye, ShieldCheck, CheckCircle2, AlertTriangle, Key, Clock, ShieldAlert } from 'lucide-react';

export default function IamStorybookGallery({ onBackToLogin }) {
  const [activeStory, setActiveStory] = useState('full-interactive');
  const [demoMode, setDemoMode] = useState(true);

  const stories = [
    { id: 'full-interactive', title: 'Interactive Login Portal', desc: 'Live split-screen experience with real terminal telemetry & backend sync' },
    { id: 'idle', title: '1. Idle State', desc: 'Clean form with floating labels, neon cyan focus rings, and passkey options' },
    { id: 'loading', title: '2. Loading State', desc: 'Button spinner, disabled inputs during Argon2id key derivation' },
    { id: 'error', title: '3. Error / Wrong Password', desc: 'Framer-motion shake interaction, non-leaking generic error banner' },
    { id: 'mfa', title: '4. MFA / TOTP Challenge', desc: '6-digit RFC 6238 TOTP step with hardware key simulation (Demo Mode)' },
    { id: 'risk_banner', title: '5. Risk Scoring Step-Up', desc: 'Dynamic amber/rose warning for unrecognized device / anomalous geo-velocity' },
    { id: 'lockout', title: '6. Account Lockout (429)', desc: '15-minute countdown clock after 5 failed authentication strikes' },
    { id: 'success', title: '7. Mandate Verified', desc: 'Success checkmark micro-interaction before dashboard handoff' }
  ];

  return (
    <div className="min-h-screen bg-[#020617] text-slate-100 flex flex-col">
      {/* Gallery Control Ribbon */}
      <div className="bg-slate-900 border-b border-slate-800 p-4 sticky top-0 z-50">
        <div className="max-w-7xl mx-auto flex flex-col md:flex-row items-center justify-between gap-4">
          <div className="flex items-center space-x-3">
            <div className="p-2 rounded-xl bg-cyan-500/20 text-cyan-400">
              <Layers className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-white tracking-tight">PayPulse IAM Component Storybook</h2>
              <p className="text-xs text-slate-400 font-mono">Phase 1 Visual System & State Showcase (WCAG AA Compliant)</p>
            </div>
          </div>

          <div className="flex items-center space-x-3 text-xs font-mono">
            {/* Demo Mode Toggle */}
            <label className="flex items-center space-x-2 bg-slate-950 px-3 py-1.5 rounded-xl border border-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={demoMode}
                onChange={(e) => setDemoMode(e.target.checked)}
                className="rounded border-slate-700 text-cyan-500 focus:ring-cyan-400"
              />
              <span className={demoMode ? "text-amber-300 font-semibold" : "text-slate-400"}>
                DEMO_MODE: {demoMode ? "ON" : "OFF (Prod Enclave)"}
              </span>
            </label>

            {onBackToLogin && (
              <button
                onClick={onBackToLogin}
                className="px-3 py-1.5 rounded-xl bg-cyan-600 hover:bg-cyan-500 text-white font-medium transition-all"
              >
                Return to Live Portal →
              </button>
            )}
          </div>
        </div>

        {/* Story Selector Pills */}
        <div className="max-w-7xl mx-auto flex flex-wrap gap-2 mt-3 pt-3 border-t border-slate-800/80">
          {stories.map((st) => (
            <button
              key={st.id}
              onClick={() => setActiveStory(st.id)}
              className={`px-3 py-1 rounded-xl text-xs font-mono transition-all ${
                activeStory === st.id
                  ? 'bg-cyan-500 text-slate-950 font-bold shadow-lg shadow-cyan-500/20'
                  : 'bg-slate-800 text-slate-400 hover:text-white hover:bg-slate-700'
              }`}
            >
              {st.title}
            </button>
          ))}
        </div>
      </div>

      {/* Render Selected Story */}
      <div className="flex-1">
        <EnterpriseIamLogin 
          key={`${activeStory}-${demoMode}`}
          isDemoModeOverride={demoMode}
          onAuthenticated={(user) => {
            alert(`Authentication Successful: ${user.userId} (${user.role})`);
          }}
        />
      </div>
    </div>
  );
}
