import React, { useState } from 'react';
import { Shield, Scale, Lock, ShieldCheck, Cpu, Sparkles } from 'lucide-react';
import ResidualTrustConsole from './ResidualTrustConsole';
import RollbackGovernanceStudio from './RollbackGovernanceStudio';
import ProofGatedSettlementTerminal from './ProofGatedSettlementTerminal';
import TlaConformanceMatrix from './TlaConformanceMatrix';
import PostQuantumBatchExplorer from './PostQuantumBatchExplorer';
import FrontierLabConsole from './FrontierLabConsole';

export default function ResearchHub() {
  const [activeResearchTab, setActiveResearchTab] = useState('frontier');

  const RESEARCH_TABS = [
    { id: 'frontier', label: 'Frontier Lab (11 Stages)', icon: Sparkles, badge: '11 Microservices' },
    { id: 'pq', label: 'F2: Post-Quantum Batching', icon: Cpu, badge: 'ML-DSA-65' },
    { id: 'tla', label: 'F3: TLA+ Formal Verification', icon: ShieldCheck, badge: '10 Bugs Caught' },
    { id: 'zk', label: 'F1: Proof-Gated Settlement', icon: Lock, badge: 'zk-SNARK' },
    { id: 'rollback', label: 'F4: Rollback Governance', icon: Scale, badge: '5D Boundary' },
    { id: 'trust', label: 'F5: Residual Trust Accounting', icon: Shield, badge: 'Nullifiers' }
  ];

  return (
    <div className="space-y-6">
      {/* Research Header Banner */}
      <div className="bg-gradient-to-r from-indigo-950/60 via-slate-900/80 to-purple-950/60 border border-indigo-500/30 rounded-2xl p-6 backdrop-blur-md shadow-lg shadow-indigo-950/40">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center space-x-2">
              <span className="px-2.5 py-0.5 rounded-full text-[10px] font-mono font-bold bg-indigo-500/20 text-indigo-300 border border-indigo-500/30 flex items-center space-x-1">
                <Sparkles className="w-3 h-3 text-indigo-400" />
                <span>PAYPULSE RESEARCH LAYER</span>
              </span>
              <span className="text-xs font-mono text-slate-400">5 / 5 Research Breakthroughs Verified</span>
            </div>
            <h2 className="text-xl font-bold text-white tracking-tight">Advanced Cryptography & Formal Verification Console</h2>
            <p className="text-xs text-slate-300 max-w-2xl leading-relaxed">
              Scaled-down, mathematically real, and testable research features: NIST FIPS 204 lattice cryptography, TLA+ formal specifications, Groth16 zero-knowledge settlement, multi-dimensional risk governance, and residual trust nullifier accounting.
            </p>
          </div>
        </div>

        {/* Sub-Navigation Pill Bar */}
        <div className="flex space-x-2 overflow-x-auto pt-6 scrollbar-none">
          {RESEARCH_TABS.map(tab => {
            const Icon = tab.icon;
            const isActive = activeResearchTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveResearchTab(tab.id)}
                className={`flex items-center space-x-2 px-3.5 py-2 rounded-xl text-xs font-medium transition-all whitespace-nowrap ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-md shadow-indigo-500/25 border border-indigo-400/40'
                    : 'bg-slate-950/60 hover:bg-slate-900 text-slate-400 hover:text-slate-200 border border-slate-800'
                }`}
              >
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-white' : 'text-slate-400'}`} />
                <span>{tab.label}</span>
                <span className={`text-[9px] font-mono px-1.5 py-0.5 rounded ${
                  isActive ? 'bg-indigo-700/80 text-indigo-100' : 'bg-slate-800 text-slate-400'
                }`}>
                  {tab.badge}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Active Tab View */}
      {activeResearchTab === 'frontier' && <FrontierLabConsole />}
      {activeResearchTab === 'pq' && <PostQuantumBatchExplorer />}
      {activeResearchTab === 'tla' && <TlaConformanceMatrix />}
      {activeResearchTab === 'zk' && <ProofGatedSettlementTerminal />}
      {activeResearchTab === 'rollback' && <RollbackGovernanceStudio />}
      {activeResearchTab === 'trust' && <ResidualTrustConsole />}
    </div>
  );
}
