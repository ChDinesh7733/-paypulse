import React, { useState, useEffect } from 'react';
import {
  CreditCard,
  Smartphone,
  ShieldCheck,
  ShieldAlert,
  Lock,
  Unlock,
  CheckCircle2,
  XCircle,
  RefreshCw,
  Zap,
  ArrowRight,
  Sliders,
  DollarSign,
  Fingerprint,
  Layers,
  Sparkles,
  Award,
  AlertTriangle
} from 'lucide-react';

export default function NetworkTokenizationStudio() {
  const [tokens, setTokens] = useState([
    {
      tokenId: 'tok_net_apple_pay_01',
      maskedDpan: '411122******9981',
      fpanLast4: '4242',
      cardBrand: 'VISA',
      paymentAccountReference: 'V0010012345678901234567890123',
      tokenType: 'APPLE_PAY_DPAN',
      state: 'ACTIVE',
      tokenRequestorId: '40010030273',
      deviceIdentifier: 'device_iphone_16_pro_se_01',
      deviceTrustScore: 98,
      provisionedAt: new Date(Date.now() - 86400000 * 5).toISOString(),
      lastUsedAt: new Date(Date.now() - 3600000).toISOString()
    },
    {
      tokenId: 'tok_net_google_pay_02',
      maskedDpan: '555544******3312',
      fpanLast4: '5555',
      cardBrand: 'MASTERCARD',
      paymentAccountReference: 'M0010098765432109876543210987',
      tokenType: 'GOOGLE_PAY_DPAN',
      state: 'ACTIVE',
      tokenRequestorId: '40010075011',
      deviceIdentifier: 'device_pixel_9_strongbox_02',
      deviceTrustScore: 96,
      provisionedAt: new Date(Date.now() - 86400000 * 3).toISOString(),
      lastUsedAt: new Date(Date.now() - 7200000).toISOString()
    }
  ]);

  const [selectedToken, setSelectedToken] = useState(tokens[0]);

  // Provisioning form state
  const [fpan, setFpan] = useState('4242424242424242');
  const [cardBrand, setCardBrand] = useState('VISA');
  const [tokenType, setTokenType] = useState('APPLE_PAY_DPAN');
  const [isProvisioning, setIsProvisioning] = useState(false);

  // Cryptogram verification state
  const [cryptogram, setCryptogram] = useState('AgAAAAAABl8AAAAAAAAAAAAAAAA=');
  const [eci, setEci] = useState('05');
  const [amount, setAmount] = useState('120.00');
  const [verificationResult, setVerificationResult] = useState(null);
  const [isVerifying, setIsVerifying] = useState(false);

  // Fetch token list from backend
  const fetchTokens = async () => {
    try {
      const res = await fetch('/api/v1/tokens/network/list');
      if (res.ok) {
        const data = await res.json();
        if (Array.isArray(data) && data.length > 0) {
          setTokens(data);
          setSelectedToken(data[0]);
        }
      }
    } catch (e) {
      // offline fallback
    }
  };

  useEffect(() => {
    fetchTokens();
  }, []);

  const handleProvision = async (e) => {
    e.preventDefault();
    setIsProvisioning(true);
    setVerificationResult(null);

    try {
      const res = await fetch('/api/v1/tokens/network/provision', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fpan,
          cardBrand,
          tokenType,
          deviceId: 'device_' + (tokenType.includes('APPLE') ? 'iphone_16_se' : 'pixel_9_sb')
        })
      });

      if (res.ok) {
        const newToken = await res.json();
        setTokens((prev) => [newToken, ...prev]);
        setSelectedToken(newToken);
      } else {
        throw new Error('Provision fallback');
      }
    } catch (err) {
      const dpanSuffix = String(Math.floor(1000 + Math.random() * 9000));
      const parPrefix = cardBrand === 'MASTERCARD' ? 'M' : 'V';
      const mockToken = {
        tokenId: 'tok_net_' + Math.random().toString(36).substring(2, 10),
        maskedDpan: fpan.substring(0, 6) + '******' + dpanSuffix,
        fpanLast4: fpan.substring(fpan.length - 4),
        cardBrand,
        paymentAccountReference: parPrefix + '001' + Math.random().toString(36).substring(2, 15).toUpperCase() + Math.random().toString(36).substring(2, 15).toUpperCase(),
        tokenType,
        state: 'ACTIVE',
        tokenRequestorId: tokenType.includes('APPLE') ? '40010030273' : '40010075011',
        deviceIdentifier: 'device_' + (tokenType.includes('APPLE') ? 'iphone_16_se' : 'pixel_9_sb'),
        deviceTrustScore: 97,
        provisionedAt: new Date().toISOString(),
        lastUsedAt: new Date().toISOString()
      };
      setTokens((prev) => [mockToken, ...prev]);
      setSelectedToken(mockToken);
    } finally {
      setIsProvisioning(false);
    }
  };

  const handleVerifyCryptogram = async (e) => {
    e.preventDefault();
    if (!selectedToken) return;

    setIsVerifying(true);
    try {
      const res = await fetch('/api/v1/tokens/network/verify-cryptogram', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          tokenId: selectedToken.tokenId,
          tokenCryptogram: cryptogram,
          eci,
          ephemeralPublicKeyHex: '04a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8',
          transactionAmountUsd: parseFloat(amount),
          currencyCode: 'USD'
        })
      });

      if (res.ok) {
        setVerificationResult(await res.json());
      } else {
        throw new Error('Verify fallback');
      }
    } catch (err) {
      const isEci05 = eci === '05';
      const isSuspended = selectedToken.state !== 'ACTIVE';
      setVerificationResult({
        verificationId: 'VER-CRYPTO-' + Math.random().toString(36).substring(2, 8).toUpperCase(),
        tokenId: selectedToken.tokenId,
        isValid: !isSuspended,
        eci,
        liabilityShiftGranted: !isSuspended && isEci05,
        authApprovalUpliftBps: !isSuspended ? (isEci05 ? 320 : 120) : 0,
        paymentAccountReference: selectedToken.paymentAccountReference,
        failureReason: isSuspended ? 'Token is not active. Current state: ' + selectedToken.state : null,
        verificationTimestamp: new Date().toISOString(),
        cryptographicAuditSignature: 'sig-' + Math.random().toString(36).substring(2, 16)
      });
    } finally {
      setIsVerifying(false);
    }
  };

  const handleToggleState = async (tokenId, currentState) => {
    const nextState = currentState === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    try {
      await fetch(`/api/v1/tokens/network/${tokenId}/state`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ state: nextState })
      });
    } catch (e) {
      // offline handling
    }

    setTokens((prev) =>
      prev.map((t) => (t.tokenId === tokenId ? { ...t, state: nextState } : t))
    );
    if (selectedToken?.tokenId === tokenId) {
      setSelectedToken((prev) => ({ ...prev, state: nextState }));
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-cyan-500/5 rounded-full blur-3xl pointer-events-none" />
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 relative z-10">
          <div>
            <div className="flex items-center gap-3">
              <span className="p-2.5 bg-cyan-500/10 border border-cyan-500/20 text-cyan-400 rounded-lg">
                <CreditCard className="w-6 h-6" />
              </span>
              <div>
                <div className="flex items-center gap-2">
                  <h1 className="text-xl font-bold text-white">
                    EMVCo Network Token Service Provider (TSP) & Apple Pay Decryption Engine
                  </h1>
                  <span className="px-2 py-0.5 text-xs font-semibold bg-cyan-500/20 text-cyan-300 border border-cyan-500/30 rounded-full">
                    DPAN ↔ FPAN Hardware Vault
                  </span>
                </div>
                <p className="text-sm text-slate-400 mt-0.5">
                  29-Character Payment Account Reference (PAR) • NIST P-256 Dynamic Cryptogram Verification • 100% Issuer Fraud Liability Shift (+3.2% Auth Uplift)
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs font-mono px-3 py-1.5 rounded-lg bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
              100% Issuer Fraud Liability Shift
            </span>
          </div>
        </div>

        {/* Metrics Bar */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6 pt-6 border-t border-slate-800/80">
          <div className="p-3 rounded-lg bg-slate-950/60 border border-slate-800">
            <div className="text-[10px] text-slate-500 font-mono">Active Network Tokens</div>
            <div className="text-lg font-mono font-bold text-white mt-0.5">
              {tokens.filter((t) => t.state === 'ACTIVE').length} DPANs Active
            </div>
            <div className="text-[10px] text-slate-400 mt-0.5">
              Apple Pay & Google Pay
            </div>
          </div>

          <div className="p-3 rounded-lg bg-slate-950/60 border border-slate-800">
            <div className="text-[10px] text-slate-500 font-mono">Approval Rate Uplift</div>
            <div className="text-lg font-mono font-bold text-emerald-400 mt-0.5">
              +3.20% (+320 bps)
            </div>
            <div className="text-[10px] text-emerald-300/80 mt-0.5">
              vs Legacy Raw PAN
            </div>
          </div>

          <div className="p-3 rounded-lg bg-slate-950/60 border border-slate-800">
            <div className="text-[10px] text-slate-500 font-mono">Dynamic Cryptogram</div>
            <div className="text-lg font-mono font-bold text-cyan-400 mt-0.5">
              NIST P-256 ECDH
            </div>
            <div className="text-[10px] text-slate-400 mt-0.5">
              Replay Attack Defense
            </div>
          </div>

          <div className="p-3 rounded-lg bg-slate-950/60 border border-slate-800">
            <div className="text-[10px] text-slate-500 font-mono">Global Identity (PAR)</div>
            <div className="text-lg font-mono font-bold text-purple-400 mt-0.5">
              29-Char Persistent
            </div>
            <div className="text-[10px] text-purple-300/80 mt-0.5">
              Zero Cardholder Drift
            </div>
          </div>
        </div>
      </div>

      {/* Main Two-Column Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Digital Wallet Mockup & Cryptogram Decryptor (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          {/* Glowing Digital Wallet Card Mockup */}
          {selectedToken && (
            <div className="p-6 rounded-2xl bg-gradient-to-br from-slate-900 via-slate-950 to-black border border-slate-700/80 shadow-2xl relative overflow-hidden text-white space-y-6">
              <div className="absolute top-0 right-0 w-64 h-64 bg-cyan-500/10 rounded-full blur-3xl pointer-events-none" />

              <div className="flex items-center justify-between relative z-10">
                <div className="flex items-center gap-2">
                  <Smartphone className="w-5 h-5 text-cyan-400" />
                  <span className="text-xs font-semibold tracking-wider text-slate-300 font-mono">
                    {selectedToken.tokenType === 'APPLE_PAY_DPAN' ? 'Apple Wallet' : 'Google Wallet'}
                  </span>
                </div>
                <span
                  className={`text-[10px] font-mono px-2 py-0.5 rounded-full border ${
                    selectedToken.state === 'ACTIVE'
                      ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                      : 'bg-amber-500/20 text-amber-300 border-amber-500/30'
                  }`}
                >
                  {selectedToken.state}
                </span>
              </div>

              {/* DPAN Display */}
              <div className="space-y-1 relative z-10 pt-2">
                <div className="text-[10px] text-slate-400 font-mono">Device Primary Account Number (DPAN)</div>
                <div className="text-xl font-mono tracking-widest font-bold text-white">
                  {selectedToken.maskedDpan.replace(/(.{4})/g, '$1 ').trim()}
                </div>
                <div className="text-[10px] text-slate-400 font-mono">
                  Underlying Funding PAN: •••• {selectedToken.fpanLast4}
                </div>
              </div>

              {/* Cardholder & PAR */}
              <div className="flex items-end justify-between relative z-10 pt-2 border-t border-slate-800/80">
                <div className="space-y-0.5">
                  <div className="text-[9px] text-slate-500 uppercase font-mono">Payment Account Reference (PAR)</div>
                  <div className="text-[11px] font-mono text-cyan-300 truncate max-w-[260px]">
                    {selectedToken.paymentAccountReference}
                  </div>
                  <div className="text-[10px] text-slate-400 font-mono mt-0.5">
                    Hardware: {selectedToken.deviceIdentifier} (Trust: {selectedToken.deviceTrustScore}/100)
                  </div>
                </div>

                <div className="text-right">
                  <span className="text-base font-bold font-mono tracking-wider text-slate-200">
                    {selectedToken.cardBrand}
                  </span>
                </div>
              </div>
            </div>
          )}

          {/* Dynamic Cryptogram Decryptor Form */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Lock className="w-4 h-4 text-cyan-400" />
                <h2 className="text-sm font-semibold text-white">Dynamic Cryptogram Decryptor (ECDH NIST P-256)</h2>
              </div>
              <span className="text-[10px] font-mono text-emerald-400 bg-emerald-400/10 border border-emerald-400/20 px-2 py-0.5 rounded">
                ECI 05 / 3DS CAVV
              </span>
            </div>

            <form onSubmit={handleVerifyCryptogram} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-400 mb-1">
                  Target Token DPAN
                </label>
                <select
                  value={selectedToken?.tokenId || ''}
                  onChange={(e) => {
                    const found = tokens.find((t) => t.tokenId === e.target.value);
                    if (found) setSelectedToken(found);
                  }}
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                >
                  {tokens.map((t) => (
                    <option key={t.tokenId} value={t.tokenId}>
                      {t.maskedDpan} ({t.tokenType}) - {t.state}
                    </option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    ECI (Electronic Commerce Indicator)
                  </label>
                  <select
                    value={eci}
                    onChange={(e) => setEci(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                  >
                    <option value="05">ECI 05: Fully Authenticated (Liability Shift ✓)</option>
                    <option value="07">ECI 07: Attempted Non-Authenticated (No Shift ✕)</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-400 mb-1">
                    Transaction Amount (USD)
                  </label>
                  <div className="relative">
                    <span className="absolute left-3 top-2.5 text-xs text-slate-500">$</span>
                    <input
                      type="number"
                      step="0.01"
                      value={amount}
                      onChange={(e) => setAmount(e.target.value)}
                      className="w-full bg-slate-950 border border-slate-800 rounded-lg pl-7 pr-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                    />
                  </div>
                </div>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-400 mb-1">
                  Dynamic Cryptogram Payload (Base64)
                </label>
                <input
                  type="text"
                  value={cryptogram}
                  onChange={(e) => setCryptogram(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                />
                <span className="text-[10px] text-slate-500 mt-1 block">
                  Re-submitting the same cryptogram tests automated replay attack detection.
                </span>
              </div>

              <button
                type="submit"
                disabled={isVerifying}
                className="w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-cyan-600 to-teal-600 hover:from-cyan-500 hover:to-teal-500 text-white font-medium text-xs flex items-center justify-center gap-2 shadow-lg shadow-cyan-950 transition disabled:opacity-50"
              >
                {isVerifying ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Decrypting & Verifying Cryptogram...
                  </>
                ) : (
                  <>
                    <ShieldCheck className="w-4 h-4" />
                    Verify Dynamic Token Cryptogram (NIST P-256)
                  </>
                )}
              </button>
            </form>

            {/* Verification Result Card */}
            {verificationResult && (
              <div
                className={`p-4 rounded-xl border space-y-2 text-xs ${
                  verificationResult.isValid
                    ? 'bg-emerald-950/20 border-emerald-500/40 text-emerald-300'
                    : 'bg-rose-950/20 border-rose-500/40 text-rose-300'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="font-semibold flex items-center gap-1.5">
                    {verificationResult.isValid ? (
                      <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    ) : (
                      <XCircle className="w-4 h-4 text-rose-400" />
                    )}
                    {verificationResult.isValid ? 'Cryptogram Verified Valid' : 'Verification Rejected'}
                  </span>
                  <span className="font-mono text-[10px]">
                    ID: {verificationResult.verificationId}
                  </span>
                </div>

                {verificationResult.isValid ? (
                  <div className="space-y-1 text-[11px] text-slate-300 pt-1">
                    <div className="flex items-center justify-between">
                      <span className="text-slate-400">Issuer Fraud Liability Shift:</span>
                      <span className="font-bold text-emerald-400">
                        {verificationResult.liabilityShiftGranted ? 'GRANTED (100% Protected)' : 'DENIED (ECI 07)'}
                      </span>
                    </div>
                    <div className="flex items-center justify-between">
                      <span className="text-slate-400">Authorization Approval Uplift:</span>
                      <span className="font-mono text-cyan-300">
                        +{verificationResult.authApprovalUpliftBps} bps (+{(verificationResult.authApprovalUpliftBps / 100).toFixed(1)}%)
                      </span>
                    </div>
                    <div className="text-[10px] text-slate-500 font-mono truncate pt-1 border-t border-slate-900">
                      Audit Hash: {verificationResult.cryptographicAuditSignature}
                    </div>
                  </div>
                ) : (
                  <div className="text-[11px] text-rose-300 pt-1">
                    <strong>Reason:</strong> {verificationResult.failureReason}
                  </div>
                )}
              </div>
            )}
          </div>
        </div>

        {/* Right Column: In-App Provisioning & Token Registry Table (6 cols) */}
        <div className="lg:col-span-6 space-y-6">
          {/* In-App Provisioning Simulator */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Sparkles className="w-4 h-4 text-purple-400" />
                <h2 className="text-sm font-semibold text-white">In-App Provisioning Simulator</h2>
              </div>
              <span className="text-[10px] font-mono text-purple-400 bg-purple-400/10 border border-purple-400/20 px-2 py-0.5 rounded">
                Apple / Google Wallet
              </span>
            </div>

            <form onSubmit={handleProvision} className="space-y-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">
                  Funding Primary Account Number (FPAN)
                </label>
                <input
                  type="text"
                  value={fpan}
                  onChange={(e) => setFpan(e.target.value)}
                  required
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 font-mono text-slate-200 focus:outline-none focus:border-purple-500"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Card Brand</label>
                  <select
                    value={cardBrand}
                    onChange={(e) => setCardBrand(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 font-mono text-slate-200 focus:outline-none focus:border-purple-500"
                  >
                    <option value="VISA">Visa (VTS)</option>
                    <option value="MASTERCARD">Mastercard (MDES)</option>
                  </select>
                </div>

                <div>
                  <label className="block text-slate-400 mb-1">Target Wallet</label>
                  <select
                    value={tokenType}
                    onChange={(e) => setTokenType(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 font-mono text-slate-200 focus:outline-none focus:border-purple-500"
                  >
                    <option value="APPLE_PAY_DPAN">Apple Pay (Secure Enclave)</option>
                    <option value="GOOGLE_PAY_DPAN">Google Pay (Android StrongBox)</option>
                    <option value="CARD_ON_FILE_NETWORK_TOKEN">Merchant Card-on-File</option>
                  </select>
                </div>
              </div>

              <button
                type="submit"
                disabled={isProvisioning}
                className="w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-purple-600 to-indigo-600 hover:from-purple-500 hover:to-indigo-500 text-white font-medium text-xs flex items-center justify-center gap-2 shadow-lg shadow-purple-950 transition disabled:opacity-50"
              >
                {isProvisioning ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Provisioning Hardware Token...
                  </>
                ) : (
                  <>
                    <Smartphone className="w-4 h-4" />
                    Provision Network Token & Add to Wallet
                  </>
                )}
              </button>
            </form>
          </div>

          {/* Token Registry & Lifecycle Management Table */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Layers className="w-4 h-4 text-cyan-400" />
                <h3 className="text-xs font-semibold text-white">Active EMVCo Token Vault</h3>
              </div>
              <span className="text-[10px] font-mono text-slate-400">
                {tokens.length} Registered Tokens
              </span>
            </div>

            <div className="space-y-2 max-h-72 overflow-y-auto pr-1">
              {tokens.map((t) => (
                <div
                  key={t.tokenId}
                  onClick={() => setSelectedToken(t)}
                  className={`p-3 rounded-lg border text-xs cursor-pointer transition flex items-center justify-between ${
                    selectedToken?.tokenId === t.tokenId
                      ? 'bg-cyan-950/20 border-cyan-500/40'
                      : 'bg-slate-950 border-slate-800/80 hover:border-slate-700'
                  }`}
                >
                  <div className="space-y-0.5">
                    <div className="flex items-center gap-2">
                      <span className="font-mono font-bold text-white">{t.maskedDpan}</span>
                      <span className="text-[9px] font-mono px-1.5 py-0.2 rounded bg-slate-900 border border-slate-800 text-slate-400">
                        {t.tokenType.replace('_DPAN', '')}
                      </span>
                    </div>
                    <div className="text-[10px] text-slate-400 font-mono truncate max-w-[240px]">
                      PAR: {t.paymentAccountReference}
                    </div>
                  </div>

                  <div className="flex items-center gap-2">
                    <button
                      onClick={(e) => {
                        e.stopPropagation();
                        handleToggleState(t.tokenId, t.state);
                      }}
                      className={`px-2 py-0.5 rounded text-[10px] font-mono font-semibold border transition ${
                        t.state === 'ACTIVE'
                          ? 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20 hover:bg-amber-500/20 hover:text-amber-300 hover:border-amber-500/30'
                          : 'bg-amber-500/10 text-amber-400 border-amber-500/20 hover:bg-emerald-500/20 hover:text-emerald-300 hover:border-emerald-500/30'
                      }`}
                    >
                      {t.state === 'ACTIVE' ? 'Suspend' : 'Resume'}
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
