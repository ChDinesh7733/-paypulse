import React, { useState } from 'react';
import { GitBranch, Play, RefreshCw, CheckCircle2, XCircle, RotateCcw, AlertTriangle, ArrowRight, ShieldCheck } from 'lucide-react';

export default function SagaVisualizer() {
  const [simulateFailure, setSimulateFailure] = useState(false);
  const [isRunning, setIsRunning] = useState(false);
  const [currentStep, setCurrentStep] = useState(0); // 0: Idle, 1, 2, 3, 4
  const [sagaLogs, setSagaLogs] = useState([]);
  const [sagaStatus, setSagaStatus] = useState('IDLE'); // 'IDLE', 'RUNNING', 'COMPLETED', 'ROLLED_BACK'

  const steps = [
    {
      id: 1,
      title: '1. Initiate Payment',
      service: 'Payment Service',
      desc: 'Create order, acquire Idempotency lock in Redis',
      port: ':8082'
    },
    {
      id: 2,
      title: '2. Debit Source Wallet',
      service: 'Wallet Service',
      desc: 'Acquire Redlock mutex, deduct balance, create LEDGER_DEBIT',
      port: ':8081'
    },
    {
      id: 3,
      title: '3. Core Banking Ingress',
      service: 'External Bank Gateway',
      desc: 'Disburse funds across clearing house (RTGS/ACH)',
      port: 'Partner API'
    },
    {
      id: 4,
      title: '4. Kafka Event Stream',
      service: 'Notification Service',
      desc: 'Emit PAYMENT_COMPLETED event & trigger PDF receipt generator',
      port: ':8083'
    }
  ];

  const addLog = (msg, type = 'info') => {
    const time = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', fractionalSecondDigits: 3 });
    setSagaLogs(prev => [...prev, { time, msg, type }]);
  };

  const runSaga = async () => {
    setIsRunning(true);
    setSagaStatus('RUNNING');
    setSagaLogs([]);
    setCurrentStep(1);

    addLog('SAGA_INITIATED: PaymentSagaOrchestrator spawned [trace=trc_9a4f2e01]', 'info');
    await new Promise(r => setTimeout(r, 600));

    // Step 1: Payment Initiated
    addLog('STEP 1 SUCCESS: Payment entity created in payment_db (Status: PENDING)', 'success');
    setCurrentStep(2);
    await new Promise(r => setTimeout(r, 700));

    // Step 2: Debit Source
    addLog('STEP 2 SUCCESS: Redlock acquired on wlt_source. Deducted ₹25,000. Ledger sequence #4892 created.', 'success');
    setCurrentStep(3);
    await new Promise(r => setTimeout(r, 800));

    // Step 3: External Bank
    if (simulateFailure) {
      addLog('STEP 3 FAILED: 504 GATEWAY_TIMEOUT from Core Bank Gateway. Network partition detected.', 'error');
      setSagaStatus('ROLLING_BACK');
      await new Promise(r => setTimeout(r, 600));

      addLog('COMPENSATION TRIGGERED: PaymentSagaOrchestrator issuing backward rollback.', 'warning');
      await new Promise(r => setTimeout(r, 700));

      // Rollback Step 2
      addLog('COMPENSATION STEP 2: Reversing wallet debit. Crediting ₹25,000 back to source wallet.', 'warning');
      await new Promise(r => setTimeout(r, 600));

      addLog('LEDGER_ROLLBACK: Immutable compensating credit entry posted. Redlock released.', 'success');
      addLog('SAGA_STATUS: ROLLED_BACK (Zero funds lost, full system consistency maintained).', 'error');

      setSagaStatus('ROLLED_BACK');
      setIsRunning(false);
    } else {
      addLog('STEP 3 SUCCESS: Core Bank acknowledged settlement batch [ref=ACH-994120].', 'success');
      setCurrentStep(4);
      await new Promise(r => setTimeout(r, 700));

      // Step 4: Kafka Notification
      addLog('STEP 4 SUCCESS: Emitted PAYMENT_COMPLETED to Apache Kafka topic payment-events.', 'success');
      addLog('NOTIFICATION: PDF Receipt signed with SHA-256 and stored in audit ledger.', 'success');
      addLog('SAGA_STATUS: COMPLETED (Distributed 2PC alternative fully settled).', 'success');

      setSagaStatus('COMPLETED');
      setIsRunning(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900 via-slate-900 to-indigo-950/40 border border-slate-800 rounded-2xl p-6 relative overflow-hidden">
        <div className="relative z-10 max-w-2xl">
          <div className="flex items-center space-x-2 text-indigo-400 text-xs font-mono uppercase tracking-wider mb-2">
            <GitBranch className="w-4 h-4" />
            <span>Saga Orchestration & Backward Compensation</span>
          </div>
          <h2 className="text-xl font-bold text-white tracking-tight">
            Distributed Transaction Resilience (No Distributed Deadlocks)
          </h2>
          <p className="text-xs text-slate-300 mt-2 leading-relaxed">
            In microservices architectures, traditional 2-Phase Commit (2PC) locks tables across databases and introduces severe latency bottlenecks.
            PayPulse uses the <strong>Saga Orchestrator Pattern</strong>: each step commits locally, and if a downstream service crashes, automated <strong>compensating transactions</strong> unwind previously committed mutations to preserve ledger invariants.
          </p>
        </div>
      </div>

      {/* Control Card */}
      <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-5 backdrop-blur-sm">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          
          {/* Toggle Failure Simulation */}
          <div className="flex items-center space-x-3">
            <label className="relative inline-flex items-center cursor-pointer">
              <input
                type="checkbox"
                checked={simulateFailure}
                onChange={(e) => setSimulateFailure(e.target.checked)}
                disabled={isRunning}
                className="sr-only peer"
              />
              <div className="w-11 h-6 bg-slate-800 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-rose-600"></div>
            </label>
            <div>
              <span className="text-xs font-semibold text-white">
                Simulate Destination Bank Crash (HTTP 504 Failure)
              </span>
              <p className="text-[11px] text-slate-400 font-mono">
                {simulateFailure ? 'Triggering automated backward compensating rollback & refund' : 'Executing standard 4-hop distributed settlement'}
              </p>
            </div>
          </div>

          {/* Action Trigger */}
          <button
            onClick={runSaga}
            disabled={isRunning}
            className={`flex items-center space-x-2 px-6 py-2.5 rounded-xl text-sm font-semibold transition-all shadow-lg ${
              isRunning
                ? 'bg-slate-800 text-slate-500 cursor-not-allowed'
                : simulateFailure
                ? 'bg-gradient-to-r from-rose-600 to-amber-600 hover:from-rose-500 hover:to-amber-500 text-white shadow-rose-600/20'
                : 'bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white shadow-indigo-600/20'
            }`}
          >
            {isRunning ? (
              <>
                <RefreshCw className="w-4 h-4 animate-spin text-indigo-400" />
                <span>Orchestrating Saga...</span>
              </>
            ) : (
              <>
                <Play className="w-4 h-4 fill-white" />
                <span>Execute Payment Saga</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Stepper Graphic */}
      <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4 relative">
          {steps.map((step, idx) => {
            const isCompleted = currentStep > step.id || sagaStatus === 'COMPLETED';
            const isCurrent = currentStep === step.id && isRunning;
            const isFailed = simulateFailure && sagaStatus === 'ROLLED_BACK' && step.id === 3;
            const isCompensated = simulateFailure && sagaStatus === 'ROLLED_BACK' && step.id === 2;

            return (
              <div
                key={step.id}
                className={`p-4 rounded-xl border relative transition-all duration-300 ${
                  isFailed
                    ? 'bg-rose-950/20 border-rose-500/50 shadow-lg shadow-rose-500/10'
                    : isCompensated
                    ? 'bg-amber-950/20 border-amber-500/50 shadow-lg shadow-amber-500/10'
                    : isCompleted
                    ? 'bg-emerald-950/20 border-emerald-500/40 shadow-lg shadow-emerald-500/5'
                    : isCurrent
                    ? 'bg-indigo-950/30 border-indigo-500/60 ring-2 ring-indigo-500/20'
                    : 'bg-slate-950/50 border-slate-800/80 opacity-70'
                }`}
              >
                {/* Step Header */}
                <div className="flex items-center justify-between mb-2">
                  <span className="text-[10px] font-mono uppercase tracking-wider text-slate-400">
                    {step.service} <span className="text-slate-400">({step.port})</span>
                  </span>
                  {isFailed ? (
                    <XCircle className="w-4 h-4 text-rose-400" />
                  ) : isCompensated ? (
                    <RotateCcw className="w-4 h-4 text-amber-400 animate-spin" />
                  ) : isCompleted ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  ) : isCurrent ? (
                    <span className="w-2.5 h-2.5 rounded-full bg-indigo-400 animate-ping" />
                  ) : (
                    <span className="w-2 h-2 rounded-full bg-slate-700" />
                  )}
                </div>

                <h4 className="text-sm font-semibold text-white mb-1">
                  {step.title}
                </h4>

                <p className="text-xs text-slate-400 leading-relaxed">
                  {step.desc}
                </p>

                {/* State Tag */}
                <div className="mt-3 pt-2 border-t border-slate-800/80 flex items-center justify-between text-[11px] font-mono">
                  <span className="text-slate-400">Status:</span>
                  <span className={`font-semibold ${
                    isFailed ? 'text-rose-400' :
                    isCompensated ? 'text-amber-400' :
                    isCompleted ? 'text-emerald-400' :
                    isCurrent ? 'text-indigo-400' : 'text-slate-400'
                  }`}>
                    {isFailed ? 'FAILED (504)' :
                     isCompensated ? 'COMPENSATED' :
                     isCompleted ? 'COMMITTED' :
                     isCurrent ? 'IN_FLIGHT' : 'PENDING'}
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Saga Execution Log Terminal */}
      <div className="bg-slate-950 border border-slate-800 rounded-2xl overflow-hidden font-mono text-xs">
        <div className="bg-slate-900/90 px-4 py-2.5 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center space-x-2">
            <span className="w-2.5 h-2.5 rounded-full bg-rose-500/80" />
            <span className="w-2.5 h-2.5 rounded-full bg-amber-500/80" />
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500/80" />
            <span className="text-slate-400 pl-2 text-[11px]">saga-orchestrator.log</span>
          </div>
          <span className="text-[10px] text-slate-400">Resilience4j State: CLOSED</span>
        </div>

        <div className="p-4 space-y-2 max-h-56 overflow-y-auto">
          {sagaLogs.length === 0 ? (
            <p className="text-slate-400 italic">Click "Execute Payment Saga" to trace orchestrator transitions...</p>
          ) : (
            sagaLogs.map((log, idx) => (
              <div key={idx} className="flex items-start space-x-2">
                <span className="text-slate-400 flex-shrink-0">[{log.time}]</span>
                <span className={
                  log.type === 'error' ? 'text-rose-400 font-semibold' :
                  log.type === 'warning' ? 'text-amber-400 font-semibold' :
                  log.type === 'success' ? 'text-emerald-400' : 'text-slate-300'
                }>
                  {log.msg}
                </span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
