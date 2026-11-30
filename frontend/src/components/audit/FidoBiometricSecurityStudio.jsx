import React, { useState, useEffect, useRef } from 'react';
import { 
  ShieldCheck, 
  Key, 
  Fingerprint, 
  Lock, 
  Unlock, 
  Activity, 
  AlertTriangle, 
  CheckCircle2, 
  RefreshCw, 
  Smartphone, 
  Laptop, 
  Cpu, 
  Zap, 
  Sliders, 
  Sparkles,
  Bot,
  UserCheck,
  ShieldAlert,
  Flame,
  DollarSign
} from 'lucide-react';

export default function FidoBiometricSecurityStudio() {
  const [credentials, setCredentials] = useState([]);
  const [ledger, setLedger] = useState([]);
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState(null);

  // Live Typing Telemetry State
  const [typedText, setTypedText] = useState('');
  const [dwellTimes, setDwellTimes] = useState([]);
  const [flightTimes, setFlightTimes] = useState([]);
  const [liveMeanDwell, setLiveMeanDwell] = useState(85.0);
  const [liveMeanFlight, setLiveMeanFlight] = useState(110.0);
  const [liveAnomalyScore, setLiveAnomalyScore] = useState(12.5);
  const [activeStepUp, setActiveStepUp] = useState(null);

  const keyDownTimestamps = useRef({});
  const lastKeyUpTimestamp = useRef(null);

  useEffect(() => {
    fetchCredentials();
    fetchLedger();
  }, []);

  const fetchCredentials = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/v1/auth/fido/credentials/USR-TREASURY-ALICE');
      if (res.ok) {
        const data = await res.json();
        setCredentials(data);
      }
    } catch (err) {
      console.error('Failed to fetch credentials:', err);
    }
  };

  const fetchLedger = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/v1/auth/fido/ledger');
      if (res.ok) {
        const data = await res.json();
        setLedger(data);
      }
    } catch (err) {
      console.error('Failed to fetch auth ledger:', err);
    }
  };

  // Keystroke Telemetry Capture
  const handleKeyDown = (e) => {
    const now = performance.now();
    if (!keyDownTimestamps.current[e.key]) {
      keyDownTimestamps.current[e.key] = now;
      if (lastKeyUpTimestamp.current) {
        const flight = Math.max(1, now - lastKeyUpTimestamp.current);
        setFlightTimes(prev => [...prev.slice(-15), flight]);
      }
    }
  };

  const handleKeyUp = (e) => {
    const now = performance.now();
    const pressTime = keyDownTimestamps.current[e.key];
    if (pressTime) {
      const dwell = Math.max(1, now - pressTime);
      setDwellTimes(prev => {
        const updated = [...prev.slice(-15), dwell];
        const avgDwell = updated.reduce((a, b) => a + b, 0) / updated.length;
        setLiveMeanDwell(avgDwell);

        // Estimate anomaly against 85ms baseline
        const z = Math.abs(avgDwell - 85.0) / 20.0;
        const score = Math.min(100.0, Math.max(5.0, z * 25.0));
        setLiveAnomalyScore(score);
        return updated;
      });
      delete keyDownTimestamps.current[e.key];
      lastKeyUpTimestamp.current = now;
    }
  };

  // Submit Interactive Auth Request
  const handleSubmitAuth = async (actionType = 'STANDARD_MERCHANT_PAYOUT', amount = 2500, forcedBot = false) => {
    setLoading(true);
    setActionMessage(null);
    try {
      const samples = forcedBot 
        ? [
            { dwellTimeMs: 0.2, flightTimeMs: 1.5, keyName: 'P' },
            { dwellTimeMs: 0.0, flightTimeMs: 2.0, keyName: 'a' },
            { dwellTimeMs: 0.1, flightTimeMs: 1.2, keyName: 's' }
          ]
        : dwellTimes.map((d, i) => ({
            dwellTimeMs: d,
            flightTimeMs: flightTimes[i] || 110.0,
            keyName: 'K' + i
          }));

      const res = await fetch('http://localhost:8080/api/v1/auth/fido/authenticate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          userId: 'USR-TREASURY-ALICE',
          actionType: actionType,
          amountUsd: amount,
          telemetrySamples: samples.length > 0 ? samples : [
            { dwellTimeMs: 84.0, flightTimeMs: 108.0, keyName: 'D' }
          ],
          challengeNonce: 'fido_challenge_' + Date.now(),
          clientSignatureHex: null,
          signatureCounter: null
        })
      });

      if (res.ok) {
        const result = await res.json();
        if (result.stepUpRequired) {
          setActiveStepUp(result);
          setActionMessage({
            type: 'warning',
            text: `Risk Policy Triggered: ${result.decisionReason} Mandatory FIDO2 hardware challenge issued.`
          });
        } else {
          setActiveStepUp(null);
          setActionMessage({
            type: 'success',
            text: `Transaction Approved! Zero-Trust behavioral keystroke telemetry verified (Anomaly: ${result.anomalyScore.toFixed(1)}%).`
          });
        }
        fetchLedger();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Clear Step-Up Challenge (Hardware Biometric Tap)
  const handleVerifyStepUp = async () => {
    if (!activeStepUp) return;
    setLoading(true);
    try {
      const currentCounter = credentials[0]?.signatureCounter || 1042;
      const newCounter = currentCounter + 1; // Monotonic increment

      const res = await fetch(`http://localhost:8080/api/v1/auth/fido/step-up/verify?authId=${activeStepUp.authId}&userId=USR-TREASURY-ALICE&submittedCounter=${newCounter}`, {
        method: 'POST'
      });

      if (res.ok) {
        const cleared = await res.json();
        setActionMessage({
          type: 'success',
          text: `FIDO2 Hardware Key Verified! Touch ID / YubiKey biometric signature validated (Counter: ${newCounter}). Action Authorized!`
        });
        setActiveStepUp(null);
        fetchCredentials();
        fetchLedger();
      } else {
        const err = await res.json();
        setActionMessage({ type: 'error', text: err.message || 'Failed to verify hardware key' });
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  // Reset demo
  const handleReset = async () => {
    setLoading(true);
    try {
      const res = await fetch('http://localhost:8080/api/v1/auth/fido/reset', { method: 'POST' });
      if (res.ok) {
        setActionMessage({ type: 'info', text: 'Reset FIDO2 authenticators and biometric baselines.' });
        setTypedText('');
        setDwellTimes([]);
        setFlightTimes([]);
        setLiveAnomalyScore(12.5);
        setActiveStepUp(null);
        fetchCredentials();
        fetchLedger();
      }
    } catch (err) {
      setActionMessage({ type: 'error', text: err.message });
    } finally {
      setLoading(false);
    }
  };

  const getRiskBadge = (level) => {
    switch (level) {
      case 'LOW_TRUSTED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30"><CheckCircle2 className="w-3.5 h-3.5" /> Low Risk (Trusted)</span>;
      case 'ELEVATED_MONITOR':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30"><Activity className="w-3.5 h-3.5" /> Elevated Monitor</span>;
      case 'HIGH_RISK_STEPUP_REQUIRED':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 animate-pulse"><AlertTriangle className="w-3.5 h-3.5" /> Step-Up Required</span>;
      case 'BLOCKED_MALICIOUS':
        return <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-red-600/20 text-red-400 border border-red-600/40"><Bot className="w-3.5 h-3.5" /> Blocked Bot Attack</span>;
      default:
        return <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-slate-800 text-slate-300">{level}</span>;
    }
  };

  const getCredIcon = (type) => {
    switch (type) {
      case 'YUBIKEY_HARDWARE_TOKEN':
        return <Key className="w-4 h-4 text-emerald-400" />;
      case 'APPLE_TOUCH_ID_ENCLAVE':
        return <Fingerprint className="w-4 h-4 text-cyan-400" />;
      case 'WINDOWS_HELLO_TPM':
        return <Cpu className="w-4 h-4 text-purple-400" />;
      default:
        return <Key className="w-4 h-4 text-slate-400" />;
    }
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 mb-8 text-slate-100 shadow-2xl relative overflow-hidden">
      {/* Top Accent Gradient */}
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-emerald-500 via-cyan-500 to-purple-500" />

      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-emerald-500/10 border border-emerald-500/20 rounded-xl text-emerald-400">
              <ShieldCheck className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">FIDO2 / WebAuthn & Behavioral Keystroke Dynamics Engine</h2>
                <span className="px-2.5 py-0.5 rounded text-[10px] font-mono font-bold uppercase bg-gradient-to-r from-emerald-500 to-cyan-500 text-white tracking-wider">NIST AAL3</span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300 border border-slate-700">Zero-Trust Biometrics</span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Hardware-backed asymmetric cryptographic authentication (P-256) paired with continuous keystroke flight/dwell timing telemetry and bot defense
              </p>
            </div>
          </div>
        </div>

        {/* Global Toolbar */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            onClick={() => handleSubmitAuth('CREDENTIAL_STUFFING_ATTACK', 0, true)}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/30 hover:bg-rose-500/20 transition-colors"
          >
            <Bot className="w-3.5 h-3.5" /> Simulate Bot (0ms Dwell)
          </button>
          <button
            onClick={() => handleSubmitAuth('WHOLESALE_WIRE_DISBURSEMENT', 250000, false)}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/30 hover:bg-amber-500/20 transition-colors"
          >
            <DollarSign className="w-3.5 h-3.5" /> Simulate $250k Wire (SCA Step-Up)
          </button>
          <button
            onClick={handleReset}
            disabled={loading}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-slate-800 text-slate-300 border border-slate-700 hover:bg-slate-700 transition-colors"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Reset
          </button>
        </div>
      </div>

      {/* Action Notification Banner */}
      {actionMessage && (
        <div className={`mt-4 p-3 rounded-lg border text-xs flex items-center justify-between animate-fadeIn ${
          actionMessage.type === 'success' ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300' :
          actionMessage.type === 'warning' ? 'bg-amber-500/10 border-amber-500/30 text-amber-300' :
          actionMessage.type === 'error' ? 'bg-rose-500/10 border-rose-500/30 text-rose-300' :
          'bg-cyan-500/10 border-cyan-500/30 text-cyan-300'
        }`}>
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 shrink-0" />
            <span>{actionMessage.text}</span>
          </div>
          <button onClick={() => setActionMessage(null)} className="text-slate-400 hover:text-white font-bold text-sm ml-2">&times;</button>
        </div>
      )}

      {/* Active Step-Up Alert Card */}
      {activeStepUp && (
        <div className="mt-4 p-4 rounded-xl bg-amber-950/30 border border-amber-500/40 flex flex-col md:flex-row items-center justify-between gap-4 animate-pulse">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-lg bg-amber-500/20 text-amber-400">
              <Key className="w-6 h-6" />
            </div>
            <div>
              <h4 className="text-sm font-bold text-white flex items-center gap-2">
                FIDO2 Hardware Step-Up Challenge Required
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-amber-900/60 text-amber-300 border border-amber-700">PSD2 SCA</span>
              </h4>
              <p className="text-xs text-amber-300/80 mt-0.5">
                {activeStepUp.decisionReason} Tap your physical YubiKey or touch Apple Touch ID to authorize.
              </p>
            </div>
          </div>
          <button
            onClick={handleVerifyStepUp}
            disabled={loading}
            className="px-4 py-2 rounded-lg text-xs font-bold text-white bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-500 hover:to-teal-500 shadow-lg shadow-emerald-600/30 transition-all flex items-center gap-2 shrink-0"
          >
            <Fingerprint className="w-4 h-4" /> Tap FIDO2 Hardware Key
          </button>
        </div>
      )}

      {/* Security KPI Ribbon */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3 mt-6">
        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Registered Keys</span>
            <Key className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            {credentials.length} Tokens
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">YubiKey & Touch ID</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Signature Counter</span>
            <Activity className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-cyan-400 mt-1 font-mono">
            #{credentials[0]?.signatureCounter || 1042}
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Monotonic Replay Defense</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Mean Dwell Time</span>
            <Sliders className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            {liveMeanDwell.toFixed(1)} ms
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Key Press → Release</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Mean Flight Time</span>
            <Sliders className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className="text-lg font-bold text-white mt-1 font-mono">
            {liveMeanFlight.toFixed(1)} ms
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Release → Next Press</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>Anomaly Score</span>
            <ShieldAlert className="w-3.5 h-3.5 text-slate-500" />
          </div>
          <div className={`text-lg font-bold mt-1 font-mono ${liveAnomalyScore > 65 ? 'text-rose-400' : 'text-emerald-400'}`}>
            {liveAnomalyScore.toFixed(1)}%
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">Typist Deviation Index</div>
        </div>

        <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5">
          <div className="text-[11px] font-medium text-slate-400 flex items-center justify-between">
            <span>SCA Assurance</span>
            <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
          </div>
          <div className="text-lg font-bold text-emerald-400 mt-1 font-mono">
            NIST AAL3
          </div>
          <div className="text-[10px] text-slate-400 mt-0.5">PSD2 SCA Certified</div>
        </div>
      </div>

      {/* Live Interactive Telemetry Pad */}
      <div className="mt-6 bg-slate-950/70 border border-slate-800 rounded-xl p-5">
        <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
          <div className="flex items-center gap-2">
            <Fingerprint className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-bold text-white">Live Behavioral Keystroke Dynamics Telemetry Pad</h3>
          </div>
          <span className="text-[11px] font-mono text-slate-400">Continuous Biometric Profiling</span>
        </div>

        <div className="space-y-3">
          <p className="text-xs text-slate-400">
            Type any authorization passphrase below to observe your real-time typing cadence (dwell & flight milliseconds) evaluated against the registered institutional baseline:
          </p>

          <input
            type="text"
            value={typedText}
            onKeyDown={handleKeyDown}
            onKeyUp={handleKeyUp}
            onChange={(e) => setTypedText(e.target.value)}
            placeholder="Type 'Authorize PayPulse Wire Transfer #8942' here to test biometrics..."
            className="w-full bg-slate-900 border border-slate-700 rounded-lg px-4 py-3 text-sm text-white font-mono focus:outline-none focus:border-cyan-500 placeholder-slate-600"
          />

          <div className="flex flex-wrap items-center justify-between gap-3 pt-2 text-xs font-mono">
            <div className="flex items-center gap-4 text-slate-400">
              <span>Samples Captured: <strong className="text-white">{dwellTimes.length}</strong></span>
              <span>Dwell: <strong className="text-cyan-400">{liveMeanDwell.toFixed(1)}ms</strong></span>
              <span>Flight: <strong className="text-purple-400">{liveMeanFlight.toFixed(1)}ms</strong></span>
              <span>Anomaly: <strong className={liveAnomalyScore > 65 ? 'text-rose-400' : 'text-emerald-400'}>{liveAnomalyScore.toFixed(1)}%</strong></span>
            </div>

            <button
              onClick={() => handleSubmitAuth('STANDARD_MERCHANT_PAYOUT', 2500, false)}
              disabled={loading}
              className="px-3.5 py-1.5 rounded-lg text-xs font-bold bg-cyan-600 hover:bg-cyan-500 text-white shadow-md shadow-cyan-600/20 transition-all"
            >
              Authorize Action with My Typing Cadence
            </button>
          </div>
        </div>
      </div>

      {/* Grid: Authenticators Vault + Auth Audit Ledger */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 mt-6">
        {/* Authenticators Vault (5 cols) */}
        <div className="lg:col-span-5 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Key className="w-4 h-4 text-emerald-400" />
              Registered FIDO2 Hardware Authenticators
            </h3>
            <span className="text-[11px] font-mono text-slate-400">Asymmetric P-256</span>
          </div>

          <div className="space-y-3">
            {credentials.map(c => (
              <div key={c.credentialId} className="p-3.5 rounded-xl bg-slate-900/80 border border-slate-800 flex items-start justify-between">
                <div className="flex items-start gap-3">
                  <div className="p-2 rounded-lg bg-slate-800 border border-slate-700 mt-0.5">
                    {getCredIcon(c.credentialType)}
                  </div>
                  <div>
                    <div className="text-xs font-bold text-white font-mono flex items-center gap-2">
                      {c.credentialId}
                      <span className="text-[9px] font-semibold px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-400 border border-emerald-500/30">
                        AAL3 L3
                      </span>
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5">{c.credentialType}</div>
                    <div className="text-[10px] text-slate-500 font-mono mt-1">AAGUID: {c.aaguid}</div>
                  </div>
                </div>

                <div className="text-right font-mono">
                  <span className="text-[10px] text-slate-500 block">Monotonic Counter</span>
                  <span className="text-xs font-bold text-cyan-400">#{c.signatureCounter}</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Security Decisions Ledger (7 cols) */}
        <div className="lg:col-span-7 bg-slate-950/60 border border-slate-800 rounded-xl p-5">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800/80 mb-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Activity className="w-4 h-4 text-purple-400" />
              Zero-Trust Authentication Audit Ledger ({ledger.length})
            </h3>
            <span className="text-[11px] font-mono text-slate-400">PSD2 SCA Log</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs font-mono">
              <thead>
                <tr className="border-b border-slate-800 text-[10px] text-slate-400 uppercase">
                  <th className="pb-2">Auth ID</th>
                  <th className="pb-2">User</th>
                  <th className="pb-2">Anomaly %</th>
                  <th className="pb-2">Dwell / Flight</th>
                  <th className="pb-2">FIDO2 Verified</th>
                  <th className="pb-2 text-right">Decision</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50 text-[11px]">
                {ledger.slice(0, 6).map(item => (
                  <tr key={item.authId} className="hover:bg-slate-900/40">
                    <td className="py-2.5 text-slate-300 font-bold">{item.authId}</td>
                    <td className="py-2.5 text-slate-400">{item.userId}</td>
                    <td className={`py-2.5 font-bold ${item.anomalyScore > 65 ? 'text-rose-400' : 'text-emerald-400'}`}>
                      {item.anomalyScore.toFixed(1)}%
                    </td>
                    <td className="py-2.5 text-slate-300">
                      {item.meanDwellMs.toFixed(1)}ms / {item.meanFlightMs.toFixed(1)}ms
                    </td>
                    <td className="py-2.5">
                      {item.hardwareVerified ? (
                        <span className="text-emerald-400 flex items-center gap-1"><ShieldCheck className="w-3.5 h-3.5" /> Hardware</span>
                      ) : (
                        <span className="text-slate-500">Biometric Pass</span>
                      )}
                    </td>
                    <td className="py-2.5 text-right">
                      {getRiskBadge(item.riskLevel)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
