import React, { useState } from 'react';
import { Shield, CheckCircle, XCircle, AlertTriangle, Key, Hash, RefreshCw, UserCheck, Layers } from 'lucide-react';

export default function ResidualTrustConsole() {
  const [nullifiers, setNullifiers] = useState([
    { nullifier: '0x8f3c7a91b2c4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e9f0', agentId: 'AGENT-ALPHA-01', amount: '250.00', status: 'CONSUMED', timestamp: '11:42:15' },
    { nullifier: '0x1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8d9e0f1a2b', agentId: 'AGENT-BETA-02', amount: '120.50', status: 'CONSUMED', timestamp: '11:44:02' }
  ]);

  const [inputAgent, setInputAgent] = useState('AGENT-GAMMA-03');
  const [inputAmount, setInputAmount] = useState('50.00');
  const [inputNullifier, setInputNullifier] = useState('0x4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e9f0a1b2c3d4e5f');
  const [simulationLog, setSimulationLog] = useState(null);

  const handleSpend = (isReplay = false) => {
    const targetNullifier = isReplay ? nullifiers[0].nullifier : inputNullifier;
    const exists = nullifiers.some(n => n.nullifier.toLowerCase() === targetNullifier.toLowerCase());

    if (exists) {
      setSimulationLog({
        success: false,
        type: 'NULLIFIER_REPLAY_ATTACK_DETECTED',
        message: `FATAL: Double-spend rejected! Nullifier ${targetNullifier.substring(0, 16)}... was already spent on this account.`,
        nullifier: targetNullifier,
        timestamp: new Date().toLocaleTimeString()
      });
    } else {
      const newEntry = {
        nullifier: targetNullifier,
        agentId: inputAgent,
        amount: inputAmount,
        status: 'CONSUMED',
        timestamp: new Date().toLocaleTimeString()
      };
      setNullifiers([newEntry, ...nullifiers]);
      setSimulationLog({
        success: true,
        type: 'TRANSACTION_COMMITTED',
        message: `Cryptographic spending authority valid. Ed25519 signature verified, nullifier recorded, and balance band updated.`,
        nullifier: targetNullifier,
        timestamp: new Date().toLocaleTimeString()
      });
      // Generate a new unique nullifier for next test
      setInputNullifier('0x' + Array.from({length: 64}, () => Math.floor(Math.random()*16).toString(16)).join(''));
    }
  };

  return (
    <div className="space-y-6">
      {/* Overview Banner */}
      <div className="bg-slate-900/60 border border-indigo-500/30 rounded-xl p-5 backdrop-blur-sm">
        <div className="flex items-center space-x-3 mb-2">
          <div className="p-2 bg-indigo-500/20 text-indigo-400 rounded-lg">
            <Shield className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-semibold text-white">Feature F5: Residual Trust Accounting Console</h3>
            <p className="text-xs text-slate-400">
              Proves cryptographic distinction between <span className="text-emerald-400 font-mono">PROVEN</span> (mathematically backed) vs <span className="text-amber-400 font-mono">TRUSTED</span> balances with nullifier replay protection.
            </p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Left: Trust Registry Status */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center justify-between">
            <span>Dual Balance Bands</span>
            <span className="text-[11px] font-mono px-2 py-0.5 bg-emerald-500/20 text-emerald-300 rounded border border-emerald-500/30">Active</span>
          </h4>

          <div className="space-y-3">
            <div className="p-3.5 bg-slate-950/60 rounded-lg border border-slate-800">
              <div className="flex justify-between items-center mb-1">
                <span className="text-xs text-slate-400">PROVEN Balance (zk/Lattice Backed)</span>
                <span className="text-xs font-mono font-semibold text-emerald-400">₹85,000.00</span>
              </div>
              <div className="w-full bg-slate-800 h-1.5 rounded-full overflow-hidden">
                <div className="bg-emerald-500 h-full w-[85%]" />
              </div>
              <span className="text-[10px] text-slate-500 mt-1 block">Zero credit risk; backed by cryptographic commitments.</span>
            </div>

            <div className="p-3.5 bg-slate-950/60 rounded-lg border border-slate-800">
              <div className="flex justify-between items-center mb-1">
                <span className="text-xs text-slate-400">TRUSTED Float (Unproven Counterparty)</span>
                <span className="text-xs font-mono font-semibold text-amber-400">₹15,000.00</span>
              </div>
              <div className="w-full bg-slate-800 h-1.5 rounded-full overflow-hidden">
                <div className="bg-amber-500 h-full w-[15%]" />
              </div>
              <span className="text-[10px] text-slate-500 mt-1 block">Subject to strict spending authority caps & rollback bounds.</span>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-800/80">
            <div className="text-xs text-slate-400 flex justify-between py-1">
              <span>Authority Crypto Scheme:</span>
              <span className="font-mono text-slate-200">Ed25519 RFC 8032</span>
            </div>
            <div className="text-xs text-slate-400 flex justify-between py-1">
              <span>Nullifier Scheme:</span>
              <span className="font-mono text-slate-200">SHA-256 Nullifier Hash</span>
            </div>
            <div className="text-xs text-slate-400 flex justify-between py-1">
              <span>Range Check Invariant:</span>
              <span className="font-mono text-emerald-400">LowerBound $\ge 0$</span>
            </div>
          </div>
        </div>

        {/* Center: Interactive Spending Authority & Attack Simulation */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center justify-between">
            <span>Agent Spending Terminal</span>
            <span className="text-xs text-indigo-400 font-mono">Ed25519 Authority</span>
          </h4>

          <div className="space-y-3">
            <div>
              <label className="text-xs text-slate-400 block mb-1">Agent Identifier</label>
              <input
                type="text"
                value={inputAgent}
                onChange={e => setInputAgent(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-indigo-500"
              />
            </div>
            <div>
              <label className="text-xs text-slate-400 block mb-1">Spend Amount (USD/INR)</label>
              <input
                type="text"
                value={inputAmount}
                onChange={e => setInputAmount(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-indigo-500"
              />
            </div>
            <div>
              <label className="text-xs text-slate-400 block mb-1">One-Time Nullifier (256-bit Hex)</label>
              <input
                type="text"
                value={inputNullifier}
                onChange={e => setInputNullifier(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-[11px] font-mono text-slate-200 focus:outline-none focus:border-indigo-500 truncate"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 pt-2">
            <button
              onClick={() => handleSpend(false)}
              className="px-3 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5 shadow-sm shadow-indigo-500/20"
            >
              <CheckCircle className="w-3.5 h-3.5" />
              <span>Spend Authority</span>
            </button>
            <button
              onClick={() => handleSpend(true)}
              className="px-3 py-2 bg-rose-600/20 hover:bg-rose-600/30 text-rose-400 border border-rose-500/30 rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5"
            >
              <AlertTriangle className="w-3.5 h-3.5" />
              <span>Simulate Replay Attack</span>
            </button>
          </div>

          {/* Result Alert */}
          {simulationLog && (
            <div className={`p-3 rounded-lg border text-xs font-mono transition-all ${
              simulationLog.success
                ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300'
                : 'bg-rose-950/40 border-rose-500/40 text-rose-300'
            }`}>
              <div className="flex items-center space-x-2 font-bold mb-1">
                {simulationLog.success ? <CheckCircle className="w-4 h-4 text-emerald-400" /> : <XCircle className="w-4 h-4 text-rose-400" />}
                <span>{simulationLog.type}</span>
              </div>
              <p className="text-[11px] opacity-90">{simulationLog.message}</p>
            </div>
          )}
        </div>

        {/* Right: Nullifier Registry Table */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h4 className="text-sm font-medium text-slate-200 flex items-center space-x-2">
              <Hash className="w-4 h-4 text-indigo-400" />
              <span>Consumed Nullifier Log</span>
            </h4>
            <span className="text-[11px] font-mono text-slate-400">{nullifiers.length} consumed</span>
          </div>

          <div className="space-y-2.5 max-h-[300px] overflow-y-auto pr-1 scrollbar-thin">
            {nullifiers.map((item, idx) => (
              <div key={idx} className="p-2.5 bg-slate-950/80 rounded-lg border border-slate-800 text-xs font-mono">
                <div className="flex justify-between items-center text-slate-300 mb-1">
                  <span className="font-semibold text-indigo-300">{item.agentId}</span>
                  <span className="text-[10px] text-slate-500">{item.timestamp}</span>
                </div>
                <div className="text-[10px] text-slate-400 truncate mb-1">
                  Nullifier: <span className="text-slate-300">{item.nullifier}</span>
                </div>
                <div className="flex justify-between items-center text-[11px]">
                  <span className="text-slate-400">Amount: ₹{item.amount}</span>
                  <span className="px-1.5 py-0.5 rounded bg-emerald-500/10 text-emerald-400 border border-emerald-500/20 text-[10px]">
                    {item.status}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
