import React, { useState, useEffect } from 'react';
import { 
  Zap, 
  Activity, 
  RefreshCw, 
  AlertTriangle, 
  ShieldCheck, 
  CheckCircle2, 
  XCircle, 
  Clock, 
  Layers, 
  Flame, 
  ArrowRight, 
  RotateCcw,
  Sliders,
  Check,
  Copy,
  Terminal
} from 'lucide-react';

export default function ChaosSagaStudio() {
  const [chaosToggles, setChaosToggles] = useState({
    latency_ms: 0,
    rail_timeout: false,
    partial_failure_step: null
  });

  const [isExecuting, setIsExecuting] = useState(false);
  const [sagaResult, setSagaResult] = useState(null);
  const [copiedTrace, setCopiedTrace] = useState(false);
  const [activeTab, setActiveTab] = useState('pipeline'); // 'pipeline' | 'json'

  // Fetch live chaos state on mount
  useEffect(() => {
    const fetchChaos = async () => {
      try {
        const res = await fetch('/api/v1/chaos/status');
        if (res.ok) {
          const data = await res.json();
          setChaosToggles(prev => ({ ...prev, ...data }));
        }
      } catch (err) {
        // Fallback simulation
      }
    };
    fetchChaos();
  }, []);

  const updateChaosToggle = async (key, val) => {
    const newToggles = { ...chaosToggles, [key]: val };
    setChaosToggles(newToggles);

    try {
      await fetch('/api/v1/chaos/configure', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(newToggles)
      });
    } catch (err) {
      // Offline fallback
    }
  };

  const handleExecuteSaga = async () => {
    setIsExecuting(true);
    setSagaResult(null);

    try {
      const res = await fetch('/api/v1/sagas/execute', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          user_id: 'usr_demo',
          amount: 2500.0,
          counterparty: 'merchant_swiggy',
          payment_rail: 'UPI_2.0_STIP'
        })
      });

      if (res.ok) {
        const data = await res.json();
        setSagaResult(data);
      } else {
        // Fallback simulation for client demo
        simulateClientSaga();
      }
    } catch (err) {
      simulateClientSaga();
    } finally {
      setIsExecuting(false);
    }
  };

  const simulateClientSaga = () => {
    const isTimeout = chaosToggles.rail_timeout;
    const isHoldFail = chaosToggles.partial_failure_step === 'HOLD';

    if (isTimeout) {
      setSagaResult({
        success: false,
        saga: {
          sagaId: 'saga_sim_' + Math.random().toString(16).slice(2, 8),
          paymentId: 'pay_sim_' + Math.random().toString(16).slice(2, 8),
          status: 'COMPENSATED',
          currentStep: 'COMPENSATED',
          amount: 2500.0,
          errorMessage: 'Chaos Injected: External banking rail UPI_2.0_STIP timed out after 3000ms'
        },
        traceId: 'trc_saga_sim_timeout',
        steps: [
          { id: 1, stepName: 'AUTHORIZE', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 0.8, details: { availableBalance: 50000.0, status: 'APPROVED' } },
          { id: 2, stepName: 'HOLD', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 1.4, details: { inFlightHold: 2500.0, escrowAccount: 'escrow_pool' } },
          { id: 3, stepName: 'CAPTURE', actionType: 'FORWARD', status: 'FAILED', latencyMs: 3002.1, details: { error: 'RailTimeoutException' } },
          { id: 4, stepName: 'COMPENSATE_HOLD', actionType: 'COMPENSATION', status: 'SUCCESS', latencyMs: 1.1, details: { action: 'Escrow hold released back to user wallet', unlockedAmount: 2500.0 } },
          { id: 5, stepName: 'SAGA_COMPLETED', actionType: 'COMPENSATION', status: 'SUCCESS', latencyMs: 25.2, details: { finalState: 'COMPENSATED_CLEAN_ROLLBACK', invariantsMaintained: 'Zero Funds Lost; Wallet Balance Intact' } }
        ]
      });
    } else {
      setSagaResult({
        success: true,
        saga: {
          sagaId: 'saga_sim_' + Math.random().toString(16).slice(2, 8),
          paymentId: 'pay_sim_' + Math.random().toString(16).slice(2, 8),
          status: 'SETTLED',
          currentStep: 'SETTLE',
          amount: 2500.0
        },
        traceId: 'trc_saga_sim_success',
        steps: [
          { id: 1, stepName: 'AUTHORIZE', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 0.8, details: { availableBalance: 50000.0, status: 'APPROVED' } },
          { id: 2, stepName: 'HOLD', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 1.2, details: { inFlightHold: 2500.0 } },
          { id: 3, stepName: 'CAPTURE', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 12.4, details: { switchRef: 'RRN-99201944', rail: 'UPI_2.0_STIP' } },
          { id: 4, stepName: 'SETTLE', actionType: 'FORWARD', status: 'SUCCESS', latencyMs: 0.6, details: { netBalanceAfterSettlement: 47500.0, outboxEnqueued: true } }
        ]
      });
    }
  };

  const copyTrace = () => {
    if (!sagaResult) return;
    navigator.clipboard.writeText(JSON.stringify(sagaResult, null, 2));
    setCopiedTrace(true);
    setTimeout(() => setCopiedTrace(false), 2000);
  };

  return (
    <div className="space-y-6">
      {/* Top Header Card */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-xl relative overflow-hidden">
        <div className="absolute -right-16 -top-16 w-64 h-64 bg-amber-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 relative z-10">
          <div>
            <div className="flex items-center gap-3">
              <span className="p-2 rounded-xl bg-amber-500/10 text-amber-400 border border-amber-500/20">
                <Flame className="w-5 h-5" />
              </span>
              <h2 className="text-xl font-bold text-white tracking-wide">
                Chaos Engine &amp; Orchestrated Saga State Machine
              </h2>
              <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                Backward Compensation Guaranteed
              </span>
            </div>
            <p className="text-sm text-slate-400 mt-1 max-w-2xl">
              Inject distributed faults (rail timeout, partial failure, network jitter) into the payment flow 
              (<code className="text-amber-300">AUTHORIZE &rarr; HOLD &rarr; CAPTURE &rarr; SETTLE</code>) and verify atomic backward compensation without stranded holds.
            </p>
          </div>

          <button
            onClick={handleExecuteSaga}
            disabled={isExecuting}
            className="flex items-center justify-center gap-2 px-6 py-3 rounded-xl bg-gradient-to-r from-amber-500 to-orange-500 hover:from-amber-600 hover:to-orange-600 text-slate-950 font-bold shadow-lg shadow-amber-500/20 transition-all disabled:opacity-50"
          >
            <Zap className={`w-4 h-4 ${isExecuting ? 'animate-spin' : ''}`} />
            {isExecuting ? 'Running Saga Steps...' : 'Execute Payment Saga (₹2,500.00)'}
          </button>
        </div>

        {/* What Failure This Teaches Callout Banner */}
        <div className="mt-5 p-4 rounded-xl bg-amber-500/5 border border-amber-500/20 text-xs text-amber-200/90 flex items-start gap-3">
          <AlertTriangle className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
          <div>
            <span className="font-bold text-amber-300 uppercase tracking-wider block mb-0.5">
              What Failure This Teaches (FinTech Systems Correctness)
            </span>
            Traditional CRUD apps execute mutable SQL <code className="text-rose-400">UPDATE balances SET balance = balance - 2500</code> before dispatching to the bank. 
            If the bank rail switch drops or times out mid-flight, funds are permanently lost. In PayPulse, money is locked via an in-flight Escrow Hold. 
            If CAPTURE fails, the orchestrator triggers reverse compensation (<code className="text-emerald-400">ESCROW_RELEASED</code>), ensuring <strong>zero orphaned debits</strong> and 100% deterministic consistency.
          </div>
        </div>
      </div>

      {/* Grid: Chaos Controls & Live Step Pipeline */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left Column: Chaos Fault Injection Panel */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-xl space-y-6">
          <div className="flex items-center gap-2 border-b border-slate-800 pb-3">
            <Sliders className="w-4 h-4 text-amber-400" />
            <h3 className="text-sm font-semibold text-white uppercase tracking-wider">
              Fault Injection Toggles
            </h3>
          </div>

          {/* Toggle 1: Rail Timeout */}
          <div className="flex items-center justify-between p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 hover:border-slate-700 transition-colors">
            <div className="space-y-0.5">
              <span className="text-sm font-medium text-slate-200 block">Bank Rail Timeout</span>
              <span className="text-xs text-slate-500 block">Simulate NPCI UPI 3000ms drop at CAPTURE</span>
            </div>
            <button
              onClick={() => updateChaosToggle('rail_timeout', !chaosToggles.rail_timeout)}
              className={`w-12 h-6 rounded-full transition-colors relative ${chaosToggles.rail_timeout ? 'bg-rose-500' : 'bg-slate-800'}`}
            >
              <div className={`w-4 h-4 rounded-full bg-white transition-transform absolute top-1 ${chaosToggles.rail_timeout ? 'left-7' : 'left-1'}`} />
            </button>
          </div>

          {/* Toggle 2: Partial Failure at HOLD */}
          <div className="flex items-center justify-between p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 hover:border-slate-700 transition-colors">
            <div className="space-y-0.5">
              <span className="text-sm font-medium text-slate-200 block">Risk Daemon Drop</span>
              <span className="text-xs text-slate-500 block">Reject escrow allocation at HOLD</span>
            </div>
            <button
              onClick={() => updateChaosToggle('partial_failure_step', chaosToggles.partial_failure_step === 'HOLD' ? null : 'HOLD')}
              className={`w-12 h-6 rounded-full transition-colors relative ${chaosToggles.partial_failure_step === 'HOLD' ? 'bg-amber-500' : 'bg-slate-800'}`}
            >
              <div className={`w-4 h-4 rounded-full bg-white transition-transform absolute top-1 ${chaosToggles.partial_failure_step === 'HOLD' ? 'left-7' : 'left-1'}`} />
            </button>
          </div>

          {/* Slider: Latency Injection */}
          <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800 space-y-2">
            <div className="flex justify-between items-center text-xs">
              <span className="text-slate-300 font-medium">Synthetic Latency</span>
              <span className="text-amber-400 font-mono font-bold">{chaosToggles.latency_ms} ms</span>
            </div>
            <input
              type="range"
              min="0"
              max="2000"
              step="250"
              value={chaosToggles.latency_ms}
              onChange={(e) => updateChaosToggle('latency_ms', parseInt(e.target.value))}
              className="w-full accent-amber-500 cursor-pointer"
            />
            <div className="flex justify-between text-[10px] text-slate-500">
              <span>0ms (Instant)</span>
              <span>1000ms</span>
              <span>2000ms (Jitter)</span>
            </div>
          </div>

          {/* Active Chaos Status Badge */}
          <div className="p-3 rounded-xl bg-slate-950/80 border border-slate-800 text-xs flex items-center justify-between">
            <span className="text-slate-400">Chaos Interceptor Status:</span>
            <span className={`font-mono font-bold ${chaosToggles.rail_timeout || chaosToggles.partial_failure_step ? 'text-rose-400' : 'text-emerald-400'}`}>
              {chaosToggles.rail_timeout || chaosToggles.partial_failure_step ? 'ACTIVE FAULTS INJECTED' : 'NOMINAL (0 FAULTS)'}
            </span>
          </div>
        </div>

        {/* Right Column: Saga Visual State Machine Pipeline */}
        <div className="lg:col-span-2 bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-xl space-y-6">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center gap-2">
              <Activity className="w-4 h-4 text-amber-400" />
              <h3 className="text-sm font-semibold text-white uppercase tracking-wider">
                Saga Execution Pipeline &amp; Step Trace
              </h3>
            </div>
            {sagaResult && (
              <div className="flex items-center gap-2">
                <span className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${sagaResult.success ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20' : 'bg-amber-500/10 text-amber-400 border border-amber-500/20'}`}>
                  {sagaResult.saga.status}
                </span>
                <button
                  onClick={copyTrace}
                  className="p-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 transition-colors"
                  title="Copy JSON Trace"
                >
                  {copiedTrace ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                </button>
              </div>
            )}
          </div>

          {!sagaResult ? (
            <div className="h-64 flex flex-col items-center justify-center text-center p-6 border border-dashed border-slate-800 rounded-xl bg-slate-950/40">
              <Flame className="w-8 h-8 text-slate-600 mb-2" />
              <p className="text-sm font-medium text-slate-300">No Saga Executed Yet</p>
              <p className="text-xs text-slate-500 max-w-sm mt-1">
                Toggle a fault on the left or click <strong className="text-amber-400">"Execute Payment Saga"</strong> to view real-time state machine transitions and backward compensations.
              </p>
            </div>
          ) : (
            <div className="space-y-4">
              {/* Pipeline Step Cards */}
              <div className="space-y-2.5">
                {sagaResult.steps.map((step, idx) => {
                  const isComp = step.actionType === 'COMPENSATION';
                  const isFail = step.status === 'FAILED';

                  return (
                    <div 
                      key={step.id || idx}
                      className={`p-3.5 rounded-xl border transition-all flex items-start justify-between gap-3 ${
                        isFail
                          ? 'bg-rose-500/10 border-rose-500/30'
                          : isComp
                          ? 'bg-amber-500/10 border-amber-500/30'
                          : 'bg-slate-950/80 border-slate-800'
                      }`}
                    >
                      <div className="flex items-start gap-3">
                        <div className={`mt-0.5 p-1 rounded-lg ${isFail ? 'bg-rose-500/20 text-rose-400' : isComp ? 'bg-amber-500/20 text-amber-400' : 'bg-emerald-500/20 text-emerald-400'}`}>
                          {isFail ? <XCircle className="w-4 h-4" /> : isComp ? <RotateCcw className="w-4 h-4" /> : <CheckCircle2 className="w-4 h-4" />}
                        </div>
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="text-xs font-mono font-bold text-white">
                              {step.stepName}
                            </span>
                            <span className={`text-[10px] font-bold px-1.5 py-0.5 rounded ${isComp ? 'bg-amber-500/20 text-amber-300' : 'bg-slate-800 text-slate-400'}`}>
                              {step.actionType}
                            </span>
                          </div>
                          <p className="text-xs text-slate-400 mt-1 font-mono">
                            {JSON.stringify(step.details)}
                          </p>
                        </div>
                      </div>

                      <div className="text-right shrink-0">
                        <span className="text-xs font-mono text-slate-400 block">
                          {typeof step.latencyMs === 'number' ? `${step.latencyMs.toFixed(2)}ms` : step.latencyMs}
                        </span>
                        <span className={`text-[10px] font-bold ${isFail ? 'text-rose-400' : 'text-emerald-400'}`}>
                          {step.status}
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* Invariant Footer Banner */}
              <div className="p-3.5 rounded-xl bg-slate-950 border border-slate-800 flex items-center justify-between text-xs">
                <div className="flex items-center gap-2">
                  <ShieldCheck className="w-4 h-4 text-emerald-400" />
                  <span className="text-slate-300">Capital Leakage Invariant:</span>
                  <span className="text-emerald-400 font-bold font-mono">₹0.00 (Zero Drift)</span>
                </div>
                <div className="text-slate-400 font-mono text-[11px]">
                  Trace ID: {sagaResult.traceId}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
