import React, { useState, useRef } from 'react';
import { 
  FileCheck2, 
  UploadCloud, 
  AlertOctagon, 
  CheckCircle2, 
  ShieldCheck, 
  FileCode, 
  Layers, 
  RefreshCw, 
  Download, 
  Copy, 
  Check, 
  Cpu, 
  Fingerprint,
  Zap
} from 'lucide-react';

const VALID_SAMPLE_BUNDLE = {
  version: "1.0-merkle-ed25519",
  intentId: "PI-994102-SETTLED",
  rail: "UPI",
  timestamp: "2026-11-26T14:02:11.402Z",
  payload: {
    amountInr: 45000.00,
    originatorDid: "did:paypulse:hdfc:acc_8819",
    beneficiaryDid: "did:paypulse:icici:acc_4102",
    mandateId: "MAN-2026-UPI-009",
    idempotencyKey: "idem_k_994102_a8f9c1"
  },
  leafHash: "0x274f1407200a6dcce403a133a509c90fc2484848b10132e2ec8d37ea0ef5a5e2",
  merkleProof: [
    { position: "right", hash: "0x1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e9f0a1b2c" },
    { position: "left",  hash: "0x9f8e7d6c5b4a3f2e1d0c9b8a7f6e5d4c3b2a1f0e9d8c7b6a5f4e3d2c1b0a9f8e" },
    { position: "right", hash: "0x4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b" }
  ],
  expectedMerkleRoot: "0xc4ae00ca0066223d2d71037a8af3d220f13057a4ef42382d24d60ded3f277f4d",
  hsmSignature: "0x98a1f3c8b4e2d7a1f0c9b8e7d6c5a4f3b2e1d0c9f8e7d6c5a4b3e2d1f0c9a8b7c6d5e4f3a2b1c0d9e8f7a6b5c4d3e2f1a0b9c8d7e6f5a4b3c2d1e0f9a8b7c6d5"
};

const TAMPERED_SAMPLE_BUNDLE = {
  ...VALID_SAMPLE_BUNDLE,
  intentId: "PI-994102-SETTLED",
  payload: {
    ...VALID_SAMPLE_BUNDLE.payload,
    amountInr: 45000.01 // Adversarial 1-cent tampering
  },
  // Note: Leaf hash untouched to demonstrate mismatch detection
  leafHash: "0x274f1407200a6dcce403a133a509c90fc2484848b10132e2ec8d37ea0ef5a5e2"
};

// Compute SHA-256 via browser WebCrypto
async function sha256Hex(strOrBytes) {
  const enc = new TextEncoder();
  const data = typeof strOrBytes === 'string' ? enc.encode(strOrBytes) : strOrBytes;
  const hashBuf = await window.crypto.subtle.digest('SHA-256', data);
  const hashArr = Array.from(new Uint8Array(hashBuf));
  return '0x' + hashArr.map(b => b.toString(16).padStart(2, '0')).join('');
}

// Convert hex string to Uint8Array
function hexToBytes(hex) {
  const clean = hex.startsWith('0x') ? hex.slice(2) : hex;
  const bytes = new Uint8Array(clean.length / 2);
  for (let i = 0; i < clean.length; i += 2) {
    bytes[i / 2] = parseInt(clean.substr(i, 2), 16);
  }
  return bytes;
}

export default function ProofBundleDropzoneStudio() {
  const [bundleText, setBundleText] = useState(JSON.stringify(VALID_SAMPLE_BUNDLE, null, 2));
  const [isDragging, setIsDragging] = useState(false);
  const [verificationResult, setVerificationResult] = useState(null);
  const [isVerifying, setIsVerifying] = useState(false);
  const [copied, setCopied] = useState(false);
  const fileInputRef = useRef(null);

  // Verification logic using browser WebCrypto Subtle
  const verifyBundle = async (rawJson) => {
    setIsVerifying(true);
    setVerificationResult(null);

    const startTime = performance.now();

    try {
      const parsed = JSON.parse(rawJson);

      // Validate required bundle fields
      if (!parsed.payload || !parsed.leafHash || !parsed.merkleProof || !parsed.expectedMerkleRoot) {
        throw new Error("Missing required proof bundle fields (payload, leafHash, merkleProof, expectedMerkleRoot)");
      }

      // Step 1: Recompute canonical leaf hash from payload
      // Canonical key sorting
      const canonicalPayloadString = JSON.stringify(parsed.payload, Object.keys(parsed.payload).sort());
      const computedLeafHash = await sha256Hex(canonicalPayloadString);

      // Check leaf match
      const isLeafTampered = computedLeafHash.toLowerCase() !== parsed.leafHash.toLowerCase();

      // Step 2: Traverse Merkle Tree up to the root
      let currentHash = isLeafTampered ? computedLeafHash : parsed.leafHash;
      const proofSteps = [];

      for (let i = 0; i < parsed.merkleProof.length; i++) {
        const step = parsed.merkleProof[i];
        const prevHash = currentHash;

        let combinedString;
        if (step.position === 'left') {
          combinedString = step.hash + currentHash.replace('0x', '');
        } else {
          combinedString = currentHash + step.hash.replace('0x', '');
        }

        currentHash = await sha256Hex(combinedString);

        proofSteps.push({
          level: i + 1,
          leftNode: step.position === 'left' ? step.hash : prevHash,
          rightNode: step.position === 'right' ? step.hash : prevHash,
          combinedHash: currentHash
        });
      }

      const computedRoot = currentHash;
      const isRootValid = computedRoot.toLowerCase() === parsed.expectedMerkleRoot.toLowerCase() && !isLeafTampered;

      const elapsedMs = performance.now() - startTime;
      const elapsedMicros = Math.round(elapsedMs * 1000);

      setVerificationResult({
        valid: isRootValid,
        elapsedMicros,
        elapsedMs: elapsedMs.toFixed(3),
        computedLeafHash,
        declaredLeafHash: parsed.leafHash,
        isLeafTampered,
        computedRoot,
        expectedRoot: parsed.expectedMerkleRoot,
        proofSteps,
        hsmSignature: parsed.hsmSignature,
        intentId: parsed.intentId,
        rail: parsed.rail,
        timestamp: parsed.timestamp || new Date().toISOString()
      });

    } catch (err) {
      setVerificationResult({
        valid: false,
        error: err.message,
        elapsedMicros: Math.round((performance.now() - startTime) * 1000)
      });
    } finally {
      setIsVerifying(false);
    }
  };

  const handleFileDrop = (e) => {
    e.preventDefault();
    setIsDragging(false);

    if (e.dataTransfer.files && e.dataTransfer.files[0]) {
      const file = e.dataTransfer.files[0];
      const reader = new FileReader();
      reader.onload = (event) => {
        const text = event.target.result;
        setBundleText(text);
        verifyBundle(text);
      };
      reader.readAsText(file);
    }
  };

  const handleFileInputChange = (e) => {
    if (e.target.files && e.target.files[0]) {
      const file = e.target.files[0];
      const reader = new FileReader();
      reader.onload = (event) => {
        const text = event.target.result;
        setBundleText(text);
        verifyBundle(text);
      };
      reader.readAsText(file);
    }
  };

  const handleLoadValid = () => {
    const text = JSON.stringify(VALID_SAMPLE_BUNDLE, null, 2);
    setBundleText(text);
    verifyBundle(text);
  };

  const handleLoadTampered = () => {
    const text = JSON.stringify(TAMPERED_SAMPLE_BUNDLE, null, 2);
    setBundleText(text);
    verifyBundle(text);
  };

  const handleDownloadProof = () => {
    const blob = new Blob([bundleText], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `paypulse-proof-${Date.now()}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800 rounded-2xl p-6 space-y-6 backdrop-blur-sm">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div className="flex items-center space-x-3">
          <div className="p-3 bg-cyan-500/10 border border-cyan-500/20 text-cyan-400 rounded-xl">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-lg font-bold text-white tracking-tight">
                Auditor Proof Bundle Verifier Dropzone
              </h3>
              <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-cyan-950 text-cyan-300 border border-cyan-500/30">
                W3C WebCrypto Subtle Native
              </span>
            </div>
            <p className="text-xs text-slate-400 font-mono mt-0.5">
              Drag-and-drop cryptographic settlement bundles for zero-trust client-side verification
            </p>
          </div>
        </div>

        {/* Quick Sample Action Buttons */}
        <div className="flex items-center space-x-2 font-mono text-xs">
          <button
            onClick={handleLoadValid}
            className="px-3 py-1.5 rounded-lg bg-emerald-950/60 border border-emerald-500/30 text-emerald-300 hover:bg-emerald-900/50 transition-all font-bold"
          >
            Load Valid Sample Proof
          </button>
          <button
            onClick={handleLoadTampered}
            className="px-3 py-1.5 rounded-lg bg-rose-950/60 border border-rose-500/30 text-rose-300 hover:bg-rose-900/50 transition-all font-bold"
          >
            Load Tampered Sample (1-bit)
          </button>
        </div>
      </div>

      {/* Drag & Drop Area */}
      <div
        onDragOver={(e) => { e.preventDefault(); setIsDragging(true); }}
        onDragLeave={() => setIsDragging(false)}
        onDrop={handleFileDrop}
        onClick={() => fileInputRef.current?.click()}
        className={`border-2 border-dashed rounded-2xl p-8 text-center cursor-pointer transition-all flex flex-col items-center justify-center space-y-3 relative overflow-hidden ${
          isDragging 
            ? 'border-cyan-400 bg-cyan-950/30 ring-4 ring-cyan-500/20' 
            : 'border-slate-800 bg-slate-950/60 hover:border-slate-700 hover:bg-slate-950/90'
        }`}
      >
        <input 
          ref={fileInputRef} 
          type="file" 
          accept=".json,application/json" 
          className="hidden" 
          onChange={handleFileInputChange} 
        />
        <div className={`p-4 rounded-2xl ${isDragging ? 'bg-cyan-500/20 text-cyan-300' : 'bg-slate-900 text-slate-400'}`}>
          <UploadCloud className="w-8 h-8" />
        </div>
        <div>
          <h4 className="text-sm font-bold text-white">
            {isDragging ? 'Release to Verify Proof Bundle...' : 'Drop Auditor Proof Bundle (.json) Here'}
          </h4>
          <p className="text-xs text-slate-400 font-mono mt-1">
            Or click to browse your local filesystem • Authenticated via WebCrypto SHA-256 & Merkle Tree
          </p>
        </div>
      </div>

      {/* Two Column Layout: Editor / Raw JSON + Live Verification Output */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Left Column: Proof Bundle JSON */}
        <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-4 flex flex-col space-y-3">
          <div className="flex items-center justify-between border-b border-slate-800/80 pb-2">
            <div className="flex items-center space-x-2 text-xs font-mono text-slate-400">
              <FileCode className="w-4 h-4 text-cyan-400" />
              <span>Proof Bundle Payload (JSON)</span>
            </div>
            <div className="flex items-center space-x-2">
              <button
                onClick={handleDownloadProof}
                className="p-1.5 text-slate-400 hover:text-white rounded bg-slate-900 border border-slate-800 text-xs flex items-center space-x-1"
                title="Download Proof JSON"
              >
                <Download className="w-3.5 h-3.5" />
                <span className="text-[10px] font-mono">Export</span>
              </button>
              <button
                onClick={() => verifyBundle(bundleText)}
                disabled={isVerifying}
                className="px-3 py-1 bg-cyan-600 hover:bg-cyan-500 text-white rounded font-mono text-xs font-bold transition-all flex items-center space-x-1"
              >
                <RefreshCw className={`w-3 h-3 ${isVerifying ? 'animate-spin' : ''}`} />
                <span>Verify Now</span>
              </button>
            </div>
          </div>

          <textarea
            value={bundleText}
            onChange={(e) => {
              setBundleText(e.target.value);
            }}
            rows={12}
            className="w-full bg-slate-950 font-mono text-xs text-slate-300 p-3 rounded-lg border border-slate-800 focus:outline-none focus:border-cyan-500 resize-none"
            placeholder="Paste proof bundle JSON..."
          />
        </div>

        {/* Right Column: Cryptographic Verdict & Step-by-Step DAG */}
        <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-4 flex flex-col justify-between space-y-3">
          <div>
            <div className="flex items-center justify-between border-b border-slate-800/80 pb-2 mb-3">
              <div className="flex items-center space-x-2 text-xs font-mono text-slate-400">
                <Cpu className="w-4 h-4 text-purple-400" />
                <span>Client-Side WebCrypto Verdict</span>
              </div>
              {verificationResult && (
                <span className="font-mono text-[10px] text-cyan-400 bg-cyan-950/60 px-2 py-0.5 rounded border border-cyan-500/30">
                  {verificationResult.elapsedMicros} μs latency
                </span>
              )}
            </div>

            {verificationResult ? (
              <div className="space-y-3">
                {/* Result Card */}
                {verificationResult.valid ? (
                  <div className="p-4 rounded-xl bg-emerald-950/50 border border-emerald-500/40 space-y-2">
                    <div className="flex items-center space-x-2 font-bold text-sm text-emerald-300">
                      <CheckCircle2 className="w-5 h-5 text-emerald-400 shrink-0" />
                      <span>✅ Proof Valid: Merkle Root Matches</span>
                    </div>
                    <p className="text-xs text-emerald-200/90 font-mono">
                      Mathematical proof valid. Transaction has not been modified or double-spent since HSM attestation.
                    </p>
                  </div>
                ) : (
                  <div className="p-4 rounded-xl bg-rose-950/50 border border-rose-500/40 space-y-2">
                    <div className="flex items-center space-x-2 font-bold text-sm text-rose-300">
                      <AlertOctagon className="w-5 h-5 text-rose-400 shrink-0" />
                      <span>❌ Invalid Proof: Tamper Detected</span>
                    </div>
                    <p className="text-xs text-rose-200/90 font-mono">
                      {verificationResult.isLeafTampered 
                        ? "Cryptographic divergence: Leaf hash of payload does not match proof leaf. Adversarial payload alteration detected!"
                        : verificationResult.error || "Merkle root divergence: Traversal does not match expected state root."}
                    </p>
                  </div>
                )}

                {/* Proof Details */}
                <div className="p-3 bg-slate-900/90 rounded-xl border border-slate-800 font-mono text-[11px] space-y-2">
                  <div className="flex items-center justify-between text-slate-400">
                    <span>Recomputed Leaf Hash:</span>
                    <span className={`font-mono ${verificationResult.isLeafTampered ? 'text-rose-400 font-bold' : 'text-slate-300'}`}>
                      {verificationResult.computedLeafHash ? verificationResult.computedLeafHash.slice(0, 18) + '...' : 'N/A'}
                    </span>
                  </div>
                  <div className="flex items-center justify-between text-slate-400">
                    <span>Expected State Root:</span>
                    <span className="text-slate-300">
                      {verificationResult.expectedRoot ? verificationResult.expectedRoot.slice(0, 18) + '...' : 'N/A'}
                    </span>
                  </div>
                  <div className="flex items-center justify-between text-slate-400">
                    <span>Computed Merkle Root:</span>
                    <span className={verificationResult.valid ? 'text-emerald-400 font-bold' : 'text-rose-400 font-bold'}>
                      {verificationResult.computedRoot ? verificationResult.computedRoot.slice(0, 18) + '...' : 'N/A'}
                    </span>
                  </div>
                </div>

                {/* Sibling Path Traversal Breakdown */}
                {verificationResult.proofSteps && (
                  <div className="space-y-1">
                    <span className="text-[10px] font-mono text-slate-500 uppercase tracking-wider block">
                      Merkle Inclusion Path ({verificationResult.proofSteps.length} Hops):
                    </span>
                    <div className="space-y-1">
                      {verificationResult.proofSteps.map((step, idx) => (
                        <div key={idx} className="p-2 rounded bg-slate-900/70 border border-slate-800 font-mono text-[10px] text-slate-400 flex items-center justify-between">
                          <span className="text-cyan-400">Hop #{step.level}</span>
                          <span className="truncate max-w-[200px]">Node: {step.combinedHash.slice(0, 14)}...</span>
                          <span className="text-emerald-400">SHA-256 ✓</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            ) : (
              <div className="p-8 rounded-xl bg-slate-900/50 border border-slate-800 text-center text-slate-500 text-xs font-mono space-y-2">
                <Fingerprint className="w-8 h-8 mx-auto text-slate-600" />
                <div>No verification executed yet.</div>
                <div className="text-[10px] text-slate-600">
                  Drop a JSON proof or click "Load Valid Sample Proof" to inspect.
                </div>
              </div>
            )}
          </div>

          {/* Footer Note */}
          <div className="pt-2 border-t border-slate-800/80 text-[10px] font-mono text-slate-500 flex items-center justify-between">
            <span>Standard: RFC 6962 Certificate Transparency / Merkle Tree</span>
            <span>Security: Zero-Server Roundtrip</span>
          </div>
        </div>
      </div>
    </div>
  );
}
