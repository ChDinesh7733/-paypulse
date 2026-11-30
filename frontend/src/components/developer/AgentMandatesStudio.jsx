import React, { useState } from 'react';
import { useWallet } from '../../context/WalletContext';
import { 
  Bot, Shield, Play, Pause, AlertTriangle, CheckCircle2, Lock, Zap, Clock, Terminal, RefreshCw, Key
} from 'lucide-react';

const INITIAL_AGENTS = [
  {
    id: 'agent_procurement_alpha',
    name: 'Procurement Bot Alpha',
    role: 'Cloud Infrastructure & GPU Spot Broker',
    biscuitToken: 'bis_tok_alpha_50k_ed25519',
    dailyLimitInr: 50000,
    currentSpendInr: 12500,
    maxPerTxInr: 15000,
    corridors: ['AWS', 'GCP', 'Azure', 'Equinix'],
    status: 'ACTIVE',
    caveats: [
      'check_expiration_timestamp <= 2026-12-31T23:59:59Z',
      'check_daily_cumulative_spend <= 50000 INR',
      'check_whitelisted_destinations(["AWS", "GCP", "Equinix"])',
      'deny_cross_border_wire == true'
    ]
  },
  {
    id: 'agent_treasury_rebalance',
    name: 'Treasury Rebalancer Bot',
    role: 'Overnight Float Sweeper & Fedwire Cash Allocator',
    biscuitToken: 'bis_tok_trsy_500k_ed25519',
    dailyLimitInr: 500000,
    currentSpendInr: 75000,
    maxPerTxInr: 100000,
    corridors: ['ON_RRP', 'TBILLS_4W', 'FEDWIRE'],
    status: 'ACTIVE',
    caveats: [
      'check_expiration_timestamp <= 2026-12-31T23:59:59Z',
      'check_daily_cumulative_spend <= 500000 INR',
      'check_lcr_ratio >= 1.00',
      'require_4eyes_checker_if_gt(100000)'
    ]
  },
  {
    id: 'agent_payroll_sweeper',
    name: 'Payroll Sweeper Bot',
    role: 'Automated Vendor Invoices & Contractor Payouts',
    biscuitToken: 'bis_tok_pay_1m_ed25519',
    dailyLimitInr: 1000000,
    currentSpendInr: 240000,
    maxPerTxInr: 200000,
    corridors: ['NEFT', 'IMPS', 'ACH_DIRECT'],
    status: 'ACTIVE',
    caveats: [
      'check_expiration_timestamp <= 2026-12-31T23:59:59Z',
      'check_daily_cumulative_spend <= 1000000 INR',
      'require_tax_tds_deduction == true',
      'check_ofac_sdn_sanctions == true'
    ]
  }
];

export default function AgentMandatesStudio() {
  const [agents, setAgents] = useState(INITIAL_AGENTS);
  const [selectedAgentId, setSelectedAgentId] = useState('agent_procurement_alpha');
  const [simulatedVerdict, setSimulatedVerdict] = useState(null);
  const [isSimulating, setIsSimulating] = useState(false);
  const { wallet, formatAmount } = useWallet();

  const selectedAgent = agents.find(a => a.id === selectedAgentId) || agents[0];

  const handleToggleAgentStatus = (agentId) => {
    setAgents(prev => prev.map(a => {
      if (a.id === agentId) {
        const nextStatus = a.status === 'ACTIVE' ? 'PAUSED' : 'ACTIVE';
        return { ...a, status: nextStatus };
      }
      return a;
    }));
    setSimulatedVerdict(null);
  };

  const handleSimulateAgentCommand = async (testAmount = 5000) => {
    setIsSimulating(true);
    setSimulatedVerdict(null);

    await new Promise(r => setTimeout(r, 600));

    if (selectedAgent.status === 'PAUSED') {
      setSimulatedVerdict({
        status: 'REJECTED',
        code: 403,
        error: 'MANDATE_REVOKED_BY_ADMIN',
        message: `Command Gateway rejected execution: ${selectedAgent.name} is PAUSED by admin. No funds deducted.`,
        timestamp: new Date().toISOString()
      });
      setIsSimulating(false);
      return;
    }

    if (selectedAgent.currentSpendInr + testAmount > selectedAgent.dailyLimitInr) {
      setSimulatedVerdict({
        status: 'REJECTED',
        code: 422,
        error: 'BISCUIT_CAVEAT_BREACH',
        message: `Biscuit Token Limit Exceeded: Max daily ceiling ₹${selectedAgent.dailyLimitInr.toLocaleString('en-IN')} breached.`,
        timestamp: new Date().toISOString()
      });
      setIsSimulating(false);
      return;
    }

    // Success
    setAgents(prev => prev.map(a => {
      if (a.id === selectedAgent.id) {
        return { ...a, currentSpendInr: a.currentSpendInr + testAmount };
      }
      return a;
    }));

    setSimulatedVerdict({
      status: 'APPROVED',
      code: 201,
      txRef: `AGENT-${Math.floor(100000 + Math.random() * 900000)}`,
      amountInr: testAmount,
      biscuitProof: 'VERIFIED_ED25519_CAVEATS_MET',
      message: `Autonomous mandate satisfied: ₹${testAmount.toLocaleString('en-IN')} settled under Biscuit token ${selectedAgent.biscuitToken}.`,
      timestamp: new Date().toISOString()
    });

    setIsSimulating(false);
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 backdrop-blur-sm">
      {/* Studio Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-purple-500/10 border border-purple-500/20 text-purple-400 rounded-xl">
            <Bot className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">
                Verifiable Agent Mandates (VAM) & Biscuit Token Studio
              </h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-purple-950 text-purple-300 border border-purple-500/30">
                BISCUIT ATTENUATION ENGINE
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Cryptographically enforce spend limits & real-time kill-switches on autonomous financial AI agents
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2 font-mono text-xs">
          <span className="px-3 py-1.5 rounded-lg bg-slate-950 border border-slate-800 text-slate-300">
            Active Agents: <span className="text-emerald-400 font-bold">{agents.filter(a => a.status === 'ACTIVE').length} / {agents.length}</span>
          </span>
        </div>
      </div>

      {/* Agents Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        {agents.map((agent) => {
          const isSelected = selectedAgent.id === agent.id;
          const isPaused = agent.status === 'PAUSED';
          const pctUsed = Math.min(100, Math.round((agent.currentSpendInr / agent.dailyLimitInr) * 100));

          return (
            <div
              key={agent.id}
              onClick={() => setSelectedAgentId(agent.id)}
              className={`p-4 rounded-xl border transition-all cursor-pointer space-y-3 relative overflow-hidden ${
                isSelected
                  ? 'bg-purple-950/30 border-purple-500/80 shadow-lg shadow-purple-500/10 ring-1 ring-purple-500/30'
                  : 'bg-slate-950/70 border-slate-800 hover:border-slate-700'
              }`}
            >
              {/* Card Header */}
              <div className="flex items-center justify-between">
                <div className="flex items-center space-x-2">
                  <div className={`w-7 h-7 rounded-lg flex items-center justify-center font-bold text-xs ${
                    isPaused ? 'bg-rose-950 text-rose-400 border border-rose-500/30' : 'bg-purple-950 text-purple-300 border border-purple-500/30'
                  }`}>
                    <Bot className="w-4 h-4" />
                  </div>
                  <div>
                    <div className="font-bold text-sm text-white leading-tight">{agent.name}</div>
                    <div className="text-[10px] text-slate-400 truncate max-w-[170px]">{agent.role}</div>
                  </div>
                </div>

                {/* Status Toggle Button */}
                <button
                  onClick={(e) => {
                    e.stopPropagation();
                    handleToggleAgentStatus(agent.id);
                  }}
                  className={`flex items-center space-x-1 px-2.5 py-1 rounded-lg text-[10px] font-mono font-bold transition-all ${
                    isPaused
                      ? 'bg-rose-900/40 text-rose-300 border border-rose-500/50 hover:bg-rose-900/70'
                      : 'bg-emerald-900/40 text-emerald-300 border border-emerald-500/50 hover:bg-emerald-900/70'
                  }`}
                  title={isPaused ? "Click to Resume Agent Mandate" : "Click to Pause Agent Mandate (Kill-Switch)"}
                >
                  {isPaused ? <Play className="w-3 h-3 fill-current" /> : <Pause className="w-3 h-3 fill-current" />}
                  <span>{isPaused ? 'PAUSED' : 'ACTIVE'}</span>
                </button>
              </div>

              {/* Spend Progress Bar */}
              <div className="space-y-1 font-mono text-xs">
                <div className="flex items-center justify-between text-[11px]">
                  <span className="text-slate-400">Daily Spend:</span>
                  <span className="font-bold text-white">
                    ₹{agent.currentSpendInr.toLocaleString('en-IN')} / ₹{agent.dailyLimitInr.toLocaleString('en-IN')}
                  </span>
                </div>
                <div className="w-full bg-slate-900 rounded-full h-2 overflow-hidden border border-slate-800">
                  <div 
                    className={`h-full transition-all duration-500 rounded-full ${
                      isPaused ? 'bg-slate-600' : pctUsed > 80 ? 'bg-rose-500' : 'bg-gradient-to-r from-purple-500 to-indigo-500'
                    }`}
                    style={{ width: `${pctUsed}%` }}
                  />
                </div>
                <div className="flex items-center justify-between text-[10px] text-slate-500">
                  <span>{pctUsed}% Limit Utilized</span>
                  <span>Max Per Tx: ₹{agent.maxPerTxInr.toLocaleString('en-IN')}</span>
                </div>
              </div>

              {/* Biscuit Token Signature */}
              <div className="p-2 bg-slate-900/90 rounded-lg border border-slate-800/80 font-mono text-[10px] text-slate-400 flex items-center justify-between">
                <span className="truncate max-w-[180px]">Token: {agent.biscuitToken}</span>
                <Key className="w-3 h-3 text-purple-400 shrink-0" />
              </div>
            </div>
          );
        })}
      </div>

      {/* Selected Agent Deep-Dive & Live Simulator */}
      <div className="bg-slate-950/80 border border-slate-800 rounded-2xl p-5 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-800/80 pb-3">
          <div className="flex items-center space-x-2">
            <Shield className="w-4 h-4 text-purple-400" />
            <span className="font-bold text-white text-sm font-mono">
              Biscuit Attenuation Caveats & Gateway Policy Gating: {selectedAgent.name}
            </span>
          </div>

          <div className="flex items-center space-x-2">
            <button
              onClick={() => handleSimulateAgentCommand(5000)}
              disabled={isSimulating}
              className="flex items-center space-x-1.5 px-4 py-2 rounded-xl bg-purple-600 hover:bg-purple-500 text-white font-mono text-xs font-bold transition-all shadow-md shadow-purple-600/30 disabled:opacity-50"
            >
              <Zap className="w-3.5 h-3.5 fill-current text-white animate-pulse" />
              <span>{isSimulating ? 'Evaluating Mandate...' : 'Simulate Agent Command (₹5,000)'}</span>
            </button>
          </div>
        </div>

        {/* Caveats Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs font-mono">
          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-3 space-y-2">
            <span className="text-slate-400 font-semibold text-[11px] uppercase tracking-wider block">
              Cryptographic Biscuit Rules (Datalog DSL):
            </span>
            <div className="space-y-1">
              {selectedAgent.caveats.map((cav, idx) => (
                <div key={idx} className="flex items-start space-x-2 text-[11px] text-emerald-300 bg-slate-950 px-2.5 py-1 rounded border border-slate-800">
                  <span className="text-slate-500 font-bold">0{idx + 1}.</span>
                  <span className="truncate">{cav}</span>
                </div>
              ))}
            </div>
          </div>

          {/* Real-time Verdict Output */}
          <div className="bg-slate-900/80 border border-slate-800 rounded-xl p-3 flex flex-col justify-between">
            <span className="text-slate-400 font-semibold text-[11px] uppercase tracking-wider block mb-2">
              Command Gateway Verdict:
            </span>

            {simulatedVerdict ? (
              <div className={`p-3 rounded-lg border text-xs font-mono space-y-1.5 ${
                simulatedVerdict.status === 'APPROVED'
                  ? 'bg-emerald-950/60 border-emerald-500/40 text-emerald-200'
                  : 'bg-rose-950/60 border-rose-500/40 text-rose-200'
              }`}>
                <div className="flex items-center justify-between font-bold">
                  <span className="flex items-center space-x-1.5">
                    {simulatedVerdict.status === 'APPROVED' ? (
                      <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    ) : (
                      <AlertTriangle className="w-4 h-4 text-rose-400" />
                    )}
                    <span>{simulatedVerdict.status}: HTTP {simulatedVerdict.code}</span>
                  </span>
                  <span className="text-[10px] text-slate-400">{simulatedVerdict.timestamp?.slice(11, 19)}</span>
                </div>
                <div className="text-[11px] leading-tight">
                  {simulatedVerdict.message}
                </div>
                {simulatedVerdict.txRef && (
                  <div className="text-[10px] text-cyan-300">
                    Ref: {simulatedVerdict.txRef} • Proof: {simulatedVerdict.biscuitProof}
                  </div>
                )}
              </div>
            ) : (
              <div className="p-4 rounded-lg bg-slate-950 border border-slate-800 text-center text-slate-500 text-xs font-mono">
                Click "Simulate Agent Command" to test live Biscuit evaluation or toggle PAUSE to verify immediate gateway rejection.
              </div>
            )}

            <div className="pt-2 text-[10px] text-slate-400 flex items-center justify-between border-t border-slate-800/80 mt-2">
              <span>Status: <strong className={selectedAgent.status === 'ACTIVE' ? 'text-emerald-400' : 'text-rose-400'}>{selectedAgent.status}</strong></span>
              <span>Attenuation: Ed25519 Non-Malleable</span>
            </div>
          </div>
        </div>
      </div>

      {/* --- 6-TRANSACTION MANDATE SEQUENCE SIMULATOR --- */}
      <AgentMandateSequenceSimulator />
    </div>
  );
}

function AgentMandateSequenceSimulator() {
  const [budgetLimit, setBudgetLimit] = useState(10000); // 10,000 INR
  const [sliceAmount, setSliceAmount] = useState(2000);  // 2,000 INR per Tx
  const [simSteps, setSimSteps] = useState([]);
  const [isSimulatingSequence, setIsSimulatingSequence] = useState(false);
  const [currentSpent, setCurrentSpent] = useState(0);

  const handleRunSequence = async () => {
    setIsSimulatingSequence(true);
    setSimSteps([]);
    setCurrentSpent(0);

    let cumulative = 0;
    const totalTransactions = 6;

    for (let i = 1; i <= totalTransactions; i++) {
      await new Promise(r => setTimeout(r, 650));
      
      const proposed = cumulative + sliceAmount;
      if (proposed <= budgetLimit) {
        cumulative = proposed;
        setCurrentSpent(cumulative);
        setSimSteps(prev => [
          ...prev,
          {
            step: i,
            amount: sliceAmount,
            cumulative,
            status: 'APPROVED',
            code: 200,
            msg: `Tx #${i} (₹${sliceAmount.toLocaleString('en-IN')}): Cumulative spend ₹${cumulative.toLocaleString('en-IN')}/${budgetLimit.toLocaleString('en-IN')}. Biscuit caveat passed.`
          }
        ]);
      } else {
        // 6th Transaction Exceeds Budget!
        setSimSteps(prev => [
          ...prev,
          {
            step: i,
            amount: sliceAmount,
            cumulative: proposed,
            status: 'REJECTED',
            code: 422,
            error: 'MANDATE_BUDGET_EXCEEDED',
            msg: `Tx #${i} (₹${sliceAmount.toLocaleString('en-IN')}): Cumulative ₹${proposed.toLocaleString('en-IN')} exceeds ₹${budgetLimit.toLocaleString('en-IN')} daily ceiling! Biscuit token rule [check_daily_cumulative_spend <= ${budgetLimit}] failed. Gateway execution BLOCKED.`
          }
        ]);
      }
    }

    setIsSimulatingSequence(false);
  };

  const handleResetSequence = () => {
    setSimSteps([]);
    setCurrentSpent(0);
  };

  const progressPercent = Math.min(100, Math.round((currentSpent / budgetLimit) * 100));

  return (
    <div className="bg-slate-950 border border-purple-500/30 rounded-2xl p-5 space-y-4 font-mono text-xs">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-800 pb-3">
        <div className="flex items-center space-x-2.5">
          <div className="p-2 rounded-xl bg-purple-500/10 border border-purple-500/30 text-purple-400">
            <Bot className="w-5 h-5" />
          </div>
          <div>
            <h4 className="text-sm font-bold text-white tracking-tight flex items-center space-x-2">
              <span>AI Agent Mandate Simulation (Biscuit Tokens)</span>
              <span className="px-2 py-0.5 rounded-full text-[10px] bg-purple-500/20 text-purple-300 border border-purple-500/40">
                CAPABILITY-BASED SECURITY
              </span>
            </h4>
            <p className="text-[11px] text-slate-400">
              Simulates autonomous agent executing 5 successive payments under ₹10,000 budget, then blocks 6th over-budget attempt
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2">
          {simSteps.length > 0 && (
            <button
              onClick={handleResetSequence}
              disabled={isSimulatingSequence}
              className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-300 border border-slate-700 rounded-lg text-xs transition-colors"
            >
              Reset
            </button>
          )}

          <button
            onClick={handleRunSequence}
            disabled={isSimulatingSequence}
            className="flex items-center space-x-1.5 px-4 py-2 bg-gradient-to-r from-purple-600 to-indigo-600 hover:from-purple-500 hover:to-indigo-500 text-white font-bold rounded-lg shadow-lg shadow-purple-600/30 transition-all disabled:opacity-50"
          >
            <Play className="w-3.5 h-3.5 fill-current" />
            <span>{isSimulatingSequence ? 'Executing 6-Tx Sequence...' : 'Simulate 6-Tx Sequence (₹10,000 Budget)'}</span>
          </button>
        </div>
      </div>

      {/* Spend Progress Bar */}
      <div className="space-y-1.5">
        <div className="flex items-center justify-between text-[11px]">
          <span className="text-slate-400">
            Mandate Spend Utilization: <strong className={progressPercent >= 100 ? 'text-amber-400' : 'text-purple-300'}>₹{currentSpent.toLocaleString('en-IN')} / ₹{budgetLimit.toLocaleString('en-IN')}</strong> ({progressPercent}%)
          </span>
          <span className="text-slate-500">Slice: ₹{sliceAmount.toLocaleString('en-IN')}/tx</span>
        </div>
        <div className="w-full bg-slate-900 rounded-full h-2.5 overflow-hidden border border-slate-800">
          <div 
            className={`h-full transition-all duration-500 ${
              progressPercent >= 100 
                ? 'bg-gradient-to-r from-purple-500 via-indigo-500 to-rose-500' 
                : 'bg-gradient-to-r from-purple-600 to-indigo-500'
            }`}
            style={{ width: `${progressPercent}%` }}
          />
        </div>
      </div>

      {/* 6 Step Sequence Output Cards */}
      {simSteps.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-2.5 pt-2 animate-fade-in">
          {simSteps.map((step) => {
            const isApproved = step.status === 'APPROVED';
            return (
              <div 
                key={step.step}
                className={`p-3 rounded-xl border text-[11px] space-y-1 transition-all ${
                  isApproved
                    ? 'bg-emerald-950/30 border-emerald-500/30 text-emerald-200'
                    : 'bg-rose-950/40 border-rose-500/50 text-rose-200 animate-pulse'
                }`}
              >
                <div className="flex items-center justify-between font-bold">
                  <span className="flex items-center space-x-1">
                    {isApproved ? (
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                    ) : (
                      <AlertTriangle className="w-3.5 h-3.5 text-rose-400" />
                    )}
                    <span>Tx #{step.step}: {isApproved ? 'HTTP 200 OK' : 'HTTP 422 REJECTED'}</span>
                  </span>
                  <span className={isApproved ? 'text-emerald-400' : 'text-rose-400 font-bold'}>
                    ₹{step.amount.toLocaleString('en-IN')}
                  </span>
                </div>
                <p className="text-[10px] text-slate-300 leading-tight">
                  {step.msg}
                </p>
                {!isApproved && (
                  <div className="text-[10px] text-rose-300 pt-1 border-t border-rose-500/30 font-bold">
                    Zero Balance Leakage Guaranteed
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
