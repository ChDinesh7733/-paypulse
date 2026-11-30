import React, { useState, useMemo } from 'react';
import { 
  CreditCard, Lock, ShieldCheck, Binary, FileCode, CheckCircle2, 
  AlertTriangle, RefreshCw, Copy, Check, Zap, Terminal, ArrowRight, 
  Eye, EyeOff, Smartphone, Fingerprint, Sparkles, Building2
} from 'lucide-react';

export default function CardSchemeStudio() {
  const [activeSubTab, setActiveSubTab] = useState('terminal'); // 'terminal' | 'bitmap' | 'vault'
  const [cardNumber, setCardNumber] = useState('4242 4242 4242 4242');
  const [cardHolder, setCardHolder] = useState('ALEXANDRA CHEN');
  const [expMonth, setExpMonth] = useState('12');
  const [expYear, setExpYear] = useState('28');
  const [cvv, setCvv] = useState('888');
  const [amount, setAmount] = useState('250.00');
  const [currency, setCurrency] = useState('USD');
  const [simulateChallenge, setSimulateChallenge] = useState(false);
  const [isProcessing, setIsProcessing] = useState(false);
  const [authResult, setAuthResult] = useState(null);
  const [showOtpModal, setShowOtpModal] = useState(false);
  const [otpInput, setOtpInput] = useState('849201');
  const [copiedWire, setCopiedWire] = useState(false);
  const [copiedToken, setCopiedToken] = useState(false);

  // Luhn Algorithm Check
  const luhnValid = useMemo(() => {
    const cleaned = cardNumber.replace(/\D/g, '');
    if (cleaned.length < 13 || cleaned.length > 19) return false;
    let sum = 0;
    let alternate = false;
    for (let i = cleaned.length - 1; i >= 0; i--) {
      let n = parseInt(cleaned.substring(i, i + 1), 10);
      if (alternate) {
        n *= 2;
        if (n > 9) n = (n % 10) + 1;
      }
      sum += n;
      alternate = !alternate;
    }
    return sum % 10 === 0;
  }, [cardNumber]);

  // Card Brand Detection
  const cardBrand = useMemo(() => {
    const cleaned = cardNumber.replace(/\D/g, '');
    if (cleaned.startsWith('4')) return { name: 'VISA', color: 'from-blue-600 to-indigo-900', badge: 'bg-blue-500/20 text-blue-300' };
    if (cleaned.startsWith('51') || cleaned.startsWith('52') || cleaned.startsWith('53') || cleaned.startsWith('54') || cleaned.startsWith('55')) {
      return { name: 'MASTERCARD', color: 'from-rose-600 to-amber-700', badge: 'bg-rose-500/20 text-rose-300' };
    }
    if (cleaned.startsWith('34') || cleaned.startsWith('37')) {
      return { name: 'AMEX', color: 'from-cyan-700 to-blue-900', badge: 'bg-cyan-500/20 text-cyan-300' };
    }
    return { name: 'PAYPULSE CARD', color: 'from-slate-800 to-slate-900', badge: 'bg-slate-700 text-slate-300' };
  }, [cardNumber]);

  // ISO 8583 Field Elements Simulation
  const isoFields = useMemo(() => {
    const cleaned = cardNumber.replace(/\D/g, '');
    const stan = '573864';
    const cents = Math.round(parseFloat(amount || 0) * 100).toString().padStart(12, '0');
    return [
      { bit: 3, name: 'Processing Code', value: '000000', desc: 'Goods & Services Purchase' },
      { bit: 4, name: 'Amount, Transaction', value: cents, desc: `${amount} ${currency} in cents` },
      { bit: 11, name: 'System Trace Audit Number (STAN)', value: stan, desc: 'Unique transaction audit identifier' },
      { bit: 12, name: 'Time, Local Transaction', value: '111421', desc: 'HHmmss local acquirer timestamp' },
      { bit: 13, name: 'Date, Local Transaction', value: '1112', desc: 'MMdd local acquirer date' },
      { bit: 14, name: 'Date, Expiration', value: `${expYear}${expMonth}`, desc: 'YYMM expiration date' },
      { bit: 22, name: 'Point of Service Entry Mode', value: '051', desc: 'Tokenized 3DS2 E-Commerce' },
      { bit: 38, name: 'Authorization Identification', value: 'AUTH89', desc: 'Issuer approval code' },
      { bit: 39, name: 'Response Code', value: '00', desc: '00 = Approved / Completed Successfully' },
      { bit: 41, name: 'Card Acceptor Terminal ID', value: 'TERM001', desc: 'POS Terminal Reference' },
      { bit: 42, name: 'Card Acceptor Identification Code', value: 'MERCH_PAYPULSE', desc: 'Merchant ID (MID)' },
      { bit: 48, name: '3DS2 Cryptogram / CAVV', value: 'AAABARRvhhmQAAAAAAA=', desc: 'Cardholder Authentication Cryptogram' }
    ];
  }, [cardNumber, amount, currency, expMonth, expYear]);

  // 64-Bit Primary Bitmap Hex
  const primaryBitmapHex = useMemo(() => {
    const bits = new Array(64).fill('0');
    isoFields.forEach(f => {
      if (f.bit >= 1 && f.bit <= 64) {
        bits[f.bit - 1] = '1';
      }
    });
    let hex = '';
    for (let i = 0; i < 64; i += 4) {
      const nibble = bits.slice(i, i + 4).join('');
      hex += parseInt(nibble, 2).toString(16).toUpperCase();
    }
    return hex;
  }, [isoFields]);

  // Handle Authorize
  const handleAuthorize = () => {
    if (!luhnValid) return;

    if (simulateChallenge) {
      setShowOtpModal(true);
      return;
    }

    executeAuthorization('FRICTIONLESS');
  };

  const executeAuthorization = (flow) => {
    setIsProcessing(true);
    setShowOtpModal(false);

    setTimeout(() => {
      const cleaned = cardNumber.replace(/\D/g, '');
      const masked = cleaned.length >= 10 ? `${cleaned.slice(0, 6)}******${cleaned.slice(-4)}` : '************';
      const token = `tok_${cardBrand.name.toLowerCase()}_${Math.random().toString(36).substring(2, 14)}`;
      const stan = Math.floor(100000 + Math.random() * 900000).toString();
      const authCode = `AUTH${Math.floor(10 + Math.random() * 90)}`;
      const cavv = btoa(`CAVV_${Math.random()}`).substring(0, 20);

      setAuthResult({
        authId: `AUTH-CARD-${Date.now().toString().slice(-6)}`,
        status: 'APPROVED',
        responseCode: '00',
        responseMessage: 'Approved / Completed Successfully',
        brand: cardBrand.name,
        maskedPan: masked,
        token,
        amount: parseFloat(amount).toFixed(2),
        currency,
        flow,
        eci: '05 (Fully Authenticated)',
        cavv,
        stan,
        authCode,
        timestamp: new Date().toLocaleTimeString(),
        rawWire: `0100${primaryBitmapHex}[3:000000][4:${Math.round(parseFloat(amount) * 100).toString().padStart(12, '0')}][11:${stan}][38:${authCode}][39:00]`
      });
      setIsProcessing(false);
    }, 700);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-900 via-indigo-950/20 to-slate-900">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div className="space-y-1.5">
            <div className="flex items-center space-x-2">
              <span className="px-2.5 py-0.5 rounded text-[11px] font-mono font-semibold bg-indigo-500/20 text-indigo-400 border border-indigo-500/30 flex items-center gap-1.5">
                <CreditCard className="w-3 h-3" /> CARD NETWORKS & ACQUIRING ENGINE
              </span>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
                PCI-DSS LEVEL 1 SCOPE REDUCED
              </span>
            </div>
            <h2 className="text-xl font-bold text-white flex items-center gap-2">
              Card Schemes Gateway, ISO 8583 Bitmaps & PCI-DSS Tokenization Vault
            </h2>
            <p className="text-xs text-slate-400 max-w-3xl leading-relaxed">
              Visa Base I and Mastercard Banknet scheme emulation with ISO 8583 64-bit primary bitmaps (MTI 0100/0110), 
              zero-knowledge network tokenization (DPAN), and 3D Secure 2.2 dynamic risk-based authentication.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <div className="bg-slate-950/80 border border-slate-800 rounded-lg p-2.5 px-4 text-right">
              <div className="text-[10px] font-mono text-slate-400 uppercase tracking-wider">Luhn Mod-10 Check</div>
              <div className={`text-xs font-bold font-mono flex items-center justify-end gap-1 ${
                luhnValid ? 'text-emerald-400' : 'text-rose-400'
              }`}>
                {luhnValid ? <CheckCircle2 className="w-3.5 h-3.5" /> : <AlertTriangle className="w-3.5 h-3.5" />}
                {luhnValid ? 'CHECKSUM VERIFIED' : 'INVALID CHECKSUM'}
              </div>
            </div>
          </div>
        </div>

        {/* Subtabs */}
        <div className="flex space-x-2 mt-6 border-b border-slate-800/60 pb-1">
          {[
            { id: 'terminal', label: 'Virtual POS Terminal & 3DS2 Simulator', icon: CreditCard },
            { id: 'bitmap', label: 'ISO 8583 64-Bit Financial Bitmap Explorer', icon: Binary },
            { id: 'vault', label: 'PCI-DSS L1 Zero-Knowledge Tokenization Vault', icon: Lock },
          ].map(tab => {
            const Icon = tab.icon;
            const isActive = activeSubTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveSubTab(tab.id)}
                className={`flex items-center space-x-2 px-3.5 py-2 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-500/10 text-indigo-300 border border-indigo-500/30'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/40'
                }`}
              >
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-indigo-400' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      <div className="p-6">
        {/* SUBTAB 1: VIRTUAL TERMINAL */}
        {activeSubTab === 'terminal' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            {/* Card Graphic & Input Form */}
            <div className="lg:col-span-6 space-y-6">
              {/* Virtual Card Rendering */}
              <div className={`bg-gradient-to-br ${cardBrand.color} border border-white/10 rounded-2xl p-6 text-white shadow-2xl relative overflow-hidden transition-all duration-300`}>
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <div className="w-9 h-7 bg-amber-400/80 rounded-md border border-amber-300 shadow-inner flex items-center justify-center">
                      <div className="w-6 h-4 border border-amber-600/60 rounded-sm"></div>
                    </div>
                    <Zap className="w-4 h-4 text-white/60" />
                  </div>
                  <span className="font-bold tracking-widest text-sm font-mono">{cardBrand.name}</span>
                </div>

                <div className="mt-8 font-mono text-xl tracking-widest font-semibold drop-shadow-md">
                  {cardNumber || '•••• •••• •••• ••••'}
                </div>

                <div className="mt-6 flex items-center justify-between text-xs font-mono">
                  <div>
                    <div className="text-[9px] uppercase tracking-wider text-white/60">Cardholder</div>
                    <div className="font-semibold tracking-wider">{cardHolder || 'VALUED CUSTOMER'}</div>
                  </div>
                  <div>
                    <div className="text-[9px] uppercase tracking-wider text-white/60">Expires</div>
                    <div className="font-semibold">{expMonth}/{expYear}</div>
                  </div>
                </div>
              </div>

              {/* Input Form */}
              <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 space-y-4 text-xs">
                <div>
                  <div className="flex items-center justify-between">
                    <label className="font-mono text-slate-400">Primary Account Number (PAN)</label>
                    <span className={`font-mono text-[10px] ${luhnValid ? 'text-emerald-400' : 'text-rose-400'}`}>
                      {luhnValid ? '✓ Valid Checksum' : '⚠ Invalid Luhn'}
                    </span>
                  </div>
                  <input
                    type="text"
                    value={cardNumber}
                    onChange={(e) => setCardNumber(e.target.value)}
                    className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-3 py-2 text-white font-mono focus:outline-none focus:border-indigo-500"
                    placeholder="4242 4242 4242 4242"
                  />
                  <div className="flex gap-2 mt-1.5">
                    <button
                      onClick={() => setCardNumber('4242 4242 4242 4242')}
                      className="px-2 py-0.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded text-[10px] font-mono cursor-pointer"
                    >
                      Preset: Visa
                    </button>
                    <button
                      onClick={() => setCardNumber('5555 5555 5555 4444')}
                      className="px-2 py-0.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded text-[10px] font-mono cursor-pointer"
                    >
                      Preset: Mastercard
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="font-mono text-slate-400">Exp Month</label>
                    <input
                      type="text"
                      value={expMonth}
                      onChange={(e) => setExpMonth(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-white font-mono focus:outline-none focus:border-indigo-500"
                    />
                  </div>
                  <div>
                    <label className="font-mono text-slate-400">Exp Year</label>
                    <input
                      type="text"
                      value={expYear}
                      onChange={(e) => setExpYear(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-white font-mono focus:outline-none focus:border-indigo-500"
                    />
                  </div>
                  <div>
                    <label className="font-mono text-slate-400">CVV / CVC</label>
                    <input
                      type="password"
                      value={cvv}
                      onChange={(e) => setCvv(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-white font-mono focus:outline-none focus:border-indigo-500"
                    />
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="font-mono text-slate-400">Auth Amount</label>
                    <input
                      type="text"
                      value={amount}
                      onChange={(e) => setAmount(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-white font-mono focus:outline-none focus:border-indigo-500"
                    />
                  </div>
                  <div>
                    <label className="font-mono text-slate-400">Currency</label>
                    <select
                      value={currency}
                      onChange={(e) => setCurrency(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-white font-mono focus:outline-none focus:border-indigo-500"
                    >
                      <option value="USD">USD – US Dollar</option>
                      <option value="EUR">EUR – Euro</option>
                      <option value="GBP">GBP – British Pound</option>
                    </select>
                  </div>
                </div>

                <div className="p-3 bg-slate-900/60 border border-slate-800 rounded-lg flex items-center justify-between">
                  <div>
                    <div className="font-semibold text-white">Simulate 3DS 2.2 Challenge Step-Up</div>
                    <div className="text-[10px] text-slate-400">Forces risk step-up OTP challenge instead of frictionless flow</div>
                  </div>
                  <input
                    type="checkbox"
                    checked={simulateChallenge}
                    onChange={(e) => setSimulateChallenge(e.target.checked)}
                    className="w-4 h-4 text-indigo-600 rounded bg-slate-800 border-slate-700"
                  />
                </div>

                <button
                  onClick={handleAuthorize}
                  disabled={!luhnValid || isProcessing}
                  className="w-full py-2.5 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white rounded-lg font-semibold flex items-center justify-center gap-2 shadow-lg shadow-indigo-600/20 cursor-pointer transition-all"
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${isProcessing ? 'animate-spin' : ''}`} />
                  {isProcessing ? 'Transmitting ISO 8583 0100...' : 'Authorize via Scheme Switch (ISO 8583)'}
                </button>
              </div>
            </div>

            {/* Authorization Telemetry Output */}
            <div className="lg:col-span-6 space-y-4">
              <div className="text-xs font-semibold text-slate-300 flex items-center gap-2">
                <Terminal className="w-3.5 h-3.5 text-indigo-400" />
                Live Scheme Network Telemetry & ISO 8583 Wire Record
              </div>

              {authResult ? (
                <div className="space-y-4 animate-fade-in">
                  {/* Status Banner */}
                  <div className="bg-emerald-950/20 border border-emerald-500/40 rounded-lg p-4 space-y-2">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-2">
                        <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                        <div>
                          <div className="text-xs font-bold text-white flex items-center gap-2">
                            ISO 8583 0110 AUTHORIZATION APPROVED
                            <span className="px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 font-mono text-[10px]">
                              RC: {authResult.responseCode}
                            </span>
                          </div>
                          <div className="text-[11px] text-emerald-400/80 font-mono">
                            STAN: {authResult.stan} &bull; Auth Code: {authResult.authCode}
                          </div>
                        </div>
                      </div>
                      <span className="text-[10px] font-mono text-slate-500">{authResult.timestamp}</span>
                    </div>

                    <div className="grid grid-cols-2 gap-2 pt-2 border-t border-emerald-500/20 text-[11px] font-mono">
                      <div><span className="text-slate-400">3DS2 Flow:</span> <span className="text-indigo-300 font-bold">{authResult.flow}</span></div>
                      <div><span className="text-slate-400">ECI Flag:</span> <span className="text-emerald-300 font-bold">{authResult.eci}</span></div>
                      <div><span className="text-slate-400">Network Token:</span> <span className="text-slate-300 truncate">{authResult.token.slice(0, 16)}...</span></div>
                      <div><span className="text-slate-400">CAVV Cryptogram:</span> <span className="text-slate-300 truncate">{authResult.cavv.slice(0, 14)}...</span></div>
                    </div>
                  </div>

                  {/* Wire Packet Dump */}
                  <div className="bg-slate-950 border border-slate-800 rounded-lg p-4 font-mono text-xs text-slate-300 space-y-2">
                    <div className="flex items-center justify-between text-slate-400 text-[11px] border-b border-slate-800 pb-1">
                      <span>Raw ISO 8583 Wire Stream</span>
                      <button
                        onClick={() => {
                          navigator.clipboard.writeText(authResult.rawWire);
                          setCopiedWire(true);
                          setTimeout(() => setCopiedWire(false), 2000);
                        }}
                        className="text-indigo-400 hover:text-indigo-300 flex items-center gap-1 cursor-pointer"
                      >
                        {copiedWire ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                        {copiedWire ? 'Copied' : 'Copy Packet'}
                      </button>
                    </div>
                    <pre className="break-all whitespace-pre-wrap leading-relaxed text-indigo-300">{authResult.rawWire}</pre>
                  </div>
                </div>
              ) : (
                <div className="border border-dashed border-slate-800 rounded-lg p-12 text-center text-slate-500 text-xs font-mono">
                  <CreditCard className="w-8 h-8 text-slate-600 mx-auto mb-2" />
                  Click "Authorize via Scheme Switch" to transmit an ISO 8583 0100 message across the card scheme network.
                </div>
              )}
            </div>
          </div>
        )}

        {/* SUBTAB 2: ISO 8583 64-BIT BITMAP EXPLORER */}
        {activeSubTab === 'bitmap' && (
          <div className="space-y-6">
            <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 flex flex-col md:flex-row md:items-center justify-between gap-4">
              <div>
                <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                  <Binary className="w-3.5 h-3.5 text-indigo-400" />
                  Primary 64-Bit Financial Bitmap Representation
                </h3>
                <p className="text-[11px] text-slate-400 mt-0.5">
                  Every bit in the 64-bit array indicates presence (1) or absence (0) of an ISO 8583 data element.
                </p>
              </div>

              <div className="text-right font-mono">
                <div className="text-[10px] text-slate-400 uppercase">Hexadecimal Bitmap String (16 chars)</div>
                <div className="text-sm font-bold text-indigo-300 tracking-widest">{primaryBitmapHex}</div>
              </div>
            </div>

            {/* 64-Bit Grid Visualizer (8 x 8) */}
            <div className="border border-slate-800 rounded-lg overflow-hidden bg-slate-950/60 p-4">
              <div className="text-[11px] font-mono text-slate-400 mb-3 flex items-center justify-between">
                <span>Bit Array (Bits 1 to 64): Green = Active Data Element Present</span>
                <span className="text-emerald-400 font-bold">{isoFields.length} Data Elements Active</span>
              </div>

              <div className="grid grid-cols-8 gap-2">
                {Array.from({ length: 64 }, (_, i) => {
                  const bitNum = i + 1;
                  const activeField = isoFields.find(f => f.bit === bitNum);
                  const isActive = Boolean(activeField);

                  return (
                    <div
                      key={bitNum}
                      className={`p-2 rounded border text-center transition-all ${
                        isActive
                          ? 'bg-emerald-500/20 border-emerald-500/50 text-emerald-300 shadow-sm shadow-emerald-500/10'
                          : 'bg-slate-900 border-slate-800/60 text-slate-600'
                      }`}
                    >
                      <div className="text-[10px] font-mono font-bold">Bit {bitNum}</div>
                      <div className="text-[9px] font-mono truncate">{isActive ? '1 (SET)' : '0'}</div>
                    </div>
                  );
                })}
              </div>
            </div>

            {/* Data Elements Table */}
            <div className="border border-slate-800 rounded-lg overflow-hidden">
              <div className="p-3 bg-slate-950/80 border-b border-slate-800 text-xs font-semibold text-slate-300">
                Active ISO 8583 Data Elements in Current Message (0100)
              </div>
              <table className="w-full text-left text-xs font-mono">
                <thead className="bg-slate-950/40 text-slate-400 border-b border-slate-800 text-[11px]">
                  <tr>
                    <th className="py-2.5 px-4">Field #</th>
                    <th className="py-2.5 px-4">Data Element Name</th>
                    <th className="py-2.5 px-4">Value</th>
                    <th className="py-2.5 px-4">Functional Description</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {isoFields.map(f => (
                    <tr key={f.bit} className="hover:bg-slate-800/30 transition-colors">
                      <td className="py-2.5 px-4 text-emerald-400 font-bold">Bit {f.bit}</td>
                      <td className="py-2.5 px-4 text-slate-200">{f.name}</td>
                      <td className="py-2.5 px-4 text-indigo-300 font-bold">{f.value}</td>
                      <td className="py-2.5 px-4 text-slate-400 font-sans">{f.desc}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* SUBTAB 3: PCI-DSS TOKENIZATION VAULT */}
        {activeSubTab === 'vault' && (
          <div className="space-y-6">
            <div className="bg-slate-950/60 border border-slate-800 rounded-lg p-4 space-y-2">
              <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                <Lock className="w-3.5 h-3.5 text-indigo-400" />
                PCI-DSS Level 1 Scope-Reduction Architecture
              </h3>
              <p className="text-[11px] text-slate-400">
                Sensitive card numbers never touch PayPulse databases. Plaintext PANs are replaced at network ingress 
                with non-reversible Network Tokens and SHA-256 card velocity fingerprints.
              </p>
            </div>

            {/* Architecture Flow Stepper */}
            <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
              {[
                { step: '1. Client Ingress', desc: 'Raw PAN collected in isolated iframe', icon: Smartphone, color: 'border-indigo-500/40 text-indigo-300' },
                { step: '2. Vault Encryption', desc: 'AES-256-GCM Hardware Security Module (HSM)', icon: Lock, color: 'border-indigo-500/40 text-indigo-300' },
                { step: '3. Token Derivation', desc: 'Generates scoped DPAN token (tok_visa_...)', icon: Zap, color: 'border-emerald-500/40 text-emerald-300' },
                { step: '4. Database Ingestion', desc: 'Stores ONLY masked PAN + SHA-256 fingerprint', icon: ShieldCheck, color: 'border-emerald-500/40 text-emerald-300' },
              ].map((s, idx) => {
                const Icon = s.icon;
                return (
                  <div key={idx} className={`border rounded-lg p-4 space-y-2 bg-slate-950/60 ${s.color}`}>
                    <div className="flex items-center justify-between">
                      <span className="text-[11px] font-mono font-bold">{s.step}</span>
                      <Icon className="w-4 h-4" />
                    </div>
                    <div className="text-xs text-slate-300 font-sans">{s.desc}</div>
                  </div>
                );
              })}
            </div>

            {/* Live Vault Comparison Inspector */}
            <div className="border border-slate-800 rounded-lg p-4 bg-slate-950/80 space-y-3 font-mono text-xs">
              <div className="text-slate-300 font-bold uppercase text-[11px]">Live Cryptographic Separation Inspector</div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div className="p-3 bg-slate-900 border border-slate-800 rounded space-y-1">
                  <div className="text-[10px] text-rose-400 font-bold uppercase">Plaintext PAN (Never Stored)</div>
                  <div className="text-slate-300">{cardNumber}</div>
                </div>

                <div className="p-3 bg-slate-900 border border-slate-800 rounded space-y-1">
                  <div className="text-[10px] text-indigo-400 font-bold uppercase">PCI-DSS Masked PAN (Stored)</div>
                  <div className="text-indigo-300">424242******4242</div>
                </div>

                <div className="p-3 bg-slate-900 border border-slate-800 rounded space-y-1">
                  <div className="text-[10px] text-emerald-400 font-bold uppercase">SHA-256 Card Fingerprint</div>
                  <div className="text-emerald-300 truncate">7f83b1657ff1fc53b92dc181</div>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* 3DS 2.2 OTP Challenge Modal */}
      {showOtpModal && (
        <div className="fixed inset-0 bg-slate-950/80 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 max-w-sm w-full space-y-4 shadow-2xl">
            <div className="flex items-center gap-3">
              <div className="p-2 bg-indigo-500/20 rounded-lg border border-indigo-500/40">
                <ShieldCheck className="w-6 h-6 text-indigo-400" />
              </div>
              <div>
                <h3 className="text-sm font-bold text-white">3D Secure 2.2 Challenge Step-Up</h3>
                <p className="text-[11px] text-slate-400">Cardholder Authentication Required</p>
              </div>
            </div>

            <div className="text-xs text-slate-300 bg-slate-950 p-3 rounded border border-slate-800 font-mono space-y-1">
              <div>Amount: <span className="text-white font-bold">${amount} {currency}</span></div>
              <div>Merchant: <span className="text-indigo-300 font-bold">PayPulse Treasury Services</span></div>
              <div>Card: <span className="text-slate-400">**** 4242</span></div>
            </div>

            <div>
              <label className="text-[11px] font-mono text-slate-400">One-Time Password (OTP)</label>
              <input
                type="text"
                value={otpInput}
                onChange={(e) => setOtpInput(e.target.value)}
                className="w-full mt-1 bg-slate-950 border border-slate-800 rounded px-3 py-2 text-center text-sm font-mono tracking-widest text-emerald-400 focus:outline-none focus:border-indigo-500"
              />
              <div className="text-[10px] text-slate-500 text-center mt-1 font-mono">Demo Step-Up PIN: 849201</div>
            </div>

            <div className="flex gap-2">
              <button
                onClick={() => setShowOtpModal(false)}
                className="flex-1 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded text-xs font-semibold cursor-pointer"
              >
                Cancel
              </button>
              <button
                onClick={() => executeAuthorization('CHALLENGE_STEP_UP')}
                className="flex-1 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold flex items-center justify-center gap-1.5 cursor-pointer shadow-lg shadow-indigo-600/20"
              >
                <Fingerprint className="w-3.5 h-3.5" /> Verify & Authorize
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
