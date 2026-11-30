import React, { useState, useEffect } from 'react';
import { 
  ShieldCheck, 
  ShieldAlert, 
  KeyRound, 
  Fingerprint, 
  CheckCircle2, 
  AlertTriangle, 
  RefreshCw, 
  Play, 
  Terminal, 
  Zap, 
  Cpu,
  Layers,
  Check,
  Copy
} from 'lucide-react';

export default function WebCryptoProofVerifierStudio() {
  const [keyType, setKeyType] = useState('ECDSA_P256'); // 'ECDSA_P256' or 'HMAC_SHA256'
  const [payloadText, setPayloadText] = useState(JSON.stringify({
    settlementId: "TX-PULSE-20261126-8801",
    rail: "ISO20022_MX",
    amount: 1500000.00,
    currency: "INR",
    originatorDid: "did:paypulse:bank:hdfc:4401",
    beneficiaryDid: "did:paypulse:bank:jpmorgan:9902",
    nonce: 81920
  }, null, 2));

  const [keyPair, setKeyPair] = useState(null);
  const [publicKeyHex, setPublicKeyHex] = useState('');
  const [signatureHex, setSignatureHex] = useState('');
  const [verifyVerdict, setVerifyVerdict] = useState(null);
  const [isProcessing, setIsProcessing] = useState(false);
  const [copiedSig, setCopiedSig] = useState(false);

  // Helper: buffer to hex
  const buf2hex = (buffer) => {
    return Array.from(new Uint8Array(buffer))
      .map(b => b.toString(16).padStart(2, '0'))
      .join('');
  };

  // Helper: hex to buffer
  const hex2buf = (hexString) => {
    const bytes = new Uint8Array(Math.ceil(hexString.length / 2));
    for (let i = 0; i < bytes.length; i++) {
      bytes[i] = parseInt(hexString.substr(i * 2, 2), 16);
    }
    return bytes.buffer;
  };

  // 1. Generate Real WebCrypto Keys & Sign Payload
  const generateAndSign = async () => {
    setIsProcessing(true);
    setVerifyVerdict(null);

    try {
      let keys, sig, pubHex;
      const enc = new TextEncoder();
      const data = enc.encode(payloadText);

      if (keyType === 'ECDSA_P256') {
        // Real ECDSA P-256 Curve Key Generation in browser
        keys = await window.crypto.subtle.generateKey(
          { name: "ECDSA", namedCurve: "P-256" },
          true,
          ["sign", "verify"]
        );

        // Sign with SHA-256
        const rawSig = await window.crypto.subtle.sign(
          { name: "ECDSA", hash: { name: "SHA-256" } },
          keys.privateKey,
          data
        );
        sig = buf2hex(rawSig);

        // Export raw SPKI public key
        const spki = await window.crypto.subtle.exportKey("spki", keys.publicKey);
        pubHex = buf2hex(spki);
      } else {
        // Real HMAC-SHA256
        const hmacKey = await window.crypto.subtle.generateKey(
          { name: "HMAC", hash: { name: "SHA-256" }, length: 256 },
          true,
          ["sign", "verify"]
        );
        keys = { publicKey: hmacKey, privateKey: hmacKey };

        const rawSig = await window.crypto.subtle.sign(
          "HMAC",
          hmacKey,
          data
        );
        sig = buf2hex(rawSig);

        const rawKey = await window.crypto.subtle.exportKey("raw", hmacKey);
        pubHex = buf2hex(rawKey);
      }

      setKeyPair(keys);
      setPublicKeyHex(pubHex);
      setSignatureHex(sig);

      // Auto-run verification
      await executeVerify(keys.publicKey, sig, payloadText, keyType);

    } catch (err) {
      console.error("WebCrypto error:", err);
    } finally {
      setIsProcessing(false);
    }
  };

  // 2. Real WebCrypto Verification
  const executeVerify = async (pubKey, sigStr, text, type) => {
    const enc = new TextEncoder();
    const data = enc.encode(text);
    const sigBuf = hex2buf(sigStr);

    const start = performance.now();
    let isValid = false;

    try {
      if (type === 'ECDSA_P256') {
        isValid = await window.crypto.subtle.verify(
          { name: "ECDSA", hash: { name: "SHA-256" } },
          pubKey,
          sigBuf,
          data
        );
      } else {
        isValid = await window.crypto.subtle.verify(
          "HMAC",
          pubKey,
          sigBuf,
          data
        );
      }
    } catch (e) {
      isValid = false;
    }

    const elapsed = (performance.now() - start).toFixed(2);

    setVerifyVerdict({
      valid: isValid,
      latencyMs: elapsed,
      timestamp: new Date().toLocaleTimeString(),
      algorithm: type === 'ECDSA_P256' ? 'ECDSA with NIST P-256 / SHA-256' : 'HMAC-SHA256 (256-bit)',
      byteLength: sigBuf.byteLength
    });
  };

  // 3. Red-Team Adversarial 1-Bit Mutation Attack
  const handleTamperAttack = async () => {
    if (!keyPair) return;

    // Mutate the payload slightly
    try {
      const parsed = JSON.parse(payloadText);
      parsed.amount = (parseFloat(parsed.amount) + 0.01); // 1-cent fraud mutation
      const tamperedText = JSON.stringify(parsed, null, 2);
      setPayloadText(tamperedText);

      // Verify tampered text with original signature
      await executeVerify(keyPair.publicKey, signatureHex, tamperedText, keyType);
    } catch (e) {
      const tampered = payloadText + " ";
      setPayloadText(tampered);
      await executeVerify(keyPair.publicKey, signatureHex, tampered, keyType);
    }
  };

  useEffect(() => {
    generateAndSign();
  }, [keyType]);

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 rounded-xl bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
            <Fingerprint className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-bold text-white tracking-tight">WebCrypto Browser-Native Cryptographic Verifier</h3>
              <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 font-semibold">
                window.crypto.subtle Active
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Zero External Mock Libraries • Genuine W3C Cryptographic Engine • Real P-256 ECDSA & HMAC Verification
            </p>
          </div>
        </div>

        {/* Algorithm Switcher */}
        <div className="flex items-center space-x-2 bg-slate-950 p-1 rounded-xl border border-slate-800 text-xs font-mono">
          <button
            onClick={() => setKeyType('ECDSA_P256')}
            className={`px-3 py-1.5 rounded-lg transition-all ${
              keyType === 'ECDSA_P256'
                ? 'bg-indigo-600 text-white font-bold shadow'
                : 'text-slate-400 hover:text-white'
            }`}
          >
            ECDSA (NIST P-256)
          </button>
          <button
            onClick={() => setKeyType('HMAC_SHA256')}
            className={`px-3 py-1.5 rounded-lg transition-all ${
              keyType === 'HMAC_SHA256'
                ? 'bg-indigo-600 text-white font-bold shadow'
                : 'text-slate-400 hover:text-white'
            }`}
          >
            HMAC-SHA256
          </button>
        </div>
      </div>

      {/* Main Cryptographic Workbench Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        
        {/* Left: Canonical State Vector Payload */}
        <div className="space-y-3">
          <div className="flex items-center justify-between text-xs font-mono">
            <span className="text-slate-400 uppercase tracking-wider font-semibold">1. Canonical Transaction Payload (JSON)</span>
            <span className="text-slate-500">UTF-8 Encoded</span>
          </div>

          <textarea
            value={payloadText}
            onChange={(e) => setPayloadText(e.target.value)}
            rows={10}
            className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3.5 font-mono text-xs text-indigo-300 focus:outline-none focus:border-indigo-500 leading-relaxed"
          />

          <div className="flex items-center space-x-3">
            <button
              onClick={generateAndSign}
              disabled={isProcessing}
              className="flex-1 py-2.5 px-4 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white font-medium text-xs rounded-xl shadow-lg shadow-indigo-600/20 transition-all flex items-center justify-center space-x-2"
            >
              {isProcessing ? <RefreshCw className="w-4 h-4 animate-spin" /> : <Play className="w-4 h-4" />}
              <span>Generate Key & Sign via WebCrypto</span>
            </button>

            <button
              onClick={handleTamperAttack}
              disabled={!keyPair}
              className="py-2.5 px-4 bg-rose-600/10 hover:bg-rose-600/20 border border-rose-500/30 text-rose-300 font-mono text-xs rounded-xl transition-all flex items-center space-x-1.5"
              title="Tamper amount by ₹0.01 to test signature rejection"
            >
              <AlertTriangle className="w-3.5 h-3.5 text-rose-400" />
              <span>Inject 1-Bit Mutation</span>
            </button>
          </div>
        </div>

        {/* Right: Cryptographic Key & Signature Outputs */}
        <div className="space-y-3 font-mono text-xs">
          <div className="flex items-center justify-between">
            <span className="text-slate-400 uppercase tracking-wider font-semibold">2. Cryptographic Signatures & Verification</span>
            {verifyVerdict && (
              <span className={`px-2 py-0.5 rounded font-bold text-[10px] border ${
                verifyVerdict.valid
                  ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30'
                  : 'bg-rose-500/10 text-rose-400 border-rose-500/30'
              }`}>
                {verifyVerdict.valid ? 'VALID SIGNATURE' : 'TAMPER DETECTED'}
              </span>
            )}
          </div>

          {/* Exported Public Key */}
          <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
            <div className="text-[10px] text-slate-500 uppercase tracking-wider">Public Key Export (Hex / SPKI):</div>
            <div className="text-slate-300 text-[11px] break-all select-all font-mono">
              {publicKeyHex || 'Generating...'}
            </div>
          </div>

          {/* Digital Signature */}
          <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
            <div className="flex items-center justify-between text-[10px] text-slate-500 uppercase tracking-wider">
              <span>Digital Signature Output ({keyType === 'ECDSA_P256' ? '64 Bytes' : '32 Bytes'}):</span>
              <button
                onClick={() => {
                  navigator.clipboard?.writeText(signatureHex);
                  setCopiedSig(true);
                  setTimeout(() => setCopiedSig(false), 2000);
                }}
                className="text-indigo-400 hover:text-white flex items-center space-x-1"
              >
                {copiedSig ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                <span>{copiedSig ? 'Copied' : 'Copy'}</span>
              </button>
            </div>
            <div className="text-amber-300 text-[11px] break-all select-all font-mono">
              {signatureHex || 'Signing payload...'}
            </div>
          </div>

          {/* Live WebCrypto Verification Verdict */}
          {verifyVerdict && (
            <div className={`p-4 rounded-xl border space-y-2 transition-all ${
              verifyVerdict.valid
                ? 'bg-emerald-950/30 border-emerald-500/40'
                : 'bg-rose-950/30 border-rose-500/40'
            }`}>
              <div className="flex items-center space-x-2">
                {verifyVerdict.valid ? (
                  <ShieldCheck className="w-5 h-5 text-emerald-400" />
                ) : (
                  <ShieldAlert className="w-5 h-5 text-rose-400" />
                )}
                <span className={`font-bold text-xs ${verifyVerdict.valid ? 'text-emerald-400' : 'text-rose-400'}`}>
                  {verifyVerdict.valid
                    ? 'W3C WebCrypto Verification Succeeded'
                    : 'Adversarial Tamper Verified: Cryptographic Signature Rejected!'}
                </span>
              </div>

              <div className="grid grid-cols-2 gap-2 text-[11px] text-slate-400 pt-1">
                <div>Algorithm: <span className="text-white">{verifyVerdict.algorithm}</span></div>
                <div>Verification Timing: <span className="text-emerald-300 font-bold">{verifyVerdict.latencyMs} ms</span></div>
                <div>Signature Buffer: <span className="text-white">{verifyVerdict.byteLength} octets</span></div>
                <div>Security Status: <span className={verifyVerdict.valid ? 'text-emerald-400 font-bold' : 'text-rose-400 font-bold'}>
                  {verifyVerdict.valid ? 'NON-REPUDIABLE' : 'INTEGRITY BREACH'}
                </span></div>
              </div>
            </div>
          )}
        </div>

      </div>

    </div>
  );
}
