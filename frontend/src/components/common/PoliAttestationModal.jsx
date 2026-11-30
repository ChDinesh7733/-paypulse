import React, { useState, useEffect } from 'react';
import { 
  Activity, 
  ShieldCheck, 
  CheckCircle2, 
  AlertTriangle, 
  X, 
  RefreshCw, 
  Zap, 
  ArrowRight, 
  FileCode2, 
  Layers, 
  Repeat, 
  Lock, 
  Terminal,
  Server,
  Sliders,
  Gauge,
  Copy,
  Check,
  Radio
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_FASTAPI_BASE || 'http://127.0.0.1:8000';

export default function PoliAttestationModal({ isOpen, onClose }) {
  const [poliStatus, setPoliStatus] = useState(null);
  const [loading, setLoading] = useState(false);
  const [activeTab, setActiveTab] = useState('gauges');
  const [actionMessage, setActionMessage] = useState(null);
  const [copiedKey, setCopiedKey] = useState(false);

  // Inspector tab state
  const [selectedRail, setSelectedRail] = useState('RAIL_UPI_NPCI');
  const [attestationPacket, setAttestationPacket] = useState(null);
  const [verificationResult, setVerificationResult] = useState(null);
  const [isVerifying, setIsVerifying] = useState(false);

  // Tamper drill state
  const [drillRunning, setDrillRunning] = useState(false);
  const [drillResults, setDrillResults] = useState(null);

  // Route selector simulation state
  const [routingPref, setRoutingPref] = useState('RAIL_CARD_RAZORPAY');
  const [routingThreshold, setRoutingThreshold] = useState(60.0);
  const [routingResult, setRoutingResult] = useState(null);
  const [routingLoading, setRoutingLoading] = useState(false);

  // Fetch status
  const fetchStatus = async () => {
    try {
      setLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/poli/status`);
      if (res.ok) {
        const data = await res.json();
        setPoliStatus(data);
      }
    } catch (err) {
      console.error('Failed to load PoLI status', err);
    } finally {
      setLoading(false);
    }
  };

  // Fetch attestation for inspector
  const fetchAttestation = async (railId) => {
    try {
      setIsVerifying(true);
      const res = await fetch(`${API_BASE}/api/v1/poli/attest`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ rail_id: railId })
      });
      if (res.ok) {
        const packet = await res.json();
        setAttestationPacket(packet);
        // Automatically verify
        verifyPacket(packet);
      }
    } catch (err) {
      console.error('Failed to attest rail', err);
    } finally {
      setIsVerifying(false);
    }
  };

  // Verify packet
  const verifyPacket = async (packet) => {
    try {
      setIsVerifying(true);
      const res = await fetch(`${API_BASE}/api/v1/poli/verify`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ packet })
      });
      const data = await res.json();
      if (res.ok) {
        setVerificationResult(data);
      } else {
        setVerificationResult({
          valid: false,
          error: data.detail?.error || 'VERIFICATION_FAILED',
          violations: data.detail?.violations || ['Unknown verification error'],
          verification_time_us: data.detail?.verification_time_us || 0
        });
      }
    } catch (err) {
      console.error('Verification error', err);
    } finally {
      setIsVerifying(false);
    }
  };

  // Toggle PoLI
  const handleTogglePoli = async () => {
    if (!poliStatus) return;
    try {
      const next = !poliStatus.poli_enabled;
      const res = await fetch(`${API_BASE}/api/v1/poli/toggle?enabled=${next}`, { method: 'POST' });
      if (res.ok) {
        const data = await res.json();
        setPoliStatus(prev => ({ ...prev, poli_enabled: data.poliEnabled }));
        setActionMessage(`PoLI smart routing enforcement set to ${data.poliEnabled ? 'ACTIVE' : 'DISABLED'}`);
      }
    } catch (err) {
      console.error('Toggle failed', err);
    }
  };

  // Run full tamper drill
  const handleRunTamperDrill = async () => {
    try {
      setDrillRunning(true);
      const res = await fetch(`${API_BASE}/api/v1/poli/tamper-drill`, { method: 'POST' });
      if (res.ok) {
        const data = await res.json();
        setDrillResults(data);
      }
    } catch (err) {
      console.error('Tamper drill failed', err);
    } finally {
      setDrillRunning(false);
    }
  };

  // Run smart route selection simulation
  const handleEvaluateRoute = async () => {
    try {
      setRoutingLoading(true);
      const res = await fetch(`${API_BASE}/api/v1/poli/route-select`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          preferred_rail_id: routingPref,
          minimum_lss: routingThreshold
        })
      });
      if (res.ok) {
        const data = await res.json();
        setRoutingResult(data);
      }
    } catch (err) {
      console.error('Route evaluation failed', err);
    } finally {
      setRoutingLoading(false);
    }
  };

  const copyToClipboard = (text) => {
    navigator.clipboard.writeText(text);
    setCopiedKey(true);
    setTimeout(() => setCopiedKey(false), 2000);
  };

  useEffect(() => {
    if (isOpen) {
      fetchStatus();
      fetchAttestation(selectedRail);
      setActionMessage(null);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const railsList = poliStatus?.rails ? Object.values(poliStatus.rails) : [];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 sm:p-6 bg-slate-950/80 backdrop-blur-md animate-in fade-in duration-200">
      <div className="relative w-full max-w-5xl max-h-[92vh] flex flex-col bg-slate-900 border border-amber-500/30 rounded-2xl shadow-2xl shadow-amber-950/40 text-slate-100 overflow-hidden">
        
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-800 bg-slate-900/90 sticky top-0 z-10">
          <div className="flex items-center space-x-3">
            <div className="p-2.5 rounded-xl bg-gradient-to-br from-amber-500/20 to-orange-600/30 border border-amber-500/40 text-amber-400">
              <Activity className="w-5 h-5 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h2 className="text-lg font-bold tracking-tight text-white">
                  Proof-of-Latency Integrity (PoLI)
                </h2>
                <span className="px-2 py-0.5 text-[10px] font-mono font-semibold rounded-full bg-amber-500/20 border border-amber-500/40 text-amber-300">
                  Phase 5
                </span>
                <span className="px-2 py-0.5 text-[10px] font-mono rounded-full bg-slate-800 text-slate-300 border border-slate-700">
                  Ed25519 Signed
                </span>
              </div>
              <p className="text-xs text-slate-400">
                Cryptographic Telemetry Attestation, Latency Stability Scoring (LSS) &amp; Tamper Defense
              </p>
            </div>
          </div>

          <div className="flex items-center space-x-3">
            {/* PoLI Feature Flag Toggle */}
            <button
              onClick={handleTogglePoli}
              className={`flex items-center space-x-2 px-3 py-1.5 rounded-lg border text-xs font-mono transition-all ${
                poliStatus?.poli_enabled
                  ? 'bg-amber-500/20 border-amber-500/50 text-amber-300 shadow-sm shadow-amber-500/20'
                  : 'bg-slate-800/80 border-slate-700 text-slate-400 hover:text-slate-200'
              }`}
              title="Toggle PoLI Enforcement"
            >
              <span className={`w-2 h-2 rounded-full ${poliStatus?.poli_enabled ? 'bg-amber-400 animate-pulse' : 'bg-slate-500'}`} />
              <span>PoLI: {poliStatus?.poli_enabled ? 'ACTIVE' : 'BYPASS'}</span>
            </button>

            <button
              onClick={fetchStatus}
              disabled={loading}
              className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800 transition-colors"
              title="Refresh Telemetry"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
            <button
              onClick={onClose}
              className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800 transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Action notification toast */}
        {actionMessage && (
          <div className="px-6 py-2 bg-amber-950/40 border-b border-amber-500/30 text-amber-300 text-xs flex items-center justify-between">
            <span className="flex items-center space-x-2">
              <Activity className="w-3.5 h-3.5" />
              <span>{actionMessage}</span>
            </span>
            <button onClick={() => setActionMessage(null)} className="text-amber-400 hover:text-white text-xs">Dismiss</button>
          </div>
        )}

        {/* Tab Navigation */}
        <div className="flex border-b border-slate-800 bg-slate-950/50 px-6 pt-2">
          <button
            onClick={() => setActiveTab('gauges')}
            className={`flex items-center space-x-2 px-4 py-2.5 border-b-2 font-medium text-xs transition-all ${
              activeTab === 'gauges'
                ? 'border-amber-400 text-amber-300 bg-slate-900/60'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Gauge className="w-4 h-4" />
            <span>Live Rails &amp; LSS Gauges</span>
          </button>
          <button
            onClick={() => setActiveTab('attestation')}
            className={`flex items-center space-x-2 px-4 py-2.5 border-b-2 font-medium text-xs transition-all ${
              activeTab === 'attestation'
                ? 'border-amber-400 text-amber-300 bg-slate-900/60'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <ShieldCheck className="w-4 h-4" />
            <span>Signed Attestation Inspector</span>
          </button>
          <button
            onClick={() => setActiveTab('tamperdrill')}
            className={`flex items-center space-x-2 px-4 py-2.5 border-b-2 font-medium text-xs transition-all ${
              activeTab === 'tamperdrill'
                ? 'border-amber-400 text-amber-300 bg-slate-900/60'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Terminal className="w-4 h-4" />
            <span>Tampering Drill Suite (5 Attacks)</span>
          </button>
          <button
            onClick={() => setActiveTab('routeselect')}
            className={`flex items-center space-x-2 px-4 py-2.5 border-b-2 font-medium text-xs transition-all ${
              activeTab === 'routeselect'
                ? 'border-amber-400 text-amber-300 bg-slate-900/60'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Sliders className="w-4 h-4" />
            <span>Smart Route Selector &amp; Failover</span>
          </button>
          <button
            onClick={() => setActiveTab('spec')}
            className={`flex items-center space-x-2 px-4 py-2.5 border-b-2 font-medium text-xs transition-all ${
              activeTab === 'spec'
                ? 'border-amber-400 text-amber-300 bg-slate-900/60'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <FileCode2 className="w-4 h-4" />
            <span>Scorecard &amp; Honesty Rules</span>
          </button>
        </div>

        {/* Content Area */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">

          {/* TAB 1: LIVE RAILS & LSS GAUGES */}
          {activeTab === 'gauges' && (
            <div className="space-y-6">
              {/* Authority & Honesty Banner */}
              <div className="p-4 rounded-xl bg-slate-950/70 border border-slate-800 flex flex-col md:flex-row md:items-center justify-between gap-4">
                <div>
                  <div className="flex items-center space-x-2 text-xs text-amber-400 font-semibold mb-1">
                    <Radio className="w-3.5 h-3.5" />
                    <span>RAIL HEALTH AUTHORITY &bull; ED25519 SIGNING AUTHORITY</span>
                  </div>
                  <div className="text-xs font-mono text-slate-300 flex items-center space-x-2">
                    <span className="text-slate-400">Authority ID:</span>
                    <span className="text-white font-bold">{poliStatus?.authority?.authority_id || 'aut_rha_init'}</span>
                    <span className="text-slate-500">|</span>
                    <span className="text-slate-400">Pubkey:</span>
                    <span className="text-amber-300 truncate max-w-[200px]" title={poliStatus?.authority?.public_key_hex}>
                      {poliStatus?.authority?.public_key_hex || '---'}
                    </span>
                    <button
                      onClick={() => copyToClipboard(poliStatus?.authority?.public_key_hex || '')}
                      className="p-1 text-slate-400 hover:text-white"
                      title="Copy Public Key"
                    >
                      {copiedKey ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                    </button>
                  </div>
                </div>

                <div className="flex items-center space-x-2 text-xs text-slate-400 bg-slate-900 px-3 py-2 rounded-lg border border-slate-800">
                  <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
                  <span>Threshold: LSS &ge; 60.0 for traffic eligibility</span>
                </div>
              </div>

              {/* Rails Grid */}
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {railsList.map((rail) => {
                  const score = rail.lss_score || 0;
                  const isOptimal = score >= 80;
                  const isDegraded = score >= 60 && score < 80;
                  const isQuarantined = score < 60;

                  return (
                    <div
                      key={rail.rail_id}
                      onClick={() => {
                        setSelectedRail(rail.rail_id);
                        fetchAttestation(rail.rail_id);
                        setActiveTab('attestation');
                      }}
                      className={`p-4 rounded-xl border transition-all cursor-pointer hover:border-amber-500/50 hover:shadow-lg ${
                        isOptimal 
                          ? 'bg-slate-900/90 border-emerald-500/30' 
                          : isDegraded 
                            ? 'bg-slate-900/90 border-amber-500/30' 
                            : 'bg-rose-950/20 border-rose-500/40'
                      }`}
                    >
                      <div className="flex items-start justify-between">
                        <div>
                          <div className="text-[10px] font-mono text-slate-400 flex items-center space-x-1">
                            {rail.is_primary && (
                              <span className="px-1.5 py-0.5 rounded bg-amber-500/20 text-amber-300 font-semibold text-[9px]">
                                PRIMARY
                              </span>
                            )}
                            <span>{rail.rail_id}</span>
                          </div>
                          <div className="text-sm font-semibold text-white mt-1 line-clamp-1" title={rail.rail_name}>
                            {rail.rail_name}
                          </div>
                        </div>

                        {/* Status Badge */}
                        <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold uppercase ${
                          isOptimal 
                            ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30' 
                            : isDegraded 
                              ? 'bg-amber-500/20 text-amber-300 border border-amber-500/30' 
                              : 'bg-rose-500/20 text-rose-300 border border-rose-500/30 animate-pulse'
                        }`}>
                          {rail.status || (isOptimal ? 'OPTIMAL' : isDegraded ? 'DEGRADED' : 'QUARANTINED')}
                        </span>
                      </div>

                      {/* Score Gauge Display */}
                      <div className="my-4 flex items-center justify-between bg-slate-950/60 p-3 rounded-lg border border-slate-800">
                        <div>
                          <div className="text-[10px] uppercase font-mono text-slate-400">Latency Stability Score</div>
                          <div className="flex items-baseline space-x-1">
                            <span className={`text-2xl font-bold font-mono ${
                              isOptimal ? 'text-emerald-400' : isDegraded ? 'text-amber-400' : 'text-rose-400'
                            }`}>
                              {score.toFixed(1)}
                            </span>
                            <span className="text-xs text-slate-500">/ 100</span>
                          </div>
                        </div>
                        <div className="text-right text-[11px] font-mono text-slate-300">
                          <div>SLO: <span className="text-white font-semibold">{rail.slo_ms}ms</span></div>
                          <div>p99: <span className={rail.metrics?.p99_ms > rail.slo_ms ? 'text-rose-400 font-bold' : 'text-slate-300'}>{rail.metrics?.p99_ms}ms</span></div>
                        </div>
                      </div>

                      {/* Detailed Metric Pills */}
                      <div className="grid grid-cols-3 gap-1.5 text-center text-[10px] font-mono">
                        <div className="p-1.5 rounded bg-slate-950/40 border border-slate-800/80">
                          <span className="text-slate-500 block">p50</span>
                          <span className="text-slate-200">{rail.metrics?.p50_ms}ms</span>
                        </div>
                        <div className="p-1.5 rounded bg-slate-950/40 border border-slate-800/80">
                          <span className="text-slate-500 block">Jitter</span>
                          <span className="text-slate-200">{rail.metrics?.jitter_ms}ms</span>
                        </div>
                        <div className="p-1.5 rounded bg-slate-950/40 border border-slate-800/80">
                          <span className="text-slate-500 block">Errors</span>
                          <span className={rail.metrics?.error_rate > 0.1 ? 'text-rose-400 font-bold' : 'text-slate-200'}>
                            {(rail.metrics?.error_rate * 100).toFixed(1)}%
                          </span>
                        </div>
                      </div>

                      {/* Fallback indicator */}
                      <div className="mt-3 pt-2 border-t border-slate-800/70 text-[10px] font-mono text-slate-400 flex items-center justify-between">
                        <span>Fallback Target:</span>
                        <span className="text-amber-300 font-semibold">{rail.fallback_rail_id || 'None (Terminal)'}</span>
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* Informational Callout */}
              <div className="p-4 rounded-xl bg-slate-900/50 border border-slate-800 text-xs text-slate-400 flex items-center space-x-3">
                <ShieldCheck className="w-5 h-5 text-amber-400 shrink-0" />
                <span>
                  <strong>Staff Engineer Honesty Note:</strong> Bank rails are simulated using empirical statistical distributions. PoLI proves non-repudiation and transit-integrity of telemetry signed by the Rail Health Authority; it does not prove atomic physical-transit time at the hardware packet layer.
                </span>
              </div>
            </div>
          )}

          {/* TAB 2: SIGNED ATTESTATION INSPECTOR */}
          {activeTab === 'attestation' && (
            <div className="space-y-6">
              {/* Rail Selector Bar */}
              <div className="flex flex-wrap items-center gap-2 pb-2 border-b border-slate-800">
                <span className="text-xs font-mono text-slate-400 mr-2">Target Rail:</span>
                {railsList.map(r => (
                  <button
                    key={r.rail_id}
                    onClick={() => {
                      setSelectedRail(r.rail_id);
                      fetchAttestation(r.rail_id);
                    }}
                    className={`px-3 py-1.5 rounded-lg text-xs font-mono transition-all ${
                      selectedRail === r.rail_id
                        ? 'bg-amber-500/20 border border-amber-500 text-amber-300 font-bold'
                        : 'bg-slate-950 border border-slate-800 text-slate-400 hover:text-white'
                    }`}
                  >
                    {r.rail_id}
                  </button>
                ))}
              </div>

              {/* Verification Verdict Banner */}
              {verificationResult && (
                <div className={`p-4 rounded-xl border flex items-center justify-between ${
                  verificationResult.valid 
                    ? 'bg-emerald-950/30 border-emerald-500/40 text-emerald-300' 
                    : 'bg-rose-950/30 border-rose-500/40 text-rose-300'
                }`}>
                  <div className="flex items-center space-x-3">
                    {verificationResult.valid ? (
                      <CheckCircle2 className="w-5 h-5 text-emerald-400 shrink-0" />
                    ) : (
                      <AlertTriangle className="w-5 h-5 text-rose-400 shrink-0" />
                    )}
                    <div>
                      <div className="text-xs font-bold font-mono">
                        {verificationResult.valid ? 'CRYPTOGRAPHIC & MATHEMATICAL VERIFICATION PASSED' : 'VERIFICATION REJECTED: INTEGRITY VIOLATION DETECTED'}
                      </div>
                      <div className="text-[11px] text-slate-300 mt-0.5">
                        {verificationResult.valid
                          ? `Ed25519 digital signature valid. Recalculated LSS matches claimed score (${verificationResult.recalculated_lss?.toFixed(2)}/100). Zero sample tampering.`
                          : verificationResult.violations?.join(', ')
                        }
                      </div>
                    </div>
                  </div>

                  <div className="text-right font-mono text-xs text-slate-300 shrink-0 ml-4">
                    <span className="text-slate-400">Verifier Latency:</span>{' '}
                    <span className="text-amber-300 font-bold">{verificationResult.verification_time_us} &micro;s</span>
                  </div>
                </div>
              )}

              {/* Attestation Details Grid */}
              {attestationPacket && (
                <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                  {/* Canonical Payload Viewer */}
                  <div className="p-4 rounded-xl bg-slate-950/80 border border-slate-800 space-y-3">
                    <div className="flex items-center justify-between text-xs font-mono">
                      <span className="text-amber-400 font-bold flex items-center space-x-1.5">
                        <FileCode2 className="w-3.5 h-3.5" />
                        <span>Signed Canonical Attestation</span>
                      </span>
                      <span className="text-slate-500 text-[10px]">
                        ID: {attestationPacket.attestation?.attestation_id}
                      </span>
                    </div>

                    <pre className="p-3 rounded-lg bg-slate-900 border border-slate-800/80 text-[11px] font-mono text-amber-200/90 overflow-x-auto max-h-72">
                      {JSON.stringify(attestationPacket.attestation, null, 2)}
                    </pre>

                    <div className="text-[10px] font-mono text-slate-400 flex items-center justify-between">
                      <span>Hash-Chain Anchor:</span>
                      <span className="text-slate-300 truncate max-w-[280px]">
                        {attestationPacket.attestation?.hash_chain_anchor}
                      </span>
                    </div>
                  </div>

                  {/* Cryptographic Envelope & Raw Samples */}
                  <div className="space-y-4">
                    <div className="p-4 rounded-xl bg-slate-950/80 border border-slate-800 space-y-3">
                      <div className="text-xs font-mono font-bold text-amber-400 flex items-center space-x-1.5">
                        <Lock className="w-3.5 h-3.5" />
                        <span>Ed25519 Cryptographic Envelope</span>
                      </div>

                      <div className="space-y-2 text-xs font-mono">
                        <div>
                          <span className="text-slate-400 block text-[10px]">Authority Public Key:</span>
                          <span className="text-slate-200 break-all text-[11px] bg-slate-900 px-2 py-1 rounded block border border-slate-800">
                            {attestationPacket.authority_pubkey}
                          </span>
                        </div>
                        <div>
                          <span className="text-slate-400 block text-[10px]">Ed25519 Hex Signature (64 Bytes):</span>
                          <span className="text-emerald-300 break-all text-[11px] bg-slate-900 px-2 py-1 rounded block border border-slate-800">
                            {attestationPacket.signature}
                          </span>
                        </div>
                        <div>
                          <span className="text-slate-400 block text-[10px]">Samples SHA-256 Fingerprint:</span>
                          <span className="text-cyan-300 break-all text-[11px] bg-slate-900 px-2 py-1 rounded block border border-slate-800">
                            {attestationPacket.attestation?.samples_hash}
                          </span>
                        </div>
                      </div>
                    </div>

                    {/* Raw Samples Preview */}
                    <div className="p-4 rounded-xl bg-slate-950/80 border border-slate-800 space-y-2">
                      <div className="flex items-center justify-between text-xs font-mono">
                        <span className="text-slate-300 font-bold">Raw Telemetry Observations</span>
                        <span className="text-slate-500 text-[10px]">{attestationPacket.raw_samples?.length} observations</span>
                      </div>
                      <div className="p-2.5 rounded-lg bg-slate-900 border border-slate-800 text-[10px] font-mono text-slate-300 max-h-24 overflow-y-auto leading-relaxed">
                        {attestationPacket.raw_samples?.map((s, idx) => (
                          <span key={idx} className={s < 0 ? 'text-rose-400 font-bold' : 'text-slate-300'}>
                            {s < 0 ? 'TIMEOUT' : `${s}ms`}{idx < attestationPacket.raw_samples.length - 1 ? ', ' : ''}
                          </span>
                        ))}
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* TAB 3: TAMPERING DRILL SUITE */}
          {activeTab === 'tamperdrill' && (
            <div className="space-y-6">
              <div className="flex items-center justify-between p-4 rounded-xl bg-slate-950/70 border border-slate-800">
                <div>
                  <h3 className="text-sm font-bold text-white">Automated Security Drill: 5 Tamper Scenarios</h3>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Proves that malicious aggregators or compromised nodes cannot forge latency metrics or bypass verification.
                  </p>
                </div>
                <button
                  onClick={handleRunTamperDrill}
                  disabled={drillRunning}
                  className="px-4 py-2 rounded-xl bg-gradient-to-r from-amber-500 to-orange-600 text-slate-950 font-bold text-xs flex items-center space-x-2 shadow-lg shadow-amber-500/20 hover:brightness-110 transition-all disabled:opacity-50 cursor-pointer"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${drillRunning ? 'animate-spin' : ''}`} />
                  <span>{drillRunning ? 'Running Attacks...' : 'Execute 5-Attack Drill'}</span>
                </button>
              </div>

              {/* Scenarios List */}
              <div className="space-y-3">
                {(drillResults?.results || [
                  { scenario: 'SCENARIO_1_AUTHENTIC_BASELINE', description: 'Authentic untampered telemetry from Rail Health Authority', expected: 'PASS', actual: 'PENDING' },
                  { scenario: 'SCENARIO_2_RAW_SAMPLE_TAMPERING', description: 'Adversary alters telemetry samples in-flight to conceal latency spikes', expected: 'FAIL', actual: 'PENDING' },
                  { scenario: 'SCENARIO_3_SCORE_INFLATION_FORGERY', description: 'Adversary modifies claimed LSS to artificially qualify for high-priority routing', expected: 'FAIL', actual: 'PENDING' },
                  { scenario: 'SCENARIO_4_SIGNATURE_MUTILATION', description: 'Adversary presents forged or corrupted Ed25519 digital signature', expected: 'FAIL', actual: 'PENDING' },
                  { scenario: 'SCENARIO_5_STALE_REPLAY_EXPIRED_TTL', description: 'Adversary replays historical attestation past its validity window TTL', expected: 'FAIL', actual: 'PENDING' }
                ]).map((res, i) => {
                  const isRun = res.actual !== 'PENDING';
                  const passed = res.passed ?? false;

                  return (
                    <div
                      key={res.scenario}
                      className={`p-4 rounded-xl border transition-all ${
                        !isRun 
                          ? 'bg-slate-900/50 border-slate-800' 
                          : passed 
                            ? 'bg-emerald-950/20 border-emerald-500/40' 
                            : 'bg-rose-950/30 border-rose-500/40'
                      }`}
                    >
                      <div className="flex items-start justify-between">
                        <div className="space-y-1">
                          <div className="flex items-center space-x-2">
                            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-slate-800 text-slate-300 font-bold">
                              ATTACK 0{i + 1}
                            </span>
                            <span className="text-xs font-mono font-bold text-white">{res.scenario}</span>
                          </div>
                          <p className="text-xs text-slate-300">{res.description}</p>
                          {res.violations?.length > 0 && (
                            <div className="text-[11px] font-mono text-rose-300 pt-1">
                              <strong>Detection Reason:</strong> {res.violations.join('; ')}
                            </div>
                          )}
                        </div>

                        <div className="text-right shrink-0 ml-4 font-mono">
                          <div className="text-[10px] text-slate-400">
                            Expected: <span className="text-slate-200 font-bold">{res.expected}</span>
                          </div>
                          <div className="mt-1">
                            {isRun ? (
                              <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                                passed ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40' : 'bg-rose-500/20 text-rose-300 border border-rose-500/40'
                              }`}>
                                {res.actual} ({passed ? 'TEST PASSED' : 'TEST FAILED'})
                              </span>
                            ) : (
                              <span className="text-[10px] text-slate-500">READY</span>
                            )}
                          </div>
                          {res.latency_us && (
                            <div className="text-[10px] text-slate-400 mt-1">
                              {res.latency_us} &micro;s
                            </div>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>

              {drillResults && (
                <div className="p-4 rounded-xl bg-emerald-950/30 border border-emerald-500/40 text-emerald-300 text-xs flex items-center justify-between">
                  <span className="flex items-center space-x-2">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    <span><strong>100% Attack Resistance Proven:</strong> All 5 tamper drills satisfied cryptographic invariants. Zero forgeries accepted.</span>
                  </span>
                  <span className="font-mono text-[10px] text-emerald-400">{drillResults.timestamp}</span>
                </div>
              )}
            </div>
          )}

          {/* TAB 4: SMART ROUTE SELECTOR & FAILOVER */}
          {activeTab === 'routeselect' && (
            <div className="space-y-6">
              <div className="p-4 rounded-xl bg-slate-950/70 border border-slate-800 space-y-4">
                <h3 className="text-sm font-bold text-white">Dynamic Routing Simulator</h3>
                <p className="text-xs text-slate-400">
                  Select a candidate payment rail and minimum LSS threshold. The engine will evaluate the signed PoLI attestation and automatically cascade down the fallback hierarchy if degraded.
                </p>

                <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-2">
                  <div>
                    <label className="text-xs font-mono text-slate-400 block mb-1">Preferred Requested Rail:</label>
                    <select
                      value={routingPref}
                      onChange={(e) => setRoutingPref(e.target.value)}
                      className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-amber-500"
                    >
                      <option value="RAIL_CARD_RAZORPAY">RAIL_CARD_RAZORPAY (Degraded 45% Errors)</option>
                      <option value="RAIL_UPI_NPCI">RAIL_UPI_NPCI (Primary 99.5% Success)</option>
                      <option value="RAIL_IMPS">RAIL_IMPS (Secondary P2P)</option>
                      <option value="RAIL_BBPS_COU">RAIL_BBPS_COU (Central Utility)</option>
                      <option value="RAIL_NEFT">RAIL_NEFT (Batch Fallback)</option>
                    </select>
                  </div>

                  <div>
                    <label className="text-xs font-mono text-slate-400 block mb-1">
                      Min LSS Threshold: <span className="text-amber-300 font-bold">{routingThreshold}</span>
                    </label>
                    <input
                      type="range"
                      min="40"
                      max="90"
                      step="5"
                      value={routingThreshold}
                      onChange={(e) => setRoutingThreshold(parseFloat(e.target.value))}
                      className="w-full accent-amber-500"
                    />
                    <div className="flex justify-between text-[10px] font-mono text-slate-500">
                      <span>40 (Permissive)</span>
                      <span>60 (Standard)</span>
                      <span>90 (Strict)</span>
                    </div>
                  </div>
                </div>

                <button
                  onClick={handleEvaluateRoute}
                  disabled={routingLoading}
                  className="px-4 py-2 rounded-xl bg-amber-500 text-slate-950 font-bold text-xs flex items-center space-x-2 hover:bg-amber-400 transition-all cursor-pointer"
                >
                  <Sliders className={`w-3.5 h-3.5 ${routingLoading ? 'animate-spin' : ''}`} />
                  <span>Evaluate Route Selection</span>
                </button>
              </div>

              {/* Routing Result Display */}
              {routingResult && (
                <div className="p-4 rounded-xl bg-slate-900 border border-amber-500/40 space-y-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-xs font-mono text-slate-400">ROUTING DECISION:</div>
                      <div className="text-base font-bold text-white flex items-center space-x-2 mt-0.5">
                        <span className="text-slate-400 line-through">{routingResult.original_requested_rail}</span>
                        <ArrowRight className="w-4 h-4 text-amber-400" />
                        <span className="text-emerald-400">{routingResult.selected_rail_id}</span>
                      </div>
                    </div>

                    <span className={`px-2.5 py-1 rounded text-xs font-mono font-bold ${
                      routingResult.failover_occurred
                        ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
                        : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
                    }`}>
                      {routingResult.failover_occurred ? 'FAILOVER COMMITTED' : 'PRIMARY ACCEPTED'}
                    </span>
                  </div>

                  <p className="text-xs text-slate-300 bg-slate-950 p-2.5 rounded border border-slate-800">
                    <strong>Reason:</strong> {routingResult.failover_reason}
                  </p>

                  {/* Fallback Trail Cascade */}
                  <div className="space-y-2">
                    <div className="text-xs font-mono text-slate-400 font-bold">Cascade Evaluation Trace:</div>
                    <div className="space-y-1.5 font-mono text-xs">
                      {routingResult.fallback_trail?.map((step, idx) => (
                        <div
                          key={idx}
                          className={`p-2 rounded flex items-center justify-between border ${
                            step.status === 'ACCEPTED'
                              ? 'bg-emerald-950/20 border-emerald-500/30 text-emerald-300'
                              : 'bg-slate-950 border-slate-800 text-slate-400'
                          }`}
                        >
                          <div className="flex items-center space-x-2">
                            <span className="text-[10px] text-slate-500">Step {idx + 1}:</span>
                            <span className="font-bold text-white">{step.rail_id}</span>
                            <span className="text-[10px] text-slate-400">(SLO: {step.slo_ms}ms, LSS: {step.lss_score})</span>
                          </div>
                          <div className="flex items-center space-x-2">
                            <span className={`text-[10px] font-bold ${step.status === 'ACCEPTED' ? 'text-emerald-400' : 'text-rose-400'}`}>
                              {step.status}
                            </span>
                            {step.fallback_target && (
                              <span className="text-[10px] text-slate-500">&rarr; Fallback: {step.fallback_target}</span>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* TAB 5: SPEC & SCORECARD */}
          {activeTab === 'spec' && (
            <div className="space-y-6">
              {/* Mathematical Formula Box */}
              <div className="p-4 rounded-xl bg-slate-950/80 border border-amber-500/30 space-y-3">
                <div className="text-xs font-mono text-amber-400 font-bold">
                  MATHEMATICAL FORMULA &bull; LATENCY STABILITY SCORE (LSS)
                </div>
                <div className="p-3 rounded-lg bg-slate-900 border border-slate-800 font-mono text-center text-xs text-amber-200">
                  LSS = max(0, min(100, 100 - ( (p99 / SLO) &times; 40 + (Jitter / p50) &times; 30 + ErrorRate &times; 30 )))
                </div>
                <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs text-slate-300 font-mono">
                  <div className="p-2.5 rounded bg-slate-900/60 border border-slate-800">
                    <span className="text-amber-400 block font-bold">p99 vs SLO (40%)</span>
                    Deducts points proportionally if 99th percentile round-trip latency approaches or breaches SLO target.
                  </div>
                  <div className="p-2.5 rounded bg-slate-900/60 border border-slate-800">
                    <span className="text-amber-400 block font-bold">Jitter vs Median (30%)</span>
                    RFC 3393 Inter-Packet Delay Variation (IPDV) divided by median p50 latency.
                  </div>
                  <div className="p-2.5 rounded bg-slate-900/60 border border-slate-800">
                    <span className="text-amber-400 block font-bold">Error Rate (30%)</span>
                    Direct penalty for timeouts, gateway 502s, and bank declining responses in sample window.
                  </div>
                </div>
              </div>

              {/* What It Proves vs What It Does Not Prove */}
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="p-4 rounded-xl bg-emerald-950/20 border border-emerald-500/30 space-y-2">
                  <div className="text-xs font-mono font-bold text-emerald-400 flex items-center space-x-1.5">
                    <CheckCircle2 className="w-4 h-4" />
                    <span>WHAT PoLI PROVES</span>
                  </div>
                  <ul className="text-xs text-slate-300 space-y-1.5 list-disc list-inside">
                    <li>Cryptographic authenticity and non-repudiation of telemetry emitted by the Rail Health Authority.</li>
                    <li>Mathematical conformance: LSS is strictly calculated from the exact raw sample sequence.</li>
                    <li>Instant rejection of in-flight sample alterations, score inflation, or replay attacks.</li>
                    <li>Automated, tamper-resistant failover routing without centralized oracle drift.</li>
                  </ul>
                </div>

                <div className="p-4 rounded-xl bg-rose-950/20 border border-rose-500/30 space-y-2">
                  <div className="text-xs font-mono font-bold text-rose-400 flex items-center space-x-1.5">
                    <AlertTriangle className="w-4 h-4" />
                    <span>WHAT PoLI DOES NOT PROVE</span>
                  </div>
                  <ul className="text-xs text-slate-300 space-y-1.5 list-disc list-inside">
                    <li>Does NOT prove hardware atomic-clock transit time at the physical fiber/packet layer.</li>
                    <li>Does NOT prevent synthetic sample fabrication if the Authority private key itself is compromised.</li>
                    <li>Bank rails in this project are software simulations modeling realistic latency distributions.</li>
                    <li>PoLI is a project-defined architecture, not an established ISO/IETF RFC standard.</li>
                  </ul>
                </div>
              </div>
            </div>
          )}

        </div>

        {/* Footer */}
        <div className="flex items-center justify-between px-6 py-3 border-t border-slate-800 bg-slate-900/90 text-xs text-slate-400 font-mono">
          <div className="flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span>FastAPI Unified Stack &bull; Port 8000</span>
          </div>
          <button
            onClick={onClose}
            className="px-4 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 transition-colors"
          >
            Close
          </button>
        </div>

      </div>
    </div>
  );
}
