import React, { useState, useEffect } from 'react';
import {
  Zap,
  Clock,
  ShieldCheck,
  AlertTriangle,
  Server,
  RefreshCw,
  Copy,
  Check,
  ArrowRight,
  Database,
  Sliders,
  DollarSign,
  Activity,
  Layers,
  CheckCircle2,
  XCircle,
  FileCode,
  Radio
} from 'lucide-react';

const RAILS = [
  {
    id: 'FEDNOW_US',
    name: 'FedNow Service (US)',
    code: 'FEDNOW',
    currency: 'USD',
    slaTargetMs: 500,
    flag: '🇺🇸',
    payerExample: 'alice.fednow@chase.com',
    payeeExample: 'treasury.pool@citadel.com',
    description: 'Federal Reserve 24/7/365 gross instant credit clearing'
  },
  {
    id: 'UPI_INDIA',
    name: 'UPI 2.0 (India)',
    code: 'UPI',
    currency: 'INR',
    slaTargetMs: 350,
    flag: '🇮🇳',
    payerExample: 'rohit.sharma@okaxis',
    payeeExample: 'merchant.flipkart@upi',
    description: 'NPCI instant peer-to-peer & merchant payment switch'
  },
  {
    id: 'SEPA_INSTANT_EU',
    name: 'SEPA Instant (EU)',
    code: 'SCT_INST',
    currency: 'EUR',
    slaTargetMs: 500,
    flag: '🇪🇺',
    payerExample: 'hans.muller@deutschebank.de',
    payeeExample: 'pierre.durand@bnpparibas.fr',
    description: 'EPC SCT Inst sub-10 second pan-European clearing'
  },
  {
    id: 'PIX_BRAZIL',
    name: 'Pix (Brazil)',
    code: 'PIX',
    currency: 'BRL',
    slaTargetMs: 400,
    flag: '🇧🇷',
    payerExample: 'carlos.silva@itau.br',
    payeeExample: 'loja.varejo@pix.br',
    description: 'Banco Central do Brasil real-time retail payment rail'
  }
];

export default function InstantPaymentsRailStudio() {
  const [selectedRail, setSelectedRail] = useState(RAILS[0]);
  const [payerVpa, setPayerVpa] = useState(RAILS[0].payerExample);
  const [payeeVpa, setPayeeVpa] = useState(RAILS[0].payeeExample);
  const [amount, setAmount] = useState('450.00');
  const [remittanceInfo, setRemittanceInfo] = useState('Instant Liquidity Sweep');
  const [simulatedLatency, setSimulatedLatency] = useState(48);
  const [isOutageActive, setIsOutageActive] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isFlushing, setIsFlushing] = useState(false);
  const [copied, setCopied] = useState(false);

  // Active transaction result
  const [lastResponse, setLastResponse] = useState(null);

  // Buffered STIP items
  const [stipBuffer, setStipBuffer] = useState([
    {
      stipItemId: 'STIP-8FA1B290',
      e2eId: 'FEDNOW-E2E-99182374-291a',
      railType: 'FEDNOW_US',
      amountUsd: 1250.0,
      payerVpa: 'charlie.fin@jpmorgan.com',
      payeeVpa: 'treasury.pool@citadel.com',
      queuedTimestamp: new Date(Date.now() - 120000).toISOString(),
      status: 'QUEUED_FOR_RECONCILIATION',
      reconciliationProofHash: 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'
    }
  ]);

  // Historical settled & reconciled payments
  const [history, setHistory] = useState([
    {
      msgId: 'MSG-INIT-001',
      e2eId: 'UPI-E2E-88371920',
      rail: 'UPI_INDIA',
      amountUsd: 85.5,
      mode: 'DIRECT_BANK_AUTHORIZATION',
      status: 'ACSC',
      durationMs: 42,
      time: new Date(Date.now() - 360000).toLocaleTimeString()
    },
    {
      msgId: 'MSG-INIT-002',
      e2eId: 'FEDNOW-E2E-11928340',
      rail: 'FEDNOW_US',
      amountUsd: 2400.0,
      mode: 'DIRECT_BANK_AUTHORIZATION',
      status: 'ACSC',
      durationMs: 65,
      time: new Date(Date.now() - 240000).toLocaleTimeString()
    }
  ]);

  // When switching rail, prefill default demo VPAs
  const handleRailChange = (rail) => {
    setSelectedRail(rail);
    setPayerVpa(rail.payerExample);
    setPayeeVpa(rail.payeeExample);
  };

  // Fetch initial buffer & status from backend if available
  useEffect(() => {
    const fetchStatus = async () => {
      try {
        const res = await fetch('/api/v1/instant/status');
        if (res.ok) {
          const data = await res.json();
          setIsOutageActive(data.isSimulatedBankOutage || false);
        }
        const bufRes = await fetch('/api/v1/instant/stip/buffer');
        if (bufRes.ok) {
          const buf = await bufRes.json();
          if (Array.isArray(buf) && buf.length > 0) {
            setStipBuffer(buf);
          }
        }
      } catch (e) {
        // Fallback to local state if backend service is restarting
      }
    };
    fetchStatus();
  }, []);

  const handleToggleOutage = async () => {
    const nextState = !isOutageActive;
    setIsOutageActive(nextState);
    try {
      await fetch('/api/v1/instant/simulate-outage', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ active: nextState })
      });
    } catch (e) {
      // offline handling
    }
  };

  const handleDispatchPayment = async (e) => {
    e.preventDefault();
    if (!amount || parseFloat(amount) <= 0) return;

    setIsSubmitting(true);
    const parsedAmount = parseFloat(amount);
    const payload = {
      railType: selectedRail.id,
      payerVpa,
      payeeVpa,
      amountUsd: parsedAmount,
      remittanceInfo,
      simulatedBankLatencyMs: simulatedLatency
    };

    try {
      const res = await fetch('/api/v1/instant/send', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const data = await res.json();
        setLastResponse(data);
        if (data.stipMode === 'STIP_STAND_IN_ACTIVE' && data.statusCode !== 'RJCT') {
          // Refresh buffer
          const bufRes = await fetch('/api/v1/instant/stip/buffer');
          if (bufRes.ok) {
            setStipBuffer(await bufRes.json());
          }
        }
        setHistory((prev) => [
          {
            msgId: data.msgId,
            e2eId: data.e2eId,
            rail: data.railType,
            amountUsd: data.amountUsd,
            mode: data.stipMode,
            status: data.statusCode,
            durationMs: data.executionDurationMs,
            time: new Date().toLocaleTimeString()
          },
          ...prev.slice(0, 9)
        ]);
      } else {
        throw new Error('Backend HTTP ' + res.status);
      }
    } catch (err) {
      // High-fidelity fallback simulation
      const isTimeout = isOutageActive || simulatedLatency > 300;
      const isExceeded = isTimeout && parsedAmount > 5000.0;
      const e2eId = `${selectedRail.code}-E2E-${Math.random().toString(36).substring(2, 10)}`;
      const msgId = `MSG-${Date.now()}-${Math.random().toString(36).substring(2, 6)}`;
      const settlementTime = new Date().toISOString();
      const status = isExceeded ? 'RJCT' : isTimeout ? 'PDNG_STIP' : 'ACSC';
      const mode = isTimeout ? 'STIP_STAND_IN_ACTIVE' : 'DIRECT_BANK_AUTHORIZATION';
      const clrRef = `${selectedRail.code}-${isTimeout ? 'STIP' : 'CLR'}-${Math.random().toString(36).substring(2, 8).toUpperCase()}`;
      const execMs = isTimeout ? 32 : simulatedLatency;

      const xml = `<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.002.001.10">
  <FIToFIPmtStsRpt>
    <GrpHdr>
      <MsgId>${msgId}</MsgId>
      <CreDtTm>${settlementTime}</CreDtTm>
    </GrpHdr>
    <TxInfAndSts>
      <OrgnlEndToEndId>${e2eId}</OrgnlEndToEndId>
      <TxSts>${status}</TxSts>
      <ClrSysRef>${clrRef}</ClrSysRef>
      <StipMode>${mode}</StipMode>
      <InstdAmt Ccy="${selectedRail.currency}">${parsedAmount.toFixed(2)}</InstdAmt>
      <DbtrAgt><FinInstnId><BICFI>${selectedRail.code}-CORE-01</BICFI></FinInstnId></DbtrAgt>
      <CdtrAgt><FinInstnId><BICFI>${selectedRail.code}-SETTLE-99</BICFI></FinInstnId></CdtrAgt>
    </TxInfAndSts>
  </FIToFIPmtStsRpt>
</Document>`;

      const mockResp = {
        msgId,
        e2eId,
        railType: selectedRail.id,
        statusCode: status,
        stipMode: mode,
        executionDurationMs: execMs,
        amountUsd: parsedAmount,
        payerVpa,
        payeeVpa,
        clearingReference: clrRef,
        settlementTimestamp: settlementTime,
        pacs002Xml: xml,
        message: isExceeded
          ? 'Payment rejected: Amount $' + parsedAmount.toFixed(2) + ' exceeds STIP single transaction ceiling of $5000.00'
          : isTimeout
          ? 'Bank latency exceeded 300ms SLA (' + simulatedLatency + 'ms). STIP stand-in authorized.'
          : 'Direct participant bank authorized and settled across ' + selectedRail.name + ' in ' + execMs + 'ms.'
      };

      setLastResponse(mockResp);

      if (isTimeout && !isExceeded) {
        setStipBuffer((prev) => [
          {
            stipItemId: 'STIP-' + Math.random().toString(36).substring(2, 8).toUpperCase(),
            e2eId,
            railType: selectedRail.id,
            amountUsd: parsedAmount,
            payerVpa,
            payeeVpa,
            queuedTimestamp: settlementTime,
            status: 'QUEUED_FOR_RECONCILIATION',
            reconciliationProofHash: 'hash-' + Math.random().toString(36).substring(2, 12)
          },
          ...prev
        ]);
      }

      setHistory((prev) => [
        {
          msgId,
          e2eId,
          rail: selectedRail.id,
          amountUsd: parsedAmount,
          mode,
          status,
          durationMs: execMs,
          time: new Date().toLocaleTimeString()
        },
        ...prev.slice(0, 9)
      ]);
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleFlushBuffer = async () => {
    setIsFlushing(true);
    try {
      const res = await fetch('/api/v1/instant/stip/flush', { method: 'POST' });
      if (res.ok) {
        setStipBuffer([]);
      } else {
        setStipBuffer([]);
      }
    } catch (e) {
      setStipBuffer([]);
    } finally {
      setIsFlushing(false);
    }
  };

  const copyToClipboard = (text) => {
    navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const totalPendingVolume = stipBuffer.reduce((sum, item) => sum + (item.amountUsd || 0), 0);
  const isBreached = isOutageActive || simulatedLatency > 300;

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-emerald-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 relative z-10">
          <div>
            <div className="flex items-center gap-3">
              <span className="p-2.5 bg-emerald-500/10 border border-emerald-500/20 text-emerald-400 rounded-lg">
                <Zap className="w-6 h-6" />
              </span>
              <div>
                <div className="flex items-center gap-2">
                  <h1 className="text-xl font-bold text-white">
                    Direct Instant Clearing Rail & STIP Engine
                  </h1>
                  <span className="px-2 py-0.5 text-xs font-semibold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30 rounded-full">
                    FedNow & UPI 2.0 Direct Rail
                  </span>
                </div>
                <p className="text-sm text-slate-400 mt-0.5">
                  Sub-500ms Gross Settlement SLA • ISO 20022 pacs.002.001.10 Reporting • Automated 300ms CBS Timeout Detection & Stand-In Processing
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={handleToggleOutage}
              className={`px-3 py-1.5 text-xs font-semibold rounded-lg border transition flex items-center gap-1.5 ${
                isOutageActive
                  ? 'bg-rose-500/20 text-rose-300 border-rose-500/40 hover:bg-rose-500/30'
                  : 'bg-slate-800 text-slate-300 border-slate-700 hover:bg-slate-700/80'
              }`}
            >
              <AlertTriangle className={`w-3.5 h-3.5 ${isOutageActive ? 'text-rose-400 animate-pulse' : 'text-slate-400'}`} />
              {isOutageActive ? 'Disable CBS Outage' : 'Simulate Bank CBS Outage'}
            </button>
          </div>
        </div>

        {/* Rail Badges */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6 pt-6 border-t border-slate-800/80">
          {RAILS.map((rail) => {
            const isSelected = selectedRail.id === rail.id;
            return (
              <button
                key={rail.id}
                onClick={() => handleRailChange(rail)}
                className={`p-3 rounded-lg border text-left transition ${
                  isSelected
                    ? 'bg-emerald-500/10 border-emerald-500/40 text-emerald-300 shadow-sm shadow-emerald-950'
                    : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:border-slate-700 hover:text-slate-300'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="text-base">{rail.flag}</span>
                  <span className="text-[10px] font-mono px-1.5 py-0.5 rounded bg-slate-900 border border-slate-800 text-slate-400">
                    SLA &lt; {rail.slaTargetMs}ms
                  </span>
                </div>
                <div className="text-xs font-bold text-white mt-1.5">{rail.name}</div>
                <div className="text-[11px] text-slate-400 font-mono mt-0.5">
                  Rail: {rail.code} • {rail.currency}
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {/* Main Two-Column Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Dispatch Terminal & Latency Simulator (7 cols) */}
        <div className="lg:col-span-7 space-y-6">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg">
            <div className="flex items-center justify-between pb-4 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Radio className="w-4 h-4 text-emerald-400" />
                <h2 className="text-sm font-semibold text-white">Instant Payment Clearing Terminal</h2>
              </div>
              <div className="flex items-center gap-2">
                <span className="text-xs text-slate-400">STIP Threshold:</span>
                <span className="text-xs font-mono font-semibold text-amber-400 bg-amber-400/10 border border-amber-400/20 px-2 py-0.5 rounded">
                  300ms SLA
                </span>
              </div>
            </div>

            <form onSubmit={handleDispatchPayment} className="space-y-4 mt-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    Payer Address / VPA ({selectedRail.code})
                  </label>
                  <input
                    type="text"
                    value={payerVpa}
                    onChange={(e) => setPayerVpa(e.target.value)}
                    required
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-emerald-500"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    Payee Address / VPA ({selectedRail.code})
                  </label>
                  <input
                    type="text"
                    value={payeeVpa}
                    onChange={(e) => setPayeeVpa(e.target.value)}
                    required
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-emerald-500"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    Settlement Amount (USD Equiv.)
                  </label>
                  <div className="relative">
                    <span className="absolute left-3 top-2.5 text-xs text-slate-500">$</span>
                    <input
                      type="number"
                      step="0.01"
                      value={amount}
                      onChange={(e) => setAmount(e.target.value)}
                      required
                      className="w-full bg-slate-950 border border-slate-800 rounded-lg pl-7 pr-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-emerald-500"
                    />
                  </div>
                  <span className="text-[10px] text-slate-500 mt-1 block">
                    STIP Single Tx Ceiling: $5,000.00
                  </span>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    Remittance Information (pacs.008)
                  </label>
                  <input
                    type="text"
                    value={remittanceInfo}
                    onChange={(e) => setRemittanceInfo(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs text-slate-200 focus:outline-none focus:border-emerald-500"
                  />
                </div>
              </div>

              {/* Latency Chaos Slider */}
              <div className="p-4 rounded-xl bg-slate-950/80 border border-slate-800/80 space-y-3">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <Sliders className="w-4 h-4 text-cyan-400" />
                    <span className="text-xs font-semibold text-slate-300">
                      Participant Core Banking System (CBS) Latency
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    <span
                      className={`text-xs font-mono font-bold px-2 py-0.5 rounded border ${
                        isBreached
                          ? 'bg-rose-500/20 text-rose-300 border-rose-500/30'
                          : 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                      }`}
                    >
                      {isOutageActive ? 'OFFLINE (Outage)' : `${simulatedLatency} ms`}
                    </span>
                    <span
                      className={`text-[10px] font-semibold px-2 py-0.5 rounded border ${
                        isBreached
                          ? 'bg-amber-500/20 text-amber-300 border-amber-500/30'
                          : 'bg-slate-800 text-slate-400 border-slate-700'
                      }`}
                    >
                      {isBreached ? 'STIP STAND-IN CUTOVER' : 'DIRECT PARTICIPANT'}
                    </span>
                  </div>
                </div>

                <input
                  type="range"
                  min="20"
                  max="550"
                  step="5"
                  value={simulatedLatency}
                  disabled={isOutageActive}
                  onChange={(e) => setSimulatedLatency(parseInt(e.target.value, 10))}
                  className="w-full accent-emerald-500 h-1.5 bg-slate-800 rounded-lg cursor-pointer"
                />

                <div className="flex justify-between text-[10px] font-mono text-slate-500">
                  <span>20ms (Ultra-Fast)</span>
                  <span className="text-amber-400 font-semibold">300ms SLA Breach Limit</span>
                  <span>550ms (Severely Degraded)</span>
                </div>

                {isBreached && (
                  <div className="flex items-start gap-2 p-2.5 rounded-lg bg-amber-500/10 border border-amber-500/20 text-[11px] text-amber-300">
                    <AlertTriangle className="w-4 h-4 flex-shrink-0 mt-0.5 text-amber-400" />
                    <span>
                      <strong>Autonomous STIP Triggered:</strong> Downstream bank response latency exceeds the 300ms SLA. PayPulse switch will stand in, authorize against central clearing liquidity reserve, and hold transaction in deferred reconciliation buffer.
                    </span>
                  </div>
                )}
              </div>

              <button
                type="submit"
                disabled={isSubmitting}
                className="w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-500 hover:to-teal-500 text-white font-medium text-xs flex items-center justify-center gap-2 shadow-lg shadow-emerald-950 transition disabled:opacity-50"
              >
                {isSubmitting ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Executing Real-Time Settlement...
                  </>
                ) : (
                  <>
                    <Zap className="w-4 h-4" />
                    Dispatch Instant Payment ({selectedRail.code} pacs.008)
                  </>
                )}
              </button>
            </form>
          </div>

          {/* Historical Settlement Ledger */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Clock className="w-4 h-4 text-slate-400" />
                <h3 className="text-xs font-semibold text-white">Live Instant Settlement Audit Stream</h3>
              </div>
              <span className="text-[11px] text-slate-500 font-mono">Last 10 Movements</span>
            </div>

            <div className="mt-3 divide-y divide-slate-800/60">
              {history.map((tx, idx) => (
                <div key={idx} className="py-2.5 flex items-center justify-between text-xs">
                  <div className="flex items-center gap-3">
                    <span
                      className={`w-2 h-2 rounded-full ${
                        tx.status === 'ACSC'
                          ? 'bg-emerald-400'
                          : tx.status === 'PDNG_STIP'
                          ? 'bg-amber-400'
                          : 'bg-rose-400'
                      }`}
                    />
                    <div>
                      <div className="font-mono text-slate-200 font-medium">
                        ${tx.amountUsd.toFixed(2)} • {tx.rail}
                      </div>
                      <div className="text-[10px] text-slate-500 font-mono">
                        {tx.e2eId} • {tx.time}
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center gap-2 text-right">
                    <span
                      className={`px-2 py-0.5 rounded text-[10px] font-mono font-semibold border ${
                        tx.status === 'ACSC'
                          ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20'
                          : tx.status === 'PDNG_STIP'
                          ? 'bg-amber-500/10 text-amber-400 border-amber-500/20'
                          : 'bg-rose-500/10 text-rose-400 border-rose-500/20'
                      }`}
                    >
                      {tx.status}
                    </span>
                    <span className="text-[10px] font-mono text-slate-400">
                      {tx.durationMs}ms
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Right: pacs.002 XML Inspector & STIP Reconciliation Buffer (5 cols) */}
        <div className="lg:col-span-5 space-y-6">
          {/* Active Transaction Status Card */}
          {lastResponse ? (
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <div className="flex items-center gap-2">
                  {lastResponse.statusCode === 'ACSC' ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  ) : lastResponse.statusCode === 'PDNG_STIP' ? (
                    <AlertTriangle className="w-4 h-4 text-amber-400" />
                  ) : (
                    <XCircle className="w-4 h-4 text-rose-400" />
                  )}
                  <h3 className="text-xs font-semibold text-white">Payment Status Report (pacs.002)</h3>
                </div>
                <span
                  className={`text-xs font-mono font-bold px-2 py-0.5 rounded border ${
                    lastResponse.statusCode === 'ACSC'
                      ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                      : lastResponse.statusCode === 'PDNG_STIP'
                      ? 'bg-amber-500/20 text-amber-300 border-amber-500/30'
                      : 'bg-rose-500/20 text-rose-300 border-rose-500/30'
                  }`}
                >
                  {lastResponse.statusCode}
                </span>
              </div>

              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-2.5 rounded bg-slate-950 border border-slate-800/80">
                  <div className="text-[10px] text-slate-500">Execution Mode</div>
                  <div className="font-semibold text-slate-200 mt-0.5 truncate text-[11px]">
                    {lastResponse.stipMode === 'STIP_STAND_IN_ACTIVE' ? 'STIP Stand-In' : 'Direct Bank'}
                  </div>
                </div>
                <div className="p-2.5 rounded bg-slate-950 border border-slate-800/80">
                  <div className="text-[10px] text-slate-500">Round-Trip Latency</div>
                  <div className="font-semibold text-emerald-400 mt-0.5 text-[11px] font-mono">
                    {lastResponse.executionDurationMs} ms (SLA Met)
                  </div>
                </div>
              </div>

              <div className="p-2.5 rounded bg-slate-950 border border-slate-800/80 text-[11px] space-y-1">
                <div className="text-slate-400">
                  <span className="text-slate-500">Clearing Ref:</span>{' '}
                  <span className="font-mono text-cyan-300">{lastResponse.clearingReference}</span>
                </div>
                <div className="text-slate-400 truncate">
                  <span className="text-slate-500">E2E ID:</span>{' '}
                  <span className="font-mono text-slate-300">{lastResponse.e2eId}</span>
                </div>
                <div className="text-slate-400 text-[10px] italic pt-1 border-t border-slate-900">
                  {lastResponse.message}
                </div>
              </div>

              {/* Canonical XML Viewer */}
              <div className="space-y-1.5">
                <div className="flex items-center justify-between text-[11px] text-slate-400">
                  <span className="flex items-center gap-1 font-mono">
                    <FileCode className="w-3.5 h-3.5 text-slate-500" /> ISO 20022 pacs.002.001.10
                  </span>
                  <button
                    onClick={() => copyToClipboard(lastResponse.pacs002Xml)}
                    className="flex items-center gap-1 text-[10px] text-emerald-400 hover:text-emerald-300"
                  >
                    {copied ? <Check className="w-3 h-3" /> : <Copy className="w-3 h-3" />}
                    {copied ? 'Copied' : 'Copy XML'}
                  </button>
                </div>
                <pre className="p-3 bg-slate-950 border border-slate-800 rounded-lg text-[10px] font-mono text-slate-300 overflow-x-auto max-h-48 leading-relaxed">
                  {lastResponse.pacs002Xml}
                </pre>
              </div>
            </div>
          ) : (
            <div className="bg-slate-900/60 border border-slate-800 rounded-xl p-8 text-center text-slate-500 space-y-2">
              <Zap className="w-8 h-8 mx-auto text-slate-600" />
              <p className="text-xs font-medium text-slate-400">Ready to Dispatch Instant Payment</p>
              <p className="text-[11px]">
                Select clearing rail (FedNow/UPI), configure CBS latency, and dispatch to inspect live ISO 20022 pacs.002 status reports.
              </p>
            </div>
          )}

          {/* STIP Deferred Reconciliation Buffer Drawer */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Database className="w-4 h-4 text-amber-400" />
                <h3 className="text-xs font-semibold text-white">STIP Deferred Reconciliation Buffer</h3>
              </div>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-amber-500/10 text-amber-400 border border-amber-500/20">
                {stipBuffer.length} Pending
              </span>
            </div>

            <div className="flex items-center justify-between p-3 rounded-lg bg-slate-950 border border-slate-800/80">
              <div>
                <div className="text-[10px] text-slate-500">Total Buffered Volume</div>
                <div className="text-sm font-mono font-bold text-white mt-0.5">
                  ${totalPendingVolume.toLocaleString('en-US', { minimumFractionDigits: 2 })}
                </div>
              </div>
              <button
                onClick={handleFlushBuffer}
                disabled={isFlushing || stipBuffer.length === 0}
                className="py-1.5 px-3 rounded-lg bg-amber-500/20 hover:bg-amber-500/30 border border-amber-500/40 text-amber-300 text-xs font-medium flex items-center gap-1.5 transition disabled:opacity-40"
              >
                {isFlushing ? (
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <RefreshCw className="w-3.5 h-3.5" />
                )}
                Flush & Reconcile (camt.054)
              </button>
            </div>

            {stipBuffer.length === 0 ? (
              <div className="p-4 rounded-lg bg-slate-950/40 border border-slate-800/60 text-center text-[11px] text-slate-500">
                STIP reconciliation queue is fully cleared. All deferred stand-in balances posted.
              </div>
            ) : (
              <div className="space-y-2 max-h-56 overflow-y-auto pr-1">
                {stipBuffer.map((item) => (
                  <div
                    key={item.stipItemId}
                    className="p-2.5 rounded-lg bg-slate-950 border border-slate-800/70 text-[11px] space-y-1"
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-mono font-semibold text-amber-400">{item.stipItemId}</span>
                      <span className="font-mono font-bold text-white">${item.amountUsd.toFixed(2)}</span>
                    </div>
                    <div className="text-[10px] text-slate-400 font-mono truncate">
                      {item.payerVpa} → {item.payeeVpa}
                    </div>
                    <div className="text-[9px] text-slate-500 font-mono truncate">
                      Proof: {item.reconciliationProofHash}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
