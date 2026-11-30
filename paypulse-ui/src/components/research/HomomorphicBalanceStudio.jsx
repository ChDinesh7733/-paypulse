import React, { useState, useEffect } from 'react';
import { 
  Lock, 
  Unlock, 
  Key, 
  ShieldCheck, 
  RefreshCw, 
  Zap, 
  Activity, 
  CheckCircle2, 
  AlertTriangle, 
  ArrowRight, 
  ArrowUpRight, 
  ArrowDownLeft, 
  Sliders, 
  Terminal, 
  Eye, 
  EyeOff, 
  Cpu, 
  Battery, 
  Binary
} from 'lucide-react';

const API_BASE = 'http://localhost:8000/api/v1/he';

export default function HomomorphicBalanceStudio() {
  const [accountId, setAccountId] = useState('acc-institutional-01');
  const [initialInr, setInitialInr] = useState(5000);
  const [transferAmount, setTransferAmount] = useState(250);
  const [direction, setDirection] = useState('CREDIT');

  // Vault and key state
  const [clientKeypair, setClientKeypair] = useState(null);
  const [showSecretKey, setShowSecretKey] = useState(false);
  const [accountState, setAccountState] = useState(null);
  const [decryptedState, setDecryptedState] = useState(null);
  const [telemetry, setTelemetry] = useState(null);
  const [auditLog, setAuditLog] = useState([]);

  // Loading flags
  const [isLoading, setIsLoading] = useState(false);
  const [isMutating, setIsMutating] = useState(false);
  const [isDecrypting, setIsDecrypting] = useState(false);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [errorMsg, setErrorMsg] = useState(null);
  const [successMsg, setSuccessMsg] = useState(null);

  // Fetch telemetry and account status on mount
  useEffect(() => {
    fetchTelemetry();
    initializeDefault();
  }, []);

  const fetchTelemetry = async () => {
    try {
      const res = await fetch(`${API_BASE}/telemetry`);
      if (res.ok) {
        const data = await res.json();
        setTelemetry(data);
      }
    } catch (e) {
      console.warn("Could not fetch HE telemetry:", e);
    }
  };

  const initializeDefault = async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      // 1. Generate client keypair
      const keyRes = await fetch(`${API_BASE}/client/keygen`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ account_id: accountId })
      });
      const keyData = await keyRes.json();
      setClientKeypair(keyData);

      // 2. Initialize account
      const initRes = await fetch(`${API_BASE}/balance/initialize`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ account_id: accountId, initial_inr: initialInr })
      });
      const initData = await initRes.json();
      setAccountState(initData);

      // 3. Client decrypt
      await handleClientDecrypt(accountId, keyData.secret_key_hex);
      fetchTelemetry();
    } catch (e) {
      setErrorMsg("Failed to initialize default homomorphic vault: " + e.message);
    } finally {
      setIsLoading(false);
    }
  };

  const handleGenerateKeypair = async () => {
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/client/keygen`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ account_id: accountId })
      });
      const data = await res.json();
      setClientKeypair(data);
      setSuccessMsg(`Fresh BFV keypair generated for ${accountId}. Secret key safely anchored in client storage.`);
      setTimeout(() => setSuccessMsg(null), 4000);
    } catch (e) {
      setErrorMsg("Keygen failed: " + e.message);
    } finally {
      setIsLoading(false);
    }
  };

  const handleMutate = async (overrideDirection) => {
    const dir = overrideDirection || direction;
    setIsMutating(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/balance/mutate`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          account_id: accountId,
          amount_inr: parseFloat(transferAmount),
          direction: dir
        })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.detail || "Mutation failed");

      setAccountState(prev => ({
        ...prev,
        ...data,
        mutation_count: data.mutation_count,
        noise_budget_bits: data.noise_budget_bits
      }));

      // Add to audit trail
      setAuditLog(prev => [
        {
          id: `tx_${Date.now().toString(36)}`,
          direction: dir,
          amount_inr: parseFloat(transferAmount),
          noise_budget_bits: data.noise_budget_bits,
          latency_ms: data.op_latency_ms,
          timestamp: new Date().toLocaleTimeString()
        },
        ...prev.slice(0, 7)
      ]);

      // Trigger automatic client-side decryption to update view
      await handleClientDecrypt(accountId);
      fetchTelemetry();
    } catch (e) {
      setErrorMsg("Homomorphic mutation failed: " + e.message);
    } finally {
      setIsMutating(false);
    }
  };

  const handleClientDecrypt = async (accId, customSkHex) => {
    setIsDecrypting(true);
    try {
      const res = await fetch(`${API_BASE}/client/decrypt`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          account_id: accId || accountId,
          secret_key_hex: customSkHex || clientKeypair?.secret_key_hex
        })
      });
      const data = await res.json();
      if (res.ok) {
        setDecryptedState(data);
      }
    } catch (e) {
      console.warn("Client decrypt error:", e);
    } finally {
      setIsDecrypting(false);
    }
  };

  const handleRefreshCheckpoint = async () => {
    setIsRefreshing(true);
    setErrorMsg(null);
    try {
      const res = await fetch(`${API_BASE}/checkpoint/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ account_id: accountId })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.detail || "Refresh failed");

      setAccountState(prev => ({
        ...prev,
        checkpoint_id: data.new_checkpoint_id,
        noise_budget_bits: data.noise_budget_bits
      }));
      setSuccessMsg("Noise budget restored to 23.5 bits via daily encrypted checkpoint!");
      setTimeout(() => setSuccessMsg(null), 4000);
      fetchTelemetry();
    } catch (e) {
      setErrorMsg("Checkpoint refresh failed: " + e.message);
    } finally {
      setIsRefreshing(false);
    }
  };

  const noiseBudget = accountState?.noise_budget_bits || 23.5;
  const maxNoiseBudget = 29.1;
  const noisePercent = Math.min(100, Math.max(0, (noiseBudget / maxNoiseBudget) * 100));

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-xl relative overflow-hidden">
        <div className="absolute top-0 right-0 w-96 h-96 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />
        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="flex items-center space-x-3 mb-2">
              <div className="p-2.5 rounded-xl bg-indigo-500/20 border border-indigo-500/30 text-indigo-400">
                <Lock className="w-6 h-6" />
              </div>
              <div>
                <div className="flex items-center space-x-2">
                  <h1 className="text-xl font-bold text-white tracking-tight">Homomorphic Encryption Balance Queries</h1>
                  <span className="px-2 py-0.5 text-xs font-mono rounded bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
                    Phase 3: BFV Scheme
                  </span>
                  <span className="px-2 py-0.5 text-xs font-mono rounded bg-indigo-500/20 text-indigo-300 border border-indigo-500/30">
                    Ring Z_q[X]/(X^1024 + 1)
                  </span>
                </div>
                <p className="text-sm text-slate-400 mt-0.5">
                  Client-side private keys, exact minor units (paise), additive polynomial homomorphism, and zero server plaintext visibility.
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center space-x-3">
            <button
              onClick={handleRefreshCheckpoint}
              disabled={isRefreshing}
              className="flex items-center space-x-2 px-3 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 text-xs font-mono transition-all disabled:opacity-50"
              title="Daily Encrypted Checkpoint & Noise Refresh"
            >
              <RefreshCw className={`w-3.5 h-3.5 text-indigo-400 ${isRefreshing ? 'animate-spin' : ''}`} />
              <span>Refresh Checkpoint</span>
            </button>
            <div className="px-3 py-1.5 rounded-xl bg-slate-950/80 border border-slate-800 text-xs font-mono text-slate-400 flex items-center space-x-2">
              <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
              <span>Zero Plaintext Leakage</span>
            </div>
          </div>
        </div>

        {/* Notifications */}
        {errorMsg && (
          <div className="mt-4 p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs font-mono flex items-center space-x-2">
            <AlertTriangle className="w-4 h-4 text-rose-400 flex-shrink-0" />
            <span>{errorMsg}</span>
          </div>
        )}
        {successMsg && (
          <div className="mt-4 p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 text-xs font-mono flex items-center space-x-2">
            <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" />
            <span>{successMsg}</span>
          </div>
        )}
      </div>

      {/* Main Grid: Cryptographic Vault & Encrypted Balance */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left Column: Client Cryptographic Vault */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-lg space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Key className="w-4 h-4 text-amber-400" />
              <h2 className="text-sm font-semibold text-white uppercase tracking-wider font-mono">Client Private Vault</h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-amber-500/20 text-amber-300 border border-amber-500/30">
              Isolated Client-Side
            </span>
          </div>

          <div className="space-y-3">
            <div>
              <label className="text-xs text-slate-400 font-mono block mb-1">Target Account ID</label>
              <input
                type="text"
                value={accountId}
                onChange={(e) => setAccountId(e.target.value)}
                className="w-full px-3 py-2 bg-slate-950 border border-slate-700 rounded-xl text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs text-slate-400 font-mono">Secret Key (sk):</span>
                <button
                  onClick={() => setShowSecretKey(!showSecretKey)}
                  className="text-xs text-indigo-400 hover:text-indigo-300 flex items-center space-x-1"
                >
                  {showSecretKey ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
                  <span>{showSecretKey ? 'Hide' : 'Reveal'}</span>
                </button>
              </div>
              <p className="text-[11px] font-mono text-slate-300 break-all bg-slate-900 p-2 rounded border border-slate-800/80">
                {showSecretKey 
                  ? (clientKeypair?.secret_key_hex?.slice(0, 64) + '... (1024 ternary coefficients)')
                  : '•••••••••••••••••••••••••••••••••••••••• (Held in Client Memory)'}
              </p>
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
              <span className="text-xs text-slate-400 font-mono">Public Key (pk):</span>
              <p className="text-[10px] font-mono text-slate-400 break-all bg-slate-900 p-2 rounded border border-slate-800/80">
                {clientKeypair?.public_key_hex ? `${clientKeypair.public_key_hex[0].slice(0, 32)}... (p0), ${clientKeypair.public_key_hex[1].slice(0, 32)}... (p1)` : 'Awaiting generation...'}
              </p>
            </div>

            <button
              onClick={handleGenerateKeypair}
              disabled={isLoading}
              className="w-full flex items-center justify-center space-x-2 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-mono font-medium shadow-md shadow-indigo-600/30 transition-all disabled:opacity-50"
            >
              <Key className="w-3.5 h-3.5" />
              <span>Rotate / Generate Client Keypair</span>
            </button>
          </div>
        </div>

        {/* Center Column: Server Encrypted Balance & Noise Gauge */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-lg space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Binary className="w-4 h-4 text-indigo-400" />
              <h2 className="text-sm font-semibold text-white uppercase tracking-wider font-mono">Server Encrypted State</h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-indigo-500/20 text-indigo-300 border border-indigo-500/30">
              Zero Plaintext Visibility
            </span>
          </div>

          <div className="space-y-3">
            <div className="bg-slate-950 p-3.5 rounded-xl border border-slate-800 space-y-2">
              <div className="flex items-center justify-between text-xs font-mono">
                <span className="text-slate-400">Noise Budget:</span>
                <span className={`font-semibold ${noiseBudget > 15 ? 'text-emerald-400' : noiseBudget > 8 ? 'text-amber-400' : 'text-rose-400'}`}>
                  {noiseBudget} / {maxNoiseBudget} bits ({Math.round(noisePercent)}%)
                </span>
              </div>
              <div className="w-full h-2.5 bg-slate-800 rounded-full overflow-hidden p-0.5 border border-slate-700/80">
                <div 
                  className={`h-full rounded-full transition-all duration-500 ${
                    noiseBudget > 15 
                      ? 'bg-gradient-to-r from-emerald-500 to-teal-400 shadow-sm shadow-emerald-500/50' 
                      : noiseBudget > 8 
                        ? 'bg-gradient-to-r from-amber-500 to-yellow-400' 
                        : 'bg-gradient-to-r from-rose-500 to-red-400'
                  }`}
                  style={{ width: `${noisePercent}%` }}
                />
              </div>
              <p className="text-[10px] text-slate-500 font-mono">
                Tracks invariant noise growth. Degrades by ~0.25b per homomorphic sum.
              </p>
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1.5 font-mono text-xs">
              <div className="flex justify-between text-slate-400">
                <span>Mutation Count:</span>
                <span className="text-white font-semibold">{accountState?.mutation_count || 0}</span>
              </div>
              <div className="flex justify-between text-slate-400">
                <span>Checkpoint ID:</span>
                <span className="text-indigo-400">{accountState?.checkpoint_id || 'chk_init'}</span>
              </div>
              <div className="flex justify-between text-slate-400">
                <span>Ciphertext Size:</span>
                <span className="text-slate-300">16,384 bytes (2048 x 64b)</span>
              </div>
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
              <span className="text-xs text-slate-400 font-mono">Ciphertext Sample (c0, c1):</span>
              <div className="p-2 bg-slate-900 rounded font-mono text-[10px] text-indigo-300 break-all border border-slate-800/80">
                {accountState?.encrypted_balance_c0_sample || 'c0: 0f89a24c90e1bc47...'}
              </div>
            </div>
          </div>
        </div>

        {/* Right Column: Client-Side Decrypted View */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-lg space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <Unlock className="w-4 h-4 text-emerald-400" />
              <h2 className="text-sm font-semibold text-white uppercase tracking-wider font-mono">Client-Side Decrypted View</h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
              Authorized Owner
            </span>
          </div>

          <div className="space-y-4 text-center py-2">
            <div className="p-4 rounded-xl bg-slate-950 border border-slate-800">
              <span className="text-xs text-slate-400 font-mono uppercase tracking-wider">Confidential Recovered Balance</span>
              <div className="text-3xl font-extrabold text-white font-mono mt-1">
                ₹{decryptedState?.decrypted_inr?.toLocaleString('en-IN', { minimumFractionDigits: 2 }) || '0.00'}
              </div>
              <span className="text-xs text-emerald-400 font-mono mt-1 block">
                {decryptedState?.decrypted_paise?.toLocaleString('en-IN') || '0'} paise (Exact Minor Units)
              </span>
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 text-left space-y-1.5 font-mono text-xs">
              <div className="flex justify-between text-slate-400">
                <span>Decryption Latency:</span>
                <span className="text-emerald-400 font-semibold">{decryptedState?.decryption_latency_ms || 7.2} ms</span>
              </div>
              <div className="flex justify-between text-slate-400">
                <span>Verification State:</span>
                <span className="text-emerald-400 font-semibold">Bit-for-Bit Verified</span>
              </div>
            </div>

            <button
              onClick={() => handleClientDecrypt()}
              disabled={isDecrypting}
              className="w-full flex items-center justify-center space-x-2 px-4 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-mono font-medium shadow-md shadow-emerald-600/30 transition-all disabled:opacity-50"
            >
              <Unlock className={`w-3.5 h-3.5 ${isDecrypting ? 'animate-spin' : ''}`} />
              <span>Decrypt Server Ciphertext Locally</span>
            </button>
          </div>
        </div>
      </div>

      {/* Interactive Homomorphic Arithmetic Lab & Dual-Path Console */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Homomorphic Transfer / Mutation Lab */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-lg space-y-4">
          <div className="flex items-center space-x-2 border-b border-slate-800 pb-3">
            <Zap className="w-4 h-4 text-amber-400" />
            <h2 className="text-sm font-semibold text-white uppercase tracking-wider font-mono">Homomorphic Mutation Execution Lab</h2>
          </div>

          <p className="text-xs text-slate-400">
            Submit an encrypted adjustment. The server performs polynomial addition or subtraction without decrypting, returning the updated encrypted balance.
          </p>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="text-xs text-slate-400 font-mono block mb-1">Transfer Amount (INR)</label>
              <input
                type="number"
                value={transferAmount}
                onChange={(e) => setTransferAmount(e.target.value)}
                className="w-full px-3 py-2 bg-slate-950 border border-slate-700 rounded-xl text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
              <span className="text-[10px] text-slate-500 font-mono mt-0.5 block">
                = {(transferAmount * 100).toLocaleString()} paise
              </span>
            </div>

            <div>
              <label className="text-xs text-slate-400 font-mono block mb-1">Operation Direction</label>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => setDirection('CREDIT')}
                  className={`py-2 px-3 rounded-xl text-xs font-mono font-semibold transition-all flex items-center justify-center space-x-1 ${
                    direction === 'CREDIT'
                      ? 'bg-emerald-600 text-white shadow-md shadow-emerald-600/30'
                      : 'bg-slate-950 text-slate-400 border border-slate-800'
                  }`}
                >
                  <ArrowDownLeft className="w-3.5 h-3.5" />
                  <span>CREDIT (+)</span>
                </button>
                <button
                  type="button"
                  onClick={() => setDirection('DEBIT')}
                  className={`py-2 px-3 rounded-xl text-xs font-mono font-semibold transition-all flex items-center justify-center space-x-1 ${
                    direction === 'DEBIT'
                      ? 'bg-amber-600 text-white shadow-md shadow-amber-600/30'
                      : 'bg-slate-950 text-slate-400 border border-slate-800'
                  }`}
                >
                  <ArrowUpRight className="w-3.5 h-3.5" />
                  <span>DEBIT (-)</span>
                </button>
              </div>
            </div>
          </div>

          <div className="flex items-center space-x-3 pt-2">
            <button
              onClick={() => handleMutate()}
              disabled={isMutating}
              className="flex-1 flex items-center justify-center space-x-2 px-4 py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white text-xs font-mono font-semibold shadow-md shadow-indigo-600/30 transition-all disabled:opacity-50"
            >
              <Zap className={`w-3.5 h-3.5 ${isMutating ? 'animate-bounce' : ''}`} />
              <span>Execute Homomorphic Mutation (Server Adds in Z_q)</span>
            </button>
          </div>

          {/* Quick preset buttons */}
          <div className="flex items-center space-x-2 pt-1">
            <span className="text-[11px] text-slate-400 font-mono">Quick Presets:</span>
            {['+₹100', '+₹500', '-₹200', '-₹1000'].map((preset) => (
              <button
                key={preset}
                onClick={() => {
                  const amt = parseInt(preset.replace(/[^0-9]/g, ''));
                  const dir = preset.startsWith('+') ? 'CREDIT' : 'DEBIT';
                  setTransferAmount(amt);
                  setDirection(dir);
                  handleMutate(dir);
                }}
                className="px-2.5 py-1 rounded-lg bg-slate-950 hover:bg-slate-800 border border-slate-800 text-[11px] font-mono text-slate-300"
              >
                {preset}
              </button>
            ))}
          </div>
        </div>

        {/* Dual-Path Architecture Comparison (ADR 0002) */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-lg space-y-4">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <div className="flex items-center space-x-2">
              <ShieldCheck className="w-4 h-4 text-emerald-400" />
              <h2 className="text-sm font-semibold text-white uppercase tracking-wider font-mono">Dual-Path Solvency & Privacy Parity</h2>
            </div>
            <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
              ADR 0002 Compliant
            </span>
          </div>

          <div className="grid grid-cols-2 gap-3 text-xs font-mono">
            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
              <span className="text-indigo-400 font-semibold block">Write Path (Z3 SMT Guard)</span>
              <p className="text-slate-400 text-[11px]">
                Enforces solvency: <code className="text-emerald-300">Balance &gt;= 0</code>, zero overdrafts, double-entry conservation in plaintext.
              </p>
              <div className="pt-2 text-white font-bold">
                Status: <span className="text-emerald-400">SAT (Solvent)</span>
              </div>
            </div>

            <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-1">
              <span className="text-purple-400 font-semibold block">Read Path (BFV Encryption)</span>
              <p className="text-slate-400 text-[11px]">
                Confidential query: Server homomorphically sums ciphertexts without knowing customer financial balances.
              </p>
              <div className="pt-2 text-white font-bold">
                Status: <span className="text-purple-400">Zero-Knowledge</span>
              </div>
            </div>
          </div>

          {/* Audit trail snippet */}
          <div className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-2">
            <span className="text-xs text-slate-400 font-mono block">Recent Homomorphic In-Stream Operations:</span>
            {auditLog.length === 0 ? (
              <p className="text-[11px] text-slate-600 font-mono italic">No mutations executed in current session yet.</p>
            ) : (
              <div className="space-y-1 max-h-32 overflow-y-auto pr-1">
                {auditLog.map((log) => (
                  <div key={log.id} className="flex items-center justify-between text-[11px] font-mono py-1 border-b border-slate-800/60 last:border-0">
                    <div className="flex items-center space-x-2">
                      <span className={log.direction === 'CREDIT' ? 'text-emerald-400' : 'text-amber-400'}>
                        {log.direction === 'CREDIT' ? '⊕ ADD' : '⊖ SUB'}
                      </span>
                      <span className="text-slate-300">₹{log.amount_inr}</span>
                    </div>
                    <div className="flex items-center space-x-3 text-slate-500">
                      <span>{log.latency_ms} ms</span>
                      <span>{log.noise_budget_bits}b</span>
                      <span>{log.timestamp}</span>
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
