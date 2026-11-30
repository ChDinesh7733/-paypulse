import React, { useState } from 'react';
import { Cpu, Binary, CheckCircle2, XCircle, ShieldCheck, Database, RefreshCw, AlertTriangle, ArrowRight } from 'lucide-react';

export default function PostQuantumBatchExplorer() {
  const [batchSize, setBatchSize] = useState(100);
  const [selectedLeafIndex, setSelectedLeafIndex] = useState(2);
  const [isTampered, setIsTampered] = useState(false);
  const [verificationResult, setVerificationResult] = useState(null);

  const rawPqSignatureBytes = 3309;
  const classicalTotalBytes = batchSize * rawPqSignatureBytes;
  const amortizedBytesPerPayment = (rawPqSignatureBytes / batchSize).toFixed(2);
  const savingsPercent = (((classicalTotalBytes - rawPqSignatureBytes) / classicalTotalBytes) * 100).toFixed(1);

  // Mock Merkle Tree Root
  const merkleRootHex = '0x70703d85559d6130c37de32957bcffb656b181a08cd51bad1aa56591f3d1180e';
  const authorityPubKeyHex = '0xa73de338260e857ca29a005af533ce13d014a4977433f0a3e68808102de54923...';

  const mockLeaves = [
    { id: 'PAY-001', debtor: 'ACC-JPMC-901', creditor: 'ACC-VISA-104', amount: '1250.00', rail: 'FEDNOW', hash: '0x9d4a8b...' },
    { id: 'PAY-002', debtor: 'ACC-CITI-302', creditor: 'ACC-AMEX-505', amount: isTampered ? '9999.99' : '3750.50', rail: 'FEDNOW', hash: isTampered ? '0xBADF00D...' : '0xd30496...' },
    { id: 'PAY-003', debtor: 'ACC-BOFA-881', creditor: 'ACC-DISC-209', amount: '5000.00', rail: 'FEDNOW', hash: '0x1c2e3f...' },
    { id: 'PAY-004', debtor: 'ACC-WELLS-112', creditor: 'ACC-BARC-774', amount: '820.00', rail: 'ACH', hash: '0x8f3c7a...' }
  ];

  const handleVerifyInclusion = () => {
    if (isTampered) {
      setVerificationResult({
        validInclusion: false,
        validPqSignature: true,
        overallSettlementValid: false,
        message: 'REJECTED: Recomputed leaf hash does not match Merkle audit path to root 0x70703d... Amount was tampered!'
      });
    } else {
      setVerificationResult({
        validInclusion: true,
        validPqSignature: true,
        overallSettlementValid: true,
        message: 'VERIFIED: Merkle inclusion audit path valid, and NIST FIPS 204 ML-DSA-65 post-quantum root signature verified.'
      });
    }
  };

  return (
    <div className="space-y-6">
      {/* Overview Banner */}
      <div className="bg-slate-900/60 border border-blue-500/30 rounded-xl p-5 backdrop-blur-sm">
        <div className="flex items-center space-x-3 mb-2">
          <div className="p-2 bg-blue-500/20 text-blue-400 rounded-lg">
            <Cpu className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-semibold text-white">Feature F2: Post-Quantum Batch Aggregation & ML-DSA-65 Explorer</h3>
            <p className="text-xs text-slate-400">
              Aggregates payment transactions into binary Merkle trees and signs the root using NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3) lattice signatures.
            </p>
          </div>
        </div>
      </div>

      {/* Signature Amortization Economics Interactive Card */}
      <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5">
        <div className="flex flex-wrap justify-between items-center mb-4 gap-2">
          <div>
            <span className="text-xs font-semibold text-slate-200">Cryptographic Signature Amortization Math</span>
            <p className="text-[11px] text-slate-500">Compare individual post-quantum lattice signatures against Merkle root batching.</p>
          </div>
          <div className="flex items-center space-x-2">
            <span className="text-xs font-mono text-slate-400">Batch Size (N):</span>
            <span className="text-xs font-mono font-bold text-blue-400 px-2 py-0.5 bg-slate-950 rounded border border-slate-800">{batchSize} payments</span>
          </div>
        </div>

        <input
          type="range"
          min="2"
          max="200"
          value={batchSize}
          onChange={e => setBatchSize(Number(e.target.value))}
          className="w-full accent-blue-500 cursor-pointer h-1.5 bg-slate-800 rounded-lg mb-4"
        />

        <div className="grid grid-cols-1 md:grid-cols-4 gap-3 text-xs font-mono">
          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800">
            <span className="text-slate-500 text-[10px] block mb-1">Individual Classical Cost:</span>
            <span className="text-rose-400 font-bold">{(classicalTotalBytes / 1024).toFixed(1)} KB</span>
            <span className="text-[10px] text-slate-500 block mt-0.5">{batchSize} × 3,309 bytes</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800">
            <span className="text-slate-500 text-[10px] block mb-1">Merkle Batch Root Cost:</span>
            <span className="text-emerald-400 font-bold">3.31 KB</span>
            <span className="text-[10px] text-slate-500 block mt-0.5">Exactly 1 PQ Signature</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800">
            <span className="text-slate-500 text-[10px] block mb-1">Amortized Cost / Tx:</span>
            <span className="text-blue-400 font-bold">{amortizedBytesPerPayment} bytes</span>
            <span className="text-[10px] text-slate-500 block mt-0.5">3,309 / {batchSize}</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-blue-500/30 bg-blue-950/20">
            <span className="text-blue-300 text-[10px] block mb-1">Bandwidth Savings:</span>
            <span className="text-emerald-400 font-bold text-sm">+{savingsPercent}%</span>
            <span className="text-[10px] text-slate-400 block mt-0.5">Payload reduction</span>
          </div>
        </div>
      </div>

      {/* Merkle Tree & Inclusion Proof Inspection */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Left: Merkle Tree Leaves */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex justify-between items-center">
            <h4 className="text-sm font-medium text-slate-200 flex items-center space-x-2">
              <Binary className="w-4 h-4 text-blue-400" />
              <span>Batch Payment Leaves (FedNow / ACH)</span>
            </h4>
            <span className="text-[11px] font-mono text-slate-500">Root: {merkleRootHex.substring(0, 10)}...</span>
          </div>

          <div className="space-y-2.5">
            {mockLeaves.map((leaf, idx) => (
              <div
                key={leaf.id}
                onClick={() => setSelectedLeafIndex(idx)}
                className={`p-3 rounded-lg border cursor-pointer transition text-xs font-mono ${
                  selectedLeafIndex === idx
                    ? 'bg-blue-950/40 border-blue-500 text-blue-200 shadow-sm shadow-blue-500/20'
                    : 'bg-slate-950/60 border-slate-800 text-slate-400 hover:border-slate-700'
                }`}
              >
                <div className="flex justify-between items-center mb-1">
                  <span className="font-semibold text-slate-200">{leaf.id}</span>
                  <span className="text-[10px] px-1.5 py-0.5 rounded bg-slate-800 text-slate-300">{leaf.rail}</span>
                </div>
                <div className="flex justify-between text-[11px] text-slate-400">
                  <span>{leaf.debtor} → {leaf.creditor}</span>
                  <span className="font-bold text-slate-200">₹{leaf.amount}</span>
                </div>
              </div>
            ))}
          </div>

          <div className="pt-2 flex items-center justify-between border-t border-slate-800">
            <label className="flex items-center space-x-2 text-xs text-slate-300 cursor-pointer">
              <input
                type="checkbox"
                checked={isTampered}
                onChange={e => setIsTampered(e.target.checked)}
                className="rounded accent-rose-500"
              />
              <span className="text-rose-400 font-medium">Tamper PAY-002 amount (₹9999.99)</span>
            </label>
            <button
              onClick={handleVerifyInclusion}
              className="px-3 py-1.5 bg-blue-600 hover:bg-blue-500 text-white rounded-lg text-xs font-medium transition flex items-center space-x-1.5 shadow-sm shadow-blue-500/20"
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              <span>Verify Inclusion</span>
            </button>
          </div>
        </div>

        {/* Right: Inclusion Proof Verification Output */}
        <div className="bg-slate-900/40 border border-slate-800 rounded-xl p-5 space-y-4">
          <h4 className="text-sm font-medium text-slate-200 flex items-center space-x-2">
            <Cpu className="w-4 h-4 text-blue-400" />
            <span>NIST FIPS 204 Verification Result</span>
          </h4>

          {verificationResult ? (
            <div className={`p-4 rounded-xl border text-xs font-mono space-y-2.5 ${
              verificationResult.overallSettlementValid
                ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-300'
                : 'bg-rose-950/40 border-rose-500/40 text-rose-300'
            }`}>
              <div className="flex items-center space-x-2 font-bold text-sm">
                {verificationResult.overallSettlementValid
                  ? <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                  : <XCircle className="w-5 h-5 text-rose-400" />}
                <span>{verificationResult.overallSettlementValid ? 'SETTLEMENT VERIFIED' : 'VERIFICATION FAILED'}</span>
              </div>
              <p className="opacity-90">{verificationResult.message}</p>
              <div className="pt-2 border-t border-slate-800/80 text-[10px] space-y-1 text-slate-400">
                <div>Algorithm: ML_DSA_65_FIPS_204 (Module-Lattice Digital Signature)</div>
                <div>Public Key Size: 1,952 bytes (NIST Level 3 Security)</div>
                <div>Inclusion Audit Path: Verified in $O(\log_2 N)$ steps</div>
              </div>
            </div>
          ) : (
            <div className="p-8 text-center text-slate-500 text-xs flex flex-col items-center justify-center space-y-2 border border-dashed border-slate-800 rounded-lg">
              <ShieldCheck className="w-8 h-8 opacity-40" />
              <span>Select a payment and click Verify Inclusion to validate the Merkle path and ML-DSA-65 signature.</span>
            </div>
          )}

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 text-[11px] font-mono text-slate-400">
            <span className="text-slate-500 block mb-1">Authority Public Key:</span>
            <span className="text-slate-300 break-all">{authorityPubKeyHex}</span>
          </div>
        </div>
      </div>
    </div>
  );
}
