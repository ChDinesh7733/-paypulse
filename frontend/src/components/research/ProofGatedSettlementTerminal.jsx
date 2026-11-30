import React, { useState } from 'react';
import { Lock, Unlock, CheckCircle, XCircle, Clock, Shield, Terminal, ArrowRight, RefreshCw } from 'lucide-react';

export default function ProofGatedSettlementTerminal() {
  const [escrowState, setEscrowState] = useState('LOCKED'); // LOCKED, PROOF_SUBMITTED, RELEASED, EXPIRED
  const [escrowAmount, setEscrowAmount] = useState('500.00');
  const [agentId, setAgentId] = useState('AI-AGENT-DEEPSEEK-01');
  const [salt, setSalt] = useState('0x9a8b7c6d5e4f3a2b1c0d');
  const [verificationKernelLog, setVerificationKernelLog] = useState(null);

  const commitmentHash = '0xe3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';

  const handleLock = () => {
    setEscrowState('LOCKED');
    setVerificationKernelLog({
      action: 'ESCROW_FUNDS_LOCKED',
      status: 'SUCCESS',
      message: `Locked ₹${escrowAmount} in smart escrow. Provider commitment ${commitmentHash.substring(0, 16)}... registered. Waiting for zk-SNARK proof.`,
      timestamp: new Date().toLocaleTimeString()
    });
  };

  const handleSubmitProof = (isValid = true) => {
    setEscrowState('PROOF_SUBMITTED');
    setTimeout(() => {
      if (isValid) {
        setEscrowState('RELEASED');
        setVerificationKernelLog({
          action: 'GROTH16_VERIFICATION_KERNEL_SUCCESS',
          status: 'SUCCESS',
          message: 'Groth16 pairing check e(A, B) = e(alpha, beta) * e(x, gamma) * e(C, delta) passed! Funds atomically released to compute provider.',
          pairingVerification: true,
          timestamp: new Date().toLocaleTimeString()
        });
      } else {
        setEscrowState('LOCKED');
        setVerificationKernelLog({
          action: 'GROTH16_VERIFICATION_KERNEL_FAILED',
          status: 'FAILED',
          message: 'Cryptographic pairing check failed: Proof element G1 point A does not satisfy QAP quadratic arithmetic program. Funds remain LOCKED.',
          pairingVerification: false,
          timestamp: new Date().toLocaleTimeString()
        });
      }
    }, 600);
  };

  const handleExpire = () => {
    setEscrowState('EXPIRED');
    setVerificationKernelLog({
      action: 'ESCROW_TTL_EXPIRED',
      status: 'REFUNDED',
      message: 'Escrow timeout window exceeded (3600s). Automated compensation refunded ₹500.00 to agent account with zero settlement fee.',
      timestamp: new Date().toLocaleTimeString()
    });
  };

  return (
    <div className="space-y-6">
      {/* Overview Banner */}
      <div className="bg-slate-900/60 border border-cyan-500/30 rounded-xl p-5 backdrop-blur-sm">
        <div className="flex items-center space-x-3 mb-2">
          <div className="p-2 bg-cyan-500/20 text-cyan-400 rounded-lg">
            <Lock className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-semibold text-white">Feature F1: Proof-Gated Atomic Settlement Terminal</h3>
            <p className="text-xs text-slate-400">
              Autonomous agent computation settlement. Payment unlocks if and only if a valid Groth16 zk-SNARK pairing proof verifies against the commitment.
            </p>
          </div>
        </div>
      </div>

      {/* Escrow State Pipeline */}
      <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5">
        <div className="flex justify-between items-center mb-4">
          <span className="text-xs font-semibold text-slate-300 uppercase tracking-wider">Escrow State Machine</span>
          <span className={`text-xs font-mono font-bold px-2.5 py-1 rounded-full border ${
            escrowState === 'RELEASED' ? 'bg-emerald-500/20 text-emerald-400 border-emerald-500/30' :
            escrowState === 'LOCKED' ? 'bg-amber-500/20 text-amber-400 border-amber-500/30' :
            escrowState === 'PROOF_SUBMITTED' ? 'bg-cyan-500/20 text-cyan-400 border-cyan-500/30' :
            'bg-rose-500/20 text-rose-400 border-rose-500/30'
          }`}>
            CURRENT: {escrowState}
          </span>
        </div>

        <div className="grid grid-cols-4 gap-2">
          {[
            { step: 'LOCKED', desc: 'Deposit in Escrow' },
            { step: 'PROOF_SUBMITTED', desc: 'Verifying zk-SNARK' },
            { step: 'RELEASED', desc: 'Funds Settled to Provider' },
            { step: 'EXPIRED', desc: 'Refunded to Agent' }
          ].map((item, idx) => {
            const isCurrent = escrowState === item.step;
            return (
              <div
                key={idx}
                className={`p-3 rounded-lg border text-center transition-all ${
                  isCurrent
                    ? 'bg-cyan-950/40 border-cyan-500 text-cyan-300 shadow-sm shadow-cyan-500/20'
                    : 'bg-slate-950/60 border-slate-800 text-slate-500'
                }`}
              >
                <div className="text-xs font-bold font-mono">{item.step}</div>
                <div className="text-[10px] opacity-80 mt-0.5">{item.desc}</div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Left: Commit-Reveal & Actions */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center justify-between">
            <span>Escrow Parameter Contracts</span>
            <span className="text-[11px] font-mono text-cyan-400">Groth16 BN254</span>
          </h4>

          <div className="space-y-3 text-xs font-mono">
            <div className="p-3 bg-slate-950 rounded-lg border border-slate-800">
              <span className="text-slate-500 block mb-1">Salted Input Commitment:</span>
              <span className="text-slate-300 break-all">{commitmentHash}</span>
            </div>
            <div className="p-3 bg-slate-950 rounded-lg border border-slate-800">
              <span className="text-slate-500 block mb-1">Compute Provider Verifying Key (VK):</span>
              <span className="text-cyan-300 break-all">vk_alpha_g1: 0x24a8f90b1... | vk_beta_g2: 0x88f1c3...</span>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 pt-2">
            <button
              onClick={() => handleSubmitProof(true)}
              className="py-2.5 px-3 bg-cyan-600 hover:bg-cyan-500 text-white rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5 shadow-sm shadow-cyan-500/20"
            >
              <CheckCircle className="w-3.5 h-3.5" />
              <span>Submit Valid zk Proof</span>
            </button>
            <button
              onClick={() => handleSubmitProof(false)}
              className="py-2.5 px-3 bg-rose-600/20 hover:bg-rose-600/30 text-rose-400 border border-rose-500/30 rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5"
            >
              <XCircle className="w-3.5 h-3.5" />
              <span>Submit Corrupted Proof</span>
            </button>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <button
              onClick={handleLock}
              className="py-2 px-3 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              <span>Reset & Lock Escrow</span>
            </button>
            <button
              onClick={handleExpire}
              className="py-2 px-3 bg-amber-600/20 hover:bg-amber-600/30 text-amber-400 border border-amber-500/30 rounded-lg text-xs font-medium transition flex items-center justify-center space-x-1.5"
            >
              <Clock className="w-3.5 h-3.5" />
              <span>Trigger TTL Expiry</span>
            </button>
          </div>
        </div>

        {/* Right: Verification Kernel Log */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center space-x-2">
            <Terminal className="w-4 h-4 text-cyan-400" />
            <span>zk-SNARK Verification Kernel Logs</span>
          </h4>

          {verificationKernelLog ? (
            <div className={`p-4 rounded-xl border text-xs font-mono space-y-2 ${
              verificationKernelLog.status === 'SUCCESS' ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300' :
              verificationKernelLog.status === 'REFUNDED' ? 'bg-amber-950/40 border-amber-500/40 text-amber-300' :
              'bg-rose-950/40 border-rose-500/40 text-rose-300'
            }`}>
              <div className="flex justify-between items-center font-bold text-sm">
                <span>{verificationKernelLog.action}</span>
                <span className="text-[10px] text-slate-400">{verificationKernelLog.timestamp}</span>
              </div>
              <p className="opacity-90">{verificationKernelLog.message}</p>
              <div className="pt-2 border-t border-slate-800/80 text-[10px] text-slate-400 space-y-0.5">
                <div>Curve: Alt-Bn128 / BN254 Pairing Friendly</div>
                <div>Proof Protocol: Groth16 (3 Group Elements: A in G1, B in G2, C in G1)</div>
                <div>Atomic Settlement Status: {verificationKernelLog.status}</div>
              </div>
            </div>
          ) : (
            <div className="p-8 text-center text-slate-500 text-xs flex flex-col items-center justify-center space-y-2 border border-dashed border-slate-800 rounded-lg">
              <Shield className="w-8 h-8 opacity-40" />
              <span>Submit a valid or corrupted proof to observe the Groth16 verification kernel.</span>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
