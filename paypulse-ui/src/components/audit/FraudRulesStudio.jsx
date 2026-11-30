import React, { useState } from 'react';
import { 
  ShieldAlert, ShieldCheck, AlertTriangle, Play, RefreshCw, Zap, 
  Sliders, Clock, DollarSign, Activity, CheckCircle2, XCircle, ArrowUpRight, Flame
} from 'lucide-react';

const INITIAL_RULES = [
  {
    id: 'velocity',
    code: 'RULE_VELOCITY_BURST',
    name: 'Velocity Burst Detection',
    description: 'Detects rapid-fire transaction bursts within a 10-minute sliding window.',
    threshold: 5,
    unit: 'tx / 10m',
    weight: 40,
    enabled: true,
    category: 'Velocity'
  },
  {
    id: 'amount',
    code: 'RULE_AMOUNT_OUTLIER',
    name: 'Outlier Settlement Ceiling',
    description: 'Flags settlements exceeding baseline deviation (> ₹50,000 elevated, > ₹2,00,000 extreme).',
    threshold: 50000,
    unit: '₹ Limit',
    weight: 45,
    enabled: true,
    category: 'Volume'
  },
  {
    id: 'nocturnal',
    code: 'RULE_NOCTURNAL_ANOMALY',
    name: 'Nocturnal Window Heuristic',
    description: 'Monitors transactions executed between 01:00 UTC and 04:00 UTC (high-risk off-hours).',
    threshold: '01:00 - 04:00',
    unit: 'UTC',
    weight: 20,
    enabled: true,
    category: 'Temporal'
  },
  {
    id: 'counterparty',
    code: 'RULE_COUNTERPARTY_RISK',
    name: 'Unverified Counterparty Sandbox',
    description: 'Flags recipients with unvetted routing prefixes (e.g., node IDs matching 0000*).',
    threshold: 'Prefix 0000*',
    unit: 'Pattern',
    weight: 15,
    enabled: true,
    category: 'Entity'
  }
];

export default function FraudRulesStudio() {
  const [rules, setRules] = useState(INITIAL_RULES);
  const [amount, setAmount] = useState(45000);
  const [utcHour, setUtcHour] = useState(14);
  const [recentTxCount, setRecentTxCount] = useState(2);
  const [isUnverifiedNode, setIsUnverifiedNode] = useState(false);
  const [isEvaluating, setIsEvaluating] = useState(false);
  
  const [evalResult, setEvalResult] = useState({
    riskScore: 12,
    riskTier: 'LOW',
    decision: 'AUTO_APPROVE',
    factors: ['Nominal transaction volume within baseline', 'Standard business hour settlement'],
    velocityScore: 5,
    amountScore: 5,
    temporalScore: 2,
    counterpartyScore: 0,
    latencyMs: 1.4
  });

  const [history, setHistory] = useState([
    {
      id: 'eval-901',
      time: '15:42:01',
      amount: '₹240.00',
      hour: '14:00 UTC',
      txCount: 1,
      score: 12,
      tier: 'LOW',
      decision: 'AUTO_APPROVE',
      factors: ['Nominal volume', 'Verified counterparty']
    },
    {
      id: 'eval-902',
      time: '15:43:18',
      amount: '₹3,20,000.00',
      hour: '02:30 UTC',
      txCount: 7,
      score: 95,
      tier: 'HIGH',
      decision: 'AUTO_BLOCKED',
      factors: ['Extreme amount > ₹2L', 'Velocity burst (7 tx)', 'Nocturnal 02:00 UTC', 'Unverified prefix 0000*']
    }
  ]);

  const toggleRule = (id) => {
    setRules(prev => prev.map(r => r.id === id ? { ...r, enabled: !r.enabled } : r));
  };

  const calculateEvaluation = (amt, hr, count, unverified) => {
    let vScore = 0;
    let aScore = 0;
    let tScore = 0;
    let cScore = 0;
    const factors = [];

    const velocityRule = rules.find(r => r.id === 'velocity');
    if (velocityRule?.enabled) {
      if (count >= velocityRule.threshold) {
        vScore = 40;
        factors.push(`Velocity Burst: ${count} settlements in last 10 minutes (Threshold: ${velocityRule.threshold})`);
      } else if (count >= 3) {
        vScore = 20;
        factors.push(`Accelerated Velocity: ${count} recent settlements`);
      } else {
        vScore = 5;
      }
    }

    const amountRule = rules.find(r => r.id === 'amount');
    if (amountRule?.enabled) {
      if (amt >= 200000) {
        aScore = 45;
        factors.push(`Extreme Amount Outlier: ₹${amt.toLocaleString()} exceeds ₹2,00,000 ceiling`);
      } else if (amt >= amountRule.threshold) {
        aScore = 25;
        factors.push(`Elevated Settlement Volume: ₹${amt.toLocaleString()} exceeds ₹${amountRule.threshold.toLocaleString()}`);
      } else {
        aScore = 5;
      }
    }

    const nocturnalRule = rules.find(r => r.id === 'nocturnal');
    if (nocturnalRule?.enabled) {
      if (hr >= 1 && hr <= 4) {
        tScore = 20;
        factors.push(`Nocturnal Odd-Hours Window: Transaction originated at UTC ${String(hr).padStart(2, '0')}:00`);
      } else {
        tScore = 2;
      }
    }

    const counterpartyRule = rules.find(r => r.id === 'counterparty');
    if (counterpartyRule?.enabled && unverified) {
      cScore = 15;
      factors.push('Unverified Counterparty: Routing node matches untrusted sandbox prefix 0000*');
    }

    const total = Math.min(100, vScore + aScore + tScore + cScore);
    let tier = 'LOW';
    let decision = 'AUTO_APPROVE';

    if (total >= 75) {
      tier = 'HIGH';
      decision = 'AUTO_BLOCKED';
    } else if (total >= 35) {
      tier = 'MODERATE';
      decision = 'STEP_UP_CHALLENGE';
    }

    return {
      riskScore: total,
      riskTier: tier,
      decision,
      factors: factors.length > 0 ? factors : ['Clean transaction telemetry - All risk vectors nominal'],
      velocityScore: vScore,
      amountScore: aScore,
      temporalScore: tScore,
      counterpartyScore: cScore,
      latencyMs: (Math.random() * 0.8 + 1.2).toFixed(1)
    };
  };

  const runEvaluation = async () => {
    setIsEvaluating(true);

    // Call live backend API if reachable, fallback to deterministic calculation
    try {
      const response = await fetch('http://localhost:8080/api/v1/payments/fraud-eval', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          sourceWalletId: '90e886b2-8faa-457f-9113-2c130fa70075',
          targetWalletId: isUnverifiedNode ? '00001111-2222-3333-4444-555566667777' : 'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
          amount: amount,
          simulatedHour: utcHour,
          simulatedTxCount: recentTxCount
        })
      });

      if (response.ok) {
        const data = await response.json();
        const payload = data.data;
        const result = {
          riskScore: payload.riskScore,
          riskTier: payload.riskTier,
          decision: payload.riskScore >= 75 ? 'AUTO_BLOCKED' : payload.riskScore >= 35 ? 'STEP_UP_CHALLENGE' : 'AUTO_APPROVE',
          factors: payload.anomalyFactors.length > 0 ? payload.anomalyFactors : ['Clean transaction telemetry'],
          velocityScore: payload.velocityRiskScore,
          amountScore: payload.amountDeviationScore,
          temporalScore: payload.temporalAnomalyScore,
          counterpartyScore: payload.counterpartyRiskScore,
          latencyMs: 1.8
        };
        setEvalResult(result);
        addToHistory(result);
        setIsEvaluating(false);
        return;
      }
    } catch {
      // Graceful offline fallback
    }

    setTimeout(() => {
      const result = calculateEvaluation(amount, utcHour, recentTxCount, isUnverifiedNode);
      setEvalResult(result);
      addToHistory(result);
      setIsEvaluating(false);
    }, 280);
  };

  const addToHistory = (result) => {
    const newEntry = {
      id: `eval-${Date.now().toString().slice(-4)}`,
      time: new Date().toLocaleTimeString(),
      amount: `₹${amount.toLocaleString()}`,
      hour: `${String(utcHour).padStart(2, '0')}:00 UTC`,
      txCount: recentTxCount,
      score: result.riskScore,
      tier: result.riskTier,
      decision: result.decision,
      factors: result.factors
    };
    setHistory(prev => [newEntry, ...prev.slice(0, 7)]);
  };

  const applyPreset = (presetType) => {
    if (presetType === 'benign') {
      setAmount(250);
      setUtcHour(14);
      setRecentTxCount(1);
      setIsUnverifiedNode(false);
    } else if (presetType === 'burst') {
      setAmount(4500);
      setUtcHour(16);
      setRecentTxCount(6);
      setIsUnverifiedNode(false);
    } else if (presetType === 'drain') {
      setAmount(350000);
      setUtcHour(2);
      setRecentTxCount(8);
      setIsUnverifiedNode(true);
    }
  };

  const getScoreColor = (score) => {
    if (score >= 75) return 'text-rose-400 border-rose-500/40 bg-rose-950/20';
    if (score >= 35) return 'text-amber-400 border-amber-500/40 bg-amber-950/20';
    return 'text-emerald-400 border-emerald-500/40 bg-emerald-950/20';
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 shadow-xl relative font-sans">
      {/* Header */}
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-gradient-to-tr from-rose-600 to-amber-600 text-white rounded-xl shadow-lg">
            <ShieldAlert className="w-6 h-6 text-white" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">AI Anomaly & Fraud Rules Studio</h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-semibold bg-indigo-950 text-indigo-300 border border-indigo-700/50">
                Live Heuristics
              </span>
            </div>
            <p className="text-xs text-slate-400">
              Multi-vector real-time transaction scoring engine with dynamic threshold tuning and attack simulation
            </p>
          </div>
        </div>

        <div className="flex items-center space-x-2 text-xs font-mono">
          <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
          <span className="text-slate-400">P99 Eval Latency:</span>
          <span className="text-emerald-400 font-semibold">{evalResult.latencyMs}ms</span>
        </div>
      </div>

      {/* Preset Scenarios Toolbar */}
      <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-4 flex flex-col md:flex-row items-center justify-between gap-3">
        <div className="flex items-center space-x-2 text-xs text-slate-300">
          <Zap className="w-4 h-4 text-amber-400" />
          <span className="font-semibold text-white">1-Click Attack Presets:</span>
          <span className="text-slate-400 text-[11px] hidden lg:inline">Inject real-world FinTech threat patterns</span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            onClick={() => applyPreset('benign')}
            className="px-3 py-1.5 rounded-lg bg-emerald-950/40 border border-emerald-500/40 hover:bg-emerald-900/40 text-emerald-300 text-xs font-medium transition-all"
          >
            Benign Retail (₹250)
          </button>
          <button
            onClick={() => applyPreset('burst')}
            className="px-3 py-1.5 rounded-lg bg-amber-950/40 border border-amber-500/40 hover:bg-amber-900/40 text-amber-300 text-xs font-medium transition-all"
          >
            Velocity Burst (6 tx/10m)
          </button>
          <button
            onClick={() => applyPreset('drain')}
            className="px-3 py-1.5 rounded-lg bg-rose-950/40 border border-rose-500/40 hover:bg-rose-900/40 text-rose-300 text-xs font-medium transition-all flex items-center space-x-1"
          >
            <Flame className="w-3.5 h-3.5 text-rose-400" />
            <span>Midnight Drain (₹3.5L @ 02:00)</span>
          </button>
        </div>
      </div>

      {/* Main Grid: Interactive Evaluator & Live Radar Meter */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Interactive Simulation Sandbox (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-5">
          <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
            <div className="flex items-center space-x-2">
              <Sliders className="w-4 h-4 text-indigo-400" />
              <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
                Evaluation Parameters
              </h4>
            </div>
            <span className="text-[11px] text-slate-400">Simulate Transaction Ingress</span>
          </div>

          <div className="space-y-4 text-xs">
            {/* Amount Slider */}
            <div>
              <div className="flex justify-between text-slate-300 mb-1.5">
                <span>Settlement Amount:</span>
                <span className="font-mono text-emerald-400 font-bold">₹{amount.toLocaleString()}</span>
              </div>
              <input
                type="range"
                min="100"
                max="500000"
                step="500"
                value={amount}
                onChange={(e) => setAmount(Number(e.target.value))}
                className="w-full accent-emerald-500 bg-slate-800 rounded-lg cursor-pointer h-2"
              />
              <div className="flex justify-between text-[10px] text-slate-400 mt-1">
                <span>₹100 (Micro-pay)</span>
                <span>₹50,000 (Elevated)</span>
                <span>₹2,00,000+ (High-Ticket)</span>
              </div>
            </div>

            {/* Velocity Burst Counter */}
            <div>
              <div className="flex justify-between text-slate-300 mb-1.5">
                <span>10-Minute Transaction Frequency:</span>
                <span className="font-mono text-indigo-400 font-bold">{recentTxCount} settlements</span>
              </div>
              <input
                type="range"
                min="0"
                max="12"
                value={recentTxCount}
                onChange={(e) => setRecentTxCount(Number(e.target.value))}
                className="w-full accent-indigo-500 bg-slate-800 rounded-lg cursor-pointer h-2"
              />
              <div className="flex justify-between text-[10px] text-slate-400 mt-1">
                <span>0 tx (Nominal)</span>
                <span>3 tx (Warning)</span>
                <span>5+ tx (Burst Attack)</span>
              </div>
            </div>

            {/* Temporal Hour Slider */}
            <div>
              <div className="flex justify-between text-slate-300 mb-1.5">
                <span>Origination Timestamp (UTC Hour):</span>
                <span className="font-mono text-amber-400 font-bold">
                  {String(utcHour).padStart(2, '0')}:00 UTC 
                  {utcHour >= 1 && utcHour <= 4 && ' (Nocturnal Window)'}
                </span>
              </div>
              <input
                type="range"
                min="0"
                max="23"
                value={utcHour}
                onChange={(e) => setUtcHour(Number(e.target.value))}
                className="w-full accent-amber-500 bg-slate-800 rounded-lg cursor-pointer h-2"
              />
              <div className="flex justify-between text-[10px] text-slate-400 mt-1">
                <span>00:00</span>
                <span className="text-rose-400 font-semibold">01:00-04:00 (High Risk)</span>
                <span>12:00</span>
                <span>23:00</span>
              </div>
            </div>

            {/* Unverified Counterparty Toggle */}
            <div className="flex items-center justify-between p-3 rounded-lg bg-slate-900/60 border border-slate-800">
              <div>
                <div className="font-medium text-slate-200">Unverified Counterparty Routing</div>
                <div className="text-[11px] text-slate-400">Target wallet starts with unvetted node prefix 0000*</div>
              </div>
              <input
                type="checkbox"
                checked={isUnverifiedNode}
                onChange={(e) => setIsUnverifiedNode(e.target.checked)}
                className="w-4 h-4 rounded text-rose-500 bg-slate-800 border-slate-700 focus:ring-0 cursor-pointer"
              />
            </div>
          </div>

          <button
            onClick={runEvaluation}
            disabled={isEvaluating}
            className="w-full py-2.5 rounded-xl bg-gradient-to-r from-rose-600 via-amber-600 to-indigo-600 hover:from-rose-500 hover:to-indigo-500 text-white font-semibold text-xs tracking-wider uppercase transition-all shadow-lg flex items-center justify-center space-x-2"
          >
            {isEvaluating ? (
              <>
                <RefreshCw className="w-4 h-4 animate-spin text-white" />
                <span>Evaluating Heuristic Vector...</span>
              </>
            ) : (
              <>
                <Play className="w-4 h-4 text-white fill-current" />
                <span>Execute AI Fraud Evaluation</span>
              </>
            )}
          </button>
        </div>

        {/* Right Column: Live Decision Meter & Vector Breakdown (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 flex flex-col justify-between space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Risk Decision Output
            </span>
            <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold border ${getScoreColor(evalResult.riskScore)}`}>
              {evalResult.riskTier} RISK
            </span>
          </div>

          {/* Central Risk Gauge */}
          <div className="flex flex-col items-center justify-center py-2 space-y-2">
            <div className="relative flex items-center justify-center">
              <svg className="w-32 h-32 transform -rotate-90">
                <circle
                  cx="64"
                  cy="64"
                  r="52"
                  stroke="currentColor"
                  strokeWidth="10"
                  className="text-slate-800"
                  fill="transparent"
                />
                <circle
                  cx="64"
                  cy="64"
                  r="52"
                  stroke="currentColor"
                  strokeWidth="10"
                  strokeDasharray={326.7}
                  strokeDashoffset={326.7 - (326.7 * evalResult.riskScore) / 100}
                  className={`transition-all duration-700 ${
                    evalResult.riskScore >= 75
                      ? 'text-rose-500'
                      : evalResult.riskScore >= 35
                      ? 'text-amber-500'
                      : 'text-emerald-500'
                  }`}
                  strokeLinecap="round"
                  fill="transparent"
                />
              </svg>
              <div className="absolute flex flex-col items-center">
                <span className="text-3xl font-extrabold font-mono text-white tracking-tight">
                  {evalResult.riskScore}
                </span>
                <span className="text-[10px] font-mono text-slate-400">/ 100</span>
              </div>
            </div>

            {/* Verdict Action Pill */}
            <div className="text-center">
              <div className="text-[11px] text-slate-400 uppercase tracking-wider">Automated Decision</div>
              <div className={`mt-1 font-mono text-xs font-bold px-3 py-1 rounded-full border inline-block ${
                evalResult.decision === 'AUTO_BLOCKED'
                  ? 'bg-rose-950/60 border-rose-500 text-rose-300'
                  : evalResult.decision === 'STEP_UP_CHALLENGE'
                  ? 'bg-amber-950/60 border-amber-500 text-amber-300'
                  : 'bg-emerald-950/60 border-emerald-500 text-emerald-300'
              }`}>
                {evalResult.decision === 'AUTO_BLOCKED' && '🚫 AUTO-BLOCKED & SAR FILED'}
                {evalResult.decision === 'STEP_UP_CHALLENGE' && '⚠️ 3DS / FIDO2 STEP-UP REQUIRED'}
                {evalResult.decision === 'AUTO_APPROVE' && '✅ INSTANT SETTLEMENT APPROVED'}
              </div>
            </div>
          </div>

          {/* Sub-Vector Progress Bars */}
          <div className="space-y-2 text-xs">
            <div className="flex justify-between text-slate-400 text-[11px]">
              <span>Velocity Vector:</span>
              <span className="font-mono text-slate-200">+{evalResult.velocityScore} pts</span>
            </div>
            <div className="h-1.5 bg-slate-800 rounded-full overflow-hidden">
              <div
                className="h-full bg-indigo-500 rounded-full transition-all duration-500"
                style={{ width: `${(evalResult.velocityScore / 40) * 100}%` }}
              />
            </div>

            <div className="flex justify-between text-slate-400 text-[11px]">
              <span>Amount Deviation Vector:</span>
              <span className="font-mono text-slate-200">+{evalResult.amountScore} pts</span>
            </div>
            <div className="h-1.5 bg-slate-800 rounded-full overflow-hidden">
              <div
                className="h-full bg-emerald-500 rounded-full transition-all duration-500"
                style={{ width: `${(evalResult.amountScore / 45) * 100}%` }}
              />
            </div>

            <div className="flex justify-between text-slate-400 text-[11px]">
              <span>Temporal Heuristic Vector:</span>
              <span className="font-mono text-slate-200">+{evalResult.temporalScore} pts</span>
            </div>
            <div className="h-1.5 bg-slate-800 rounded-full overflow-hidden">
              <div
                className="h-full bg-amber-500 rounded-full transition-all duration-500"
                style={{ width: `${(evalResult.temporalScore / 20) * 100}%` }}
              />
            </div>
          </div>

          {/* Anomaly Factors */}
          <div className="bg-slate-900/80 rounded-lg p-3 border border-slate-800 space-y-1">
            <div className="text-[10px] uppercase font-semibold text-slate-400 tracking-wider">Triggered Factors</div>
            <ul className="space-y-1">
              {evalResult.factors.map((factor, idx) => (
                <li key={idx} className="text-[11px] text-slate-300 flex items-start space-x-1.5">
                  <span className="text-amber-400 mt-0.5">•</span>
                  <span>{factor}</span>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>

      {/* Rules Configuration Table */}
      <div className="bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-4">
        <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
          <div className="flex items-center space-x-2">
            <ShieldCheck className="w-4 h-4 text-emerald-400" />
            <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Active Heuristic Rules Matrix
            </h4>
          </div>
          <span className="text-[11px] text-slate-400 font-mono">
            {rules.filter(r => r.enabled).length} / {rules.length} Rules Active
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-900/60 text-slate-400 font-mono text-[11px] uppercase border-b border-slate-800">
              <tr>
                <th className="py-2.5 px-3">Rule Identifier</th>
                <th className="py-2.5 px-3">Category</th>
                <th className="py-2.5 px-3">Evaluation Threshold</th>
                <th className="py-2.5 px-3">Max Penalty</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono text-slate-300">
              {rules.map((rule) => (
                <tr key={rule.id} className="hover:bg-slate-900/40 transition-colors">
                  <td className="py-2.5 px-3">
                    <div className="font-semibold text-white">{rule.name}</div>
                    <div className="text-[10px] text-slate-400">{rule.code}</div>
                  </td>
                  <td className="py-2.5 px-3">
                    <span className="px-2 py-0.5 rounded text-[10px] bg-slate-800 text-slate-300 border border-slate-700">
                      {rule.category}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-indigo-300 font-medium">
                    {typeof rule.threshold === 'number' ? rule.threshold.toLocaleString() : rule.threshold} {rule.unit}
                  </td>
                  <td className="py-2.5 px-3 text-amber-300 font-bold">
                    +{rule.weight} pts
                  </td>
                  <td className="py-2.5 px-3">
                    <span className={`inline-flex items-center space-x-1 px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      rule.enabled ? 'bg-emerald-950/60 text-emerald-400 border border-emerald-500/40' : 'bg-slate-800 text-slate-400'
                    }`}>
                      <span className={`w-1.5 h-1.5 rounded-full ${rule.enabled ? 'bg-emerald-400 animate-pulse' : 'bg-slate-500'}`} />
                      <span>{rule.enabled ? 'ACTIVE' : 'MUTED'}</span>
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-right">
                    <button
                      onClick={() => toggleRule(rule.id)}
                      className={`px-2.5 py-1 rounded text-[10px] font-semibold transition-all ${
                        rule.enabled 
                          ? 'bg-slate-800 hover:bg-slate-700 text-slate-300' 
                          : 'bg-indigo-600 hover:bg-indigo-500 text-white'
                      }`}
                    >
                      {rule.enabled ? 'Disable' : 'Enable'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Real-time Historical Audit Stream */}
      <div className="bg-slate-950/40 border border-slate-800/80 rounded-xl p-5 space-y-3">
        <div className="flex items-center justify-between border-b border-slate-800/60 pb-3">
          <div className="flex items-center space-x-2">
            <Activity className="w-4 h-4 text-indigo-400" />
            <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Live Evaluation History Stream
            </h4>
          </div>
          <span className="text-[10px] text-slate-400 font-mono">Recent 7 Events</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead className="bg-slate-900/60 text-slate-400 text-[11px] uppercase border-b border-slate-800">
              <tr>
                <th className="py-2 px-3">Time</th>
                <th className="py-2 px-3">Amount</th>
                <th className="py-2 px-3">Window</th>
                <th className="py-2 px-3">Velocity</th>
                <th className="py-2 px-3">Risk Score</th>
                <th className="py-2 px-3">Tier</th>
                <th className="py-2 px-3 text-right">Decision</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/50 text-slate-300">
              {history.map((item) => (
                <tr key={item.id} className="hover:bg-slate-900/30 transition-colors">
                  <td className="py-2 px-3 text-slate-400">{item.time}</td>
                  <td className="py-2 px-3 font-semibold text-white">{item.amount}</td>
                  <td className="py-2 px-3 text-slate-400">{item.hour}</td>
                  <td className="py-2 px-3 text-indigo-300">{item.txCount} tx/10m</td>
                  <td className="py-2 px-3 font-bold text-amber-300">{item.score}/100</td>
                  <td className="py-2 px-3">
                    <span className={`px-1.5 py-0.5 rounded text-[10px] border ${getScoreColor(item.score)}`}>
                      {item.tier}
                    </span>
                  </td>
                  <td className="py-2 px-3 text-right">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                      item.decision === 'AUTO_BLOCKED' ? 'text-rose-400 bg-rose-950/40' :
                      item.decision === 'STEP_UP_CHALLENGE' ? 'text-amber-400 bg-amber-950/40' :
                      'text-emerald-400 bg-emerald-950/40'
                    }`}>
                      {item.decision}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
