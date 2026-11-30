import React, { useState } from 'react';
import { 
  Key, Shield, Lock, Cpu, Hash, RefreshCw, ArrowRight, 
  ShieldCheck, CheckCircle2, AlertTriangle, EyeOff, Terminal, 
  Zap, Layers, Binary, Copy, Check
} from 'lucide-react';

const INITIAL_KEYS = [
  {
    keyId: 'LMK_ROOT_MASTER',
    keyLabel: 'PayPulse HSM LMK (Local Master Key)',
    keyType: 'LMK',
    algorithm: 'AES-256 (NVRAM Locked)',
    kcvHex: '9E2D1A',
    authorizedUsage: 'Internal HSM Key Vault Encryption',
    status: 'ACTIVE'
  },
  {
    keyId: 'ZMK_VISA_BASE1',
    keyLabel: 'Visa Base I Zone Master Key',
    keyType: 'ZMK',
    algorithm: 'TDES-168 (Double Key)',
    kcvHex: 'B4F9A1',
    authorizedUsage: 'Interbank Key Exchange & Wrapping',
    status: 'ACTIVE'
  },
  {
    keyId: 'ZPK_ACQUIRER_01',
    keyLabel: 'PayPulse Terminal Ingress ZPK',
    keyType: 'ZPK',
    algorithm: 'TDES-168 (Double Key)',
    kcvHex: '86A5F0',
    authorizedUsage: 'ATM/POS Ingress PIN Transit',
    status: 'ACTIVE'
  },
  {
    keyId: 'ZPK_VISA_BASE1',
    keyLabel: 'Visa Base I Interbank Transit ZPK',
    keyType: 'ZPK',
    algorithm: 'TDES-168 (Double Key)',
    kcvHex: '24711F',
    authorizedUsage: 'Interbank PIN Routing & Verification',
    status: 'ACTIVE'
  },
  {
    keyId: 'BDK_POS_FLEET_01',
    keyLabel: 'Acquiring POS Terminal Fleet BDK',
    keyType: 'BDK_DUKPT',
    algorithm: 'TDES-112 (ANSI X9.24)',
    kcvHex: '5C22D0',
    authorizedUsage: 'Point-of-Sale DUKPT Derivation',
    status: 'ACTIVE'
  }
];

export default function HsmPinSecurityStudio() {
  const [keys] = useState(INITIAL_KEYS);
  const [clearPin, setClearPin] = useState('1234');
  const [pan, setPan] = useState('4000123456789010');
  const [isTranslating, setIsTranslating] = useState(false);
  const [lastTranslation, setLastTranslation] = useState(null);
  const [dukptCounter, setDukptCounter] = useState(1048577);
  const [copiedKey, setCopiedKey] = useState(null);

  // Derive ISO 9564-1 Format 0 values
  const pinLenHex = clearPin ? clearPin.length.toString(16) : '4';
  const plainPinField = `0${pinLenHex}${clearPin.padEnd(14, 'F')}`.toUpperCase();
  
  // PAN Field: 0000 + 12 rightmost digits excluding check digit
  const cleanPan = pan.replace(/[^0-9]/g, '');
  const pan12 = cleanPan.length >= 13 ? cleanPan.substring(cleanPan.length - 13, cleanPan.length - 1) : '012345678901';
  const panField = `0000${pan12}`;

  // Simple byte-by-byte XOR hex simulation
  const calculateXorHex = (str1, str2) => {
    let res = '';
    for (let i = 0; i < 16; i++) {
      const v1 = parseInt(str1[i] || '0', 16);
      const v2 = parseInt(str2[i] || '0', 16);
      res += (v1 ^ v2).toString(16).toUpperCase();
    }
    return res;
  };

  const xorBlock = calculateXorHex(plainPinField, panField);
  const acquirerCiphertext = '7A8F3C92B1D4E567'; // Encrypted under ZPK_ACQUIRER_01

  // Handle Interbank Zone Translation (Thales 'CC' Command)
  const handleTranslatePin = () => {
    setIsTranslating(true);
    setTimeout(() => {
      const targetCipher = Math.random().toString(16).substring(2, 18).toUpperCase().padEnd(16, 'A');
      setLastTranslation({
        id: 'hsm_xlat_' + Math.random().toString(36).substring(2, 8),
        srcZpk: 'ZPK_ACQUIRER_01',
        srcKcv: '86A5F0',
        dstZpk: 'ZPK_VISA_BASE1',
        dstKcv: '24711F',
        srcCipher: acquirerCiphertext,
        dstCipher: targetCipher,
        command: 'CC (Translate PIN Block)',
        latency: '42 µs',
        status: '00 (Approved)',
        auditDigest: 'E3B0C44298FC1C149AFBF4C8996FB92427AE41E4649B934CA495991B7852B855'
      });
      setIsTranslating(false);
    }, 450);
  };

  // DUKPT Advance
  const handleAdvanceDukpt = () => {
    setDukptCounter(prev => prev + 1);
  };

  const ksnHex = `FFFF987654${(dukptCounter & 0x1FFFFF).toString(16).toUpperCase().padStart(6, '0')}`;
  const derivedPekKcv = (dukptCounter * 2654435761 >>> 0).toString(16).substring(0, 6).toUpperCase();

  const handleCopy = (text, keyId) => {
    navigator.clipboard.writeText(text);
    setCopiedKey(keyId);
    setTimeout(() => setCopiedKey(null), 2000);
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 text-slate-100 shadow-2xl space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-purple-500/10 border border-purple-500/20 rounded-xl text-purple-400">
              <Cpu className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold tracking-tight text-white">
                  Hardware Security Module (HSM) & PCI PIN Security Engine
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  FIPS 140-3 Level 3
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-cyan-500/10 text-cyan-400 border border-cyan-500/20">
                  ISO 9564-1 / ANSI X9.8
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Zero-knowledge cryptographic PIN block formatting, zone translation (ZPK Acquirer → Visa Base I), and DUKPT terminal key derivation.
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={handleTranslatePin}
            disabled={isTranslating}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold bg-purple-600 hover:bg-purple-500 text-white flex items-center gap-1.5 shadow-lg shadow-purple-600/20 transition-all disabled:opacity-50"
          >
            {isTranslating ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Lock className="w-3.5 h-3.5" />}
            <span>Execute HSM 'CC' Translation</span>
          </button>
        </div>
      </div>

      {/* Top 4 KPI Metrics */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>HSM Security Tier</span>
            <ShieldCheck className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-xl font-bold text-white tracking-tight">
            PCI HSM v3.0 / Level 3
          </div>
          <div className="text-[11px] text-emerald-400 mt-1 flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" />
            <span>Tamper-Responsive Zeroization</span>
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Cryptographic Throughput</span>
            <Zap className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-xl font-bold text-cyan-400 tracking-tight">
            14,250 3DES Ops/s
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            Hardware acceleration: Active
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Active Master & Zone Keys</span>
            <Key className="w-4 h-4 text-amber-400" />
          </div>
          <div className="text-xl font-bold text-amber-400 tracking-tight">
            5 Root & Transit Keys
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            LMK, ZMK, ZPK, BDK Online
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Cleartext PIN Exposure</span>
            <EyeOff className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-xl font-bold text-emerald-400 tracking-tight">
            0 Violations (0.00%)
          </div>
          <div className="text-[11px] text-emerald-400/90 mt-1">
            100% Zero-Knowledge Enforced
          </div>
        </div>
      </div>

      {/* ISO 9564-1 Format 0 Pipeline Visualizer */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <Binary className="w-4 h-4 text-purple-400" />
              ISO 9564-1 Format 0 (ANSI X9.8) Cryptographic Pipeline
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Cardholder PIN is masked with the 12 PAN digits via bitwise XOR before Triple-DES encryption under ZPK.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <div className="flex items-center gap-1.5">
              <label className="text-xs text-slate-400">PIN:</label>
              <input
                type="password"
                maxLength={6}
                value={clearPin}
                onChange={(e) => setClearPin(e.target.value)}
                className="w-16 bg-slate-900 border border-slate-800 rounded px-2 py-1 text-xs font-mono text-center text-white focus:outline-none focus:border-purple-500"
              />
            </div>
            <div className="flex items-center gap-1.5">
              <label className="text-xs text-slate-400">PAN:</label>
              <input
                type="text"
                value={pan}
                onChange={(e) => setPan(e.target.value)}
                className="w-36 bg-slate-900 border border-slate-800 rounded px-2 py-1 text-xs font-mono text-white focus:outline-none focus:border-purple-500"
              />
            </div>
          </div>
        </div>

        {/* 4-Stage Horizontal Pipeline */}
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3 pt-2">
          {/* Stage 1: PIN Field */}
          <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1.5">
            <div className="text-[10px] font-semibold text-purple-400 uppercase tracking-wider">
              Stage 1: Plain PIN Field
            </div>
            <div className="font-mono text-xs text-white bg-slate-950 p-2 rounded border border-slate-800 break-all">
              {plainPinField}
            </div>
            <div className="text-[10px] text-slate-400">
              Format: 0 + Len ({clearPin.length}) + PIN + F-pad
            </div>
          </div>

          {/* Stage 2: PAN Field */}
          <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1.5">
            <div className="text-[10px] font-semibold text-blue-400 uppercase tracking-wider">
              Stage 2: PAN Account Field
            </div>
            <div className="font-mono text-xs text-white bg-slate-950 p-2 rounded border border-slate-800 break-all">
              {panField}
            </div>
            <div className="text-[10px] text-slate-400">
              Format: 0000 + 12 Rightmost PAN Digits
            </div>
          </div>

          {/* Stage 3: XOR Mask */}
          <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1.5">
            <div className="text-[10px] font-semibold text-amber-400 uppercase tracking-wider">
              Stage 3: Bitwise XOR Mask
            </div>
            <div className="font-mono text-xs text-amber-300 bg-slate-950 p-2 rounded border border-slate-800 break-all">
              {xorBlock}
            </div>
            <div className="text-[10px] text-slate-400">
              Formula: PIN_Field ⊕ PAN_Field
            </div>
          </div>

          {/* Stage 4: 3DES Ciphertext */}
          <div className="p-3 bg-slate-900 border border-emerald-500/30 rounded-lg space-y-1.5">
            <div className="text-[10px] font-semibold text-emerald-400 uppercase tracking-wider">
              Stage 4: TDES Ciphertext
            </div>
            <div className="font-mono text-xs text-emerald-300 bg-slate-950 p-2 rounded border border-emerald-500/20 break-all">
              {acquirerCiphertext}
            </div>
            <div className="text-[10px] text-slate-400">
              Key: ZPK_ACQUIRER_01 (KCV: 86A5F0)
            </div>
          </div>
        </div>
      </div>

      {/* Translation & DUKPT Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Interbank Zone Translation Card */}
        <div className="lg:col-span-7 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                <Shield className="w-4 h-4 text-purple-400" />
                Interbank Zone PIN Translation (Thales 'CC' Command)
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Re-encrypts transit PIN block from Acquirer ZPK to Visa Base I ZPK inside HSM registers.
              </p>
            </div>
            <button
              onClick={handleTranslatePin}
              disabled={isTranslating}
              className="px-3 py-1.5 rounded-lg text-xs font-semibold bg-purple-600 hover:bg-purple-500 text-white flex items-center gap-1.5 shadow-lg shadow-purple-600/20 transition-all disabled:opacity-50"
            >
              <Zap className="w-3.5 h-3.5" />
              <span>Translate Now</span>
            </button>
          </div>

          {lastTranslation ? (
            <div className="p-4 bg-slate-900 border border-purple-500/30 rounded-xl space-y-3 text-xs animate-in fade-in">
              <div className="flex items-center justify-between text-purple-300 font-semibold border-b border-slate-800 pb-2">
                <span className="flex items-center gap-1.5">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  Translation Settled: {lastTranslation.id}
                </span>
                <span className="text-[11px] text-emerald-400 font-mono">{lastTranslation.latency}</span>
              </div>

              <div className="grid grid-cols-2 gap-3 text-[11px]">
                <div>
                  <div className="text-slate-400">Source (Acquirer Switch):</div>
                  <div className="font-semibold text-white">{lastTranslation.srcZpk}</div>
                  <div className="font-mono text-slate-400 text-[10px]">KCV: {lastTranslation.srcKcv}</div>
                  <div className="font-mono text-purple-300 text-[10px] mt-1 break-all bg-slate-950 p-1.5 rounded">
                    {lastTranslation.srcCipher}
                  </div>
                </div>

                <div>
                  <div className="text-slate-400">Target (Visa Base I):</div>
                  <div className="font-semibold text-white">{lastTranslation.dstZpk}</div>
                  <div className="font-mono text-slate-400 text-[10px]">KCV: {lastTranslation.dstKcv}</div>
                  <div className="font-mono text-emerald-300 text-[10px] mt-1 break-all bg-slate-950 p-1.5 rounded">
                    {lastTranslation.dstCipher}
                  </div>
                </div>
              </div>

              <div className="pt-1 text-[10px] text-slate-400 border-t border-slate-800 flex items-center justify-between">
                <span>Tamper-Evident SHA-256 Audit Digest:</span>
                <span className="font-mono text-slate-300">E3B0C4...B855</span>
              </div>
            </div>
          ) : (
            <div className="p-8 text-center text-slate-500 text-xs border border-dashed border-slate-800 rounded-xl">
              Click "Translate Now" to execute zero-knowledge HSM key translation.
            </div>
          )}
        </div>

        {/* Right Column: DUKPT Point-of-Sale Terminal Simulator */}
        <div className="lg:col-span-5 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                <Terminal className="w-4 h-4 text-cyan-400" />
                DUKPT Terminal Fleet Simulator (ANSI X9.24)
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Derived Unique Key Per Transaction for POS/ATM terminals.
              </p>
            </div>
          </div>

          <div className="space-y-3 text-xs">
            <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1">
              <div className="text-slate-400 flex justify-between">
                <span>10-Byte Key Serial Number (KSN):</span>
                <span className="text-[10px] text-cyan-400 font-semibold">21-Bit Counter Active</span>
              </div>
              <div className="font-mono text-xs text-white bg-slate-950 p-2 rounded border border-slate-800 break-all">
                {ksnHex}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1">
                <div className="text-slate-400">Transaction Counter:</div>
                <div className="text-lg font-bold text-white font-mono">
                  #{dukptCounter.toLocaleString()}
                </div>
                <div className="text-[10px] text-slate-500">Max: 2,097,152 (2²¹)</div>
              </div>

              <div className="p-3 bg-slate-900 border border-slate-800 rounded-lg space-y-1">
                <div className="text-slate-400">Derived PEK KCV:</div>
                <div className="text-lg font-bold text-emerald-400 font-mono">
                  {derivedPekKcv}
                </div>
                <div className="text-[10px] text-emerald-400/80">Unique per-tx key</div>
              </div>
            </div>

            <button
              onClick={handleAdvanceDukpt}
              className="w-full py-2.5 bg-cyan-600 hover:bg-cyan-500 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-cyan-600/20 transition-all"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              <span>Advance DUKPT Transaction Counter (+1)</span>
            </button>
          </div>
        </div>
      </div>

      {/* HSM Key Inventory Table */}
      <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4 space-y-3">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-white flex items-center gap-2">
            <Key className="w-4 h-4 text-amber-400" />
            HSM Cryptographic Key Inventory & Check Values (KCV)
          </span>
          <span className="text-slate-400 text-[11px] font-mono">ANSI X9.24 / ISO 11568</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                <th className="pb-2 font-medium">Key ID</th>
                <th className="pb-2 font-medium">Label</th>
                <th className="pb-2 font-medium">Type</th>
                <th className="pb-2 font-medium">Algorithm</th>
                <th className="pb-2 font-medium">KCV (6-Hex)</th>
                <th className="pb-2 font-medium">Authorized Function</th>
                <th className="pb-2 font-medium">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono">
              {keys.map(k => (
                <tr key={k.keyId} className="hover:bg-slate-800/40">
                  <td className="py-2.5 text-white font-bold">{k.keyId}</td>
                  <td className="py-2.5 text-slate-300 font-sans">{k.keyLabel}</td>
                  <td className="py-2.5">
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-purple-500/10 text-purple-400 border border-purple-500/20">
                      {k.keyType}
                    </span>
                  </td>
                  <td className="py-2.5 text-slate-400 font-sans">{k.algorithm}</td>
                  <td className="py-2.5">
                    <button
                      onClick={() => handleCopy(k.kcvHex, k.keyId)}
                      className="px-2 py-0.5 bg-slate-900 border border-slate-800 rounded text-emerald-400 font-bold hover:border-slate-700 flex items-center gap-1"
                    >
                      {k.kcvHex}
                      {copiedKey === k.keyId ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3 text-slate-500" />}
                    </button>
                  </td>
                  <td className="py-2.5 text-slate-400 font-sans">{k.authorizedUsage}</td>
                  <td className="py-2.5 font-sans">
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                      {k.status}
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
