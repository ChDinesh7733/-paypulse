import { BarChart3, Flame, GitBranch, Terminal, Shield, Scale, Activity, Sparkles, Bot, Network, Lock, Boxes, Zap } from 'lucide-react';

export const TABS = [
  { id: 'overview', label: 'Overview & Treasury', icon: BarChart3, badge: null },
  { id: 'chaos-console', label: 'System Internals & Chaos Lab', icon: Zap, badge: 'Live Chaos & X-Ray' },
  { id: 'zkml', label: 'zkML Fraud Proofs', icon: Shield, badge: 'Phase 1: Halo2/KZG' },
  { id: 'raft', label: 'Raft Cluster', icon: Network, badge: 'Phase 2: Consensus' },
  { id: 'homomorphic', label: 'Homomorphic Balance', icon: Lock, badge: 'Phase 3: BFV' },
  { id: 'keda', label: 'KEDA Autoscaling', icon: Boxes, badge: 'Phase 4: K8s' },
  { id: 'agentic', label: 'Agentic Commerce', icon: Bot, badge: 'Phase 1 & 2: 402 + Guard' },
  { id: 'research', label: 'Research Console', icon: Sparkles, badge: 'Phase 4: Z3 + MPC' },
  { id: 'chaos', label: 'Chaos Engine & Lab', icon: Flame, badge: 'Chaos + Faults' },
  { id: 'saga', label: 'Saga Visualizer', icon: GitBranch, badge: 'Rollback' },
  { id: 'audit', label: 'Ledger Audit & Fraud', icon: Scale, badge: 'Phase 5: ISO 20022 + Recon' },
  { id: 'developer', label: 'Developer & Engines', icon: Terminal, badge: 'Idempotency + WASM' },
  { id: 'logs', label: 'System Logs', icon: Terminal, badge: 'JSON Traces' },
  { id: 'telemetry', label: 'APM & Telemetry', icon: Activity, badge: 'Prometheus' },
];

export default function Navigation({ activeTab, setActiveTab }) {
  return (
    <nav className="border-b border-slate-800/80 bg-slate-950/40">
      <div className="w-full max-w-[1920px] 2xl:max-w-none mx-auto px-4 sm:px-6 lg:px-8 xl:px-10 2xl:px-12">
        <div className="flex space-x-1 sm:space-x-4 overflow-x-auto py-2 scrollbar-none">
          {TABS.map((tab) => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`relative flex items-center space-x-2 px-3.5 py-2.5 rounded-lg text-sm font-medium transition-all whitespace-nowrap ${
                  isActive
                    ? 'text-white bg-slate-900 border border-slate-700/80 shadow-sm shadow-indigo-500/10'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900/50'
                }`}
              >
                <Icon className={`w-4 h-4 ${isActive ? 'text-indigo-400' : 'text-slate-400'}`} />
                <span>{tab.label}</span>
                {tab.badge && (
                  <span className={`text-[10px] font-mono px-1.5 py-0.5 rounded ${
                    isActive 
                      ? 'bg-indigo-500/20 text-indigo-300 border border-indigo-500/30' 
                      : 'bg-slate-800 text-slate-400'
                  }`}>
                    {tab.badge}
                  </span>
                )}
                {isActive && (
                  <span className="absolute bottom-0 left-2 right-2 h-[2px] bg-indigo-500 rounded-full" />
                )}
              </button>
            );
          })}
        </div>
      </div>
    </nav>
  );
}
