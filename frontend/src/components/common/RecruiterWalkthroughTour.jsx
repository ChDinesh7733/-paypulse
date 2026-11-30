import React, { useState } from 'react';
import { Sparkles, ArrowRight, ArrowLeft, CheckCircle2, X, Play, ShieldAlert, GitBranch, Scale, Terminal, Activity, Layers, Award } from 'lucide-react';

const TOUR_STOPS = [
  {
    step: 1,
    tab: 'chaos',
    title: 'Stop 1: High-Concurrency Redlock Mutex (Zero Double-Spend)',
    subtitle: 'Distributed Mutex & Race Condition Defense',
    icon: FlameIcon,
    talkingPoints: [
      'Showcases 20 threads attacking a ₹1,000 wallet simultaneously at the exact millisecond.',
      'Redisson Fair Distributed Lock enforces deterministic FIFO queue ordering (zero thread starvation).',
      'Result: Exactly 1 thread acquires the lock in 32ms; 19 threads are rejected with HTTP 409 Conflict.',
      'Proof: Balance drops to exactly ₹0.00, protecting ₹19,000 from duplicate double-spending.'
    ]
  },
  {
    step: 2,
    tab: 'saga',
    title: 'Stop 2: Distributed Saga with Compensating Rollback',
    subtitle: 'Dual-Write & Partial Network Partition Recovery',
    icon: GitBranch,
    talkingPoints: [
      'Replaces rigid 2PC (Two-Phase Commit) with asynchronous Saga orchestration.',
      'Forward steps: Ingress Validation → Source Debit → Escrow Reserve → Partner Bank Settlement.',
      'Failure injection: When partner bank times out (504), orchestrator automatically executes compensating reverse refund.',
      'Zero financial drift: Funds return to source wallet with immutable compensating journal log.'
    ]
  },
  {
    step: 3,
    tab: 'audit',
    title: 'Stop 3: Mathematical Double-Entry Ledger & Sanctions',
    subtitle: 'Strict Zero-Sum Invariant & Automated OFAC Screening',
    icon: Scale,
    talkingPoints: [
      'Proves mathematically that money cannot be created out of thin air: Σ(Debits) - Σ(Credits) ≡ ₹0.00.',
      'Every transaction writes balanced DR and CR journal legs with Merkle/SHA-256 state digests.',
      'Sub-2ms AML screening against OFAC SDN and PEP lists with automated SAR regulatory XML generator.',
      'Dual-Control (Maker-Checker): Transfers > ₹5L require secondary FIDO2 hardware token authorization.'
    ]
  },
  {
    step: 4,
    tab: 'developer',
    title: 'Stop 4: Cryptographic Webhooks & Embedded Data Mart',
    subtitle: 'Developer Experience & SQL Query Terminal',
    icon: Terminal,
    talkingPoints: [
      'HMAC-SHA256 signature verification (X-PayPulse-Signature: t=...,v1=...) matching Stripe & Razorpay standards.',
      'Dead Letter Queue (DLQ) with 5-stage exponential backoff and 1-click manual re-drive.',
      'Interactive OpenAPI 3.0 code generator in cURL, Node.js, Python, and Java 17 Spring RestClient.',
      'Embedded PostgreSQL SQL console: Query payment_orders, outbox_events, and ledger_entries in-browser.'
    ]
  },
  {
    step: 5,
    tab: 'telemetry',
    title: 'Stop 5: Cloud-Native Kubernetes HPA & JVM APM',
    subtitle: 'Microservice Observability & Production Autoscaling',
    icon: Activity,
    talkingPoints: [
      'Prometheus Micrometer scrape endpoint with G1GC pause time tracking (4.2ms avg vs <10ms SLA).',
      'JVM Heap memory pool utilization (Eden, Survivor, Old Gen) and Redlock p99 wait timeline (31ms).',
      'Kubernetes Cluster Topology across 3 AWS Availability Zones (11 baseline pods).',
      'Interactive Black Friday HPA Surge button: Dynamically provisions +4 worker pods on screen.'
    ]
  },
  {
    step: 6,
    tab: 'overview',
    title: 'Stop 6: Institutional Multi-Currency Treasury & Bulk Payroll',
    subtitle: 'Global Settlement Corridors & Batch Processing',
    icon: Award,
    talkingPoints: [
      'Multi-currency treasury pool across INR, USD, EUR, GBP, AED, and SGD with 0.12% institutional spread.',
      'Spring Boot @Scheduled recurring corporate subscriptions (AWS, Bloomberg, Datadog) with Redlock mutex.',
      'High-volume bulk disbursement engine executing parallel payroll batches across Kafka partitions.',
      'Automated partial failure isolation: Valid payouts settle; invalid accounts are auto-refunded to escrow.'
    ]
  },
  {
    step: 7,
    tab: 'developer',
    title: 'Stop 7: Frontier Breakthroughs & Institutional Cryptography',
    subtitle: 'RBAC Login, Idempotency Explorer, WebCrypto & WASM Policy',
    icon: Sparkles,
    talkingPoints: [
      'Institutional RBAC Login: 5 personas (Maker, Checker, Auditor, SRE, CRO) with live RFC 7519 JWT session inspection.',
      'Idempotency Explorer: Redis SETNX key state and 20-thread race attack proving zero double-spends (<2ms replay).',
      'Browser-Native WebCrypto: Hardware-accelerated window.crypto.subtle ECDSA P-256 and HMAC with 1-bit tamper detection.',
      'Multi-Vector Chaos Engine: 5 fault injection vectors (+850ms latency, Redlock timeout, Saga bank decline, DLQ poison pill).',
      'Policy-as-Code (WASM): Dynamic OPA/Rego compilation to WebAssembly bytecode with zero-downtime hot-reload and <15µs evaluation.'
    ]
  }
];

function FlameIcon(props) {
  return (
    <svg {...props} xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z"/>
    </svg>
  );
}

export default function RecruiterWalkthroughTour({ isOpen, onClose, setActiveTab }) {
  const [currentStopIndex, setCurrentStopIndex] = useState(0);

  if (!isOpen) return null;

  const currentStop = TOUR_STOPS[currentStopIndex];
  const Icon = currentStop.icon;

  const goToStop = (index) => {
    setCurrentStopIndex(index);
    setActiveTab(TOUR_STOPS[index].tab);
  };

  const handleNext = () => {
    if (currentStopIndex < TOUR_STOPS.length - 1) {
      goToStop(currentStopIndex + 1);
    } else {
      onClose();
    }
  };

  const handlePrev = () => {
    if (currentStopIndex > 0) {
      goToStop(currentStopIndex - 1);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/85 backdrop-blur-md animate-fade-in font-sans">
      <div className="bg-slate-900 border border-slate-700/80 rounded-2xl max-w-2xl w-full p-6 space-y-6 shadow-2xl relative">
        {/* Top Accent Gradient */}
        <div className="h-1 bg-gradient-to-r from-indigo-500 via-amber-400 to-emerald-400 absolute top-0 left-0 right-0 rounded-t-2xl" />

        {/* Modal Header */}
        <div className="flex items-center justify-between border-b border-slate-800 pb-4">
          <div className="flex items-center space-x-3">
            <div className="p-2.5 bg-gradient-to-tr from-indigo-600 to-amber-500 text-white rounded-xl shadow-lg">
              <Sparkles className="w-5 h-5 text-amber-200" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h3 className="text-base font-bold text-white tracking-tight">
                  Executive Technical Tour (For Interview Panels)
                </h3>
                <span className="text-[10px] font-mono bg-indigo-500/20 text-indigo-300 border border-indigo-500/30 px-2 py-0.5 rounded-full">
                  Stop {currentStopIndex + 1} of {TOUR_STOPS.length}
                </span>
              </div>
              <p className="text-xs text-slate-400 font-mono">
                Staff-Level Architectural Defense & Invariant Demonstration
              </p>
            </div>
          </div>

          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-white rounded-lg transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Current Stop Card */}
        <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex items-center space-x-3">
            <div className="p-2 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-lg">
              <Icon className="w-5 h-5" />
            </div>
            <div>
              <h4 className="text-sm font-bold text-white tracking-tight">{currentStop.title}</h4>
              <p className="text-xs text-indigo-400 font-mono">{currentStop.subtitle}</p>
            </div>
          </div>

          {/* Key Talking Points for Interviewer */}
          <div className="space-y-2 pt-2 border-t border-slate-800/80 text-xs">
            <span className="text-[10px] font-mono uppercase text-slate-400 font-bold block">
              30-Second Interview Pitch Points:
            </span>
            <ul className="space-y-1.5 text-slate-300 text-[11px] leading-relaxed">
              {currentStop.talkingPoints.map((point, idx) => (
                <li key={idx} className="flex items-start space-x-2">
                  <span className="text-emerald-400 font-bold mt-0.5">✓</span>
                  <span>{point}</span>
                </li>
              ))}
            </ul>
          </div>
        </div>

        {/* Progress Stepper Dots */}
        <div className="flex items-center justify-center space-x-2">
          {TOUR_STOPS.map((stop, idx) => (
            <button
              key={stop.step}
              onClick={() => goToStop(idx)}
              className={`h-2 rounded-full transition-all ${
                idx === currentStopIndex
                  ? 'w-8 bg-indigo-500'
                  : idx < currentStopIndex
                  ? 'w-2 bg-emerald-400'
                  : 'w-2 bg-slate-800'
              }`}
              title={stop.title}
            />
          ))}
        </div>

        {/* Footer Navigation */}
        <div className="flex items-center justify-between pt-2 border-t border-slate-800/80">
          <button
            onClick={onClose}
            className="text-xs text-slate-400 hover:text-white transition-colors"
          >
            Skip Tour
          </button>

          <div className="flex items-center space-x-2">
            <button
              onClick={handlePrev}
              disabled={currentStopIndex === 0}
              className="flex items-center space-x-1 px-3 py-1.5 bg-slate-800 hover:bg-slate-750 disabled:opacity-40 text-slate-300 rounded-xl text-xs font-medium transition-colors"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              <span>Previous</span>
            </button>

            <button
              onClick={handleNext}
              className="flex items-center space-x-1.5 px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-xl text-xs font-semibold transition-all shadow-md shadow-indigo-600/20"
            >
              <span>{currentStopIndex === TOUR_STOPS.length - 1 ? 'Finish Tour' : 'Next Stop'}</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
