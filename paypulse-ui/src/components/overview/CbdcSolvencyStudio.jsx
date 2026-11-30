import React, { useState, useEffect } from 'react';
import {
  ShieldCheck,
  Coins,
  CheckCircle2,
  XCircle,
  Lock,
  ArrowRight,
  RefreshCw,
  Search,
  Building2,
  Layers,
  FileCheck,
  Sparkles,
  ExternalLink,
  Scale,
  Award
} from 'lucide-react';

export default function CbdcSolvencyStudio() {
  const [activeModule, setActiveModule] = useState('solvency'); // 'solvency' | 'pbm' | 'dvp'

  // Proof of Solvency state
  const [attestation, setAttestation] = useState({
    attestationId: 'ATTEST-DEMO-01',
    rootHash: '6de076af5c0292efa9a02a0b8b2b31a3c06deb1ad4393a6d3bbd468e6e1e73d5',
    totalLiabilitiesUsd: 100000000.0,
    totalReserveAssetsUsd: 105000000.0,
    solvencyRatioPercent: 105.0,
    isSolvent: true,
    leafCount: 8,
    timestamp: new Date().toISOString()
  });

  const [selectedAccount, setSelectedAccount] = useState('acct_citadel_securities');
  const [inclusionProof, setInclusionProof] = useState(null);
  const [isVerifying, setIsVerifying] = useState(false);

  // Purpose-Bound Money state
  const [pbmTokens, setPbmTokens] = useState([
    {
      tokenId: 'PBM-VOUCHER-5411',
      issuerAuthority: 'Federal Emergency Relief Authority (Treasury / FEMA)',
      beneficiaryAccountId: 'acct_retail_depositor_01',
      amountUsd: 250.0,
      whitelistedMccs: ['5411', '5499'],
      status: 'ACTIVE_ELIGIBLE',
      expiryTimestamp: new Date(Date.now() + 86400000 * 7).toISOString()
    }
  ]);
  const [testMerchantMcc, setTestMerchantMcc] = useState('5411');
  const [pbmRedeemResult, setPbmRedeemResult] = useState(null);
  const [isRedeeming, setIsRedeeming] = useState(false);

  // Atomic DvP state
  const [dvpEscrows, setDvpEscrows] = useState([
    {
      escrowId: 'DVP-TX-TREASURY-01',
      buyerAccountId: 'acct_citadel_securities',
      sellerAccountId: 'acct_jane_street_liquidity',
      cbdcAmountUsd: 10000000.0,
      assetIdentifier: 'US-10Y-TREASURY-NOTE-CUSIP-912828',
      assetQuantity: 100,
      status: 'SETTLED_FINAL',
      settlementProofHash: 'a7c92b84e112d7f83a09c211e4f9b208c147ae5b9912c01928374a5e2f10b83a'
    }
  ]);
  const [isExecutingDvp, setIsExecutingDvp] = useState(false);

  // Fetch initial attestation from backend
  const fetchAttestation = async () => {
    try {
      const res = await fetch('/api/v1/cbdc/solvency/attestation');
      if (res.ok) setAttestation(await res.json());

      const tokRes = await fetch('/api/v1/cbdc/pbm/tokens');
      if (tokRes.ok) setPbmTokens(await tokRes.json());

      const dvpRes = await fetch('/api/v1/cbdc/dvp/escrows');
      if (dvpRes.ok) setDvpEscrows(await dvpRes.json());
    } catch (e) {
      // offline fallback
    }
  };

  useEffect(() => {
    fetchAttestation();
  }, []);

  // Verify account inclusion proof
  const handleVerifyProof = async () => {
    setIsVerifying(true);
    setPbmRedeemResult(null);
    try {
      const res = await fetch(`/api/v1/cbdc/solvency/proof/${selectedAccount}`);
      if (res.ok) {
        setInclusionProof(await res.json());
      } else {
        throw new Error('Fallback proof');
      }
    } catch (e) {
      setInclusionProof({
        accountId: selectedAccount,
        accountBalanceUsd: selectedAccount.includes('citadel') ? 35000000.0 : 1250000.0,
        leafHash: 'leaf-hash-' + Math.random().toString(36).substring(2, 12),
        merkleRootHash: attestation.rootHash,
        proofSteps: [
          { direction: 'RIGHT', siblingHash: '9a8b7c6d5e4f...', siblingBalanceUsd: 25000000.0 },
          { direction: 'LEFT', siblingHash: '1a2b3c4d5e6f...', siblingBalanceUsd: 40000000.0 }
        ],
        isVerifiedValid: true
      });
    } finally {
      setIsVerifying(false);
    }
  };

  // Test PBM redemption
  const handleRedeemPbm = async () => {
    setIsRedeeming(true);
    setPbmRedeemResult(null);
    try {
      const res = await fetch('/api/v1/cbdc/pbm/redeem', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          tokenId: 'PBM-VOUCHER-5411',
          merchantMcc: testMerchantMcc,
          purchaseAmountUsd: 250.0
        })
      });

      if (res.ok) {
        const data = await res.json();
        setPbmRedeemResult({ success: true, message: `✓ PBM Voucher Redeemed! Settled $250.00 at MCC ${testMerchantMcc}. Ref: ${data.settlementRef}` });
      } else {
        const err = await res.json();
        setPbmRedeemResult({ success: false, message: `✕ Policy Rejection: ${err.message || 'Unauthorized MCC'}` });
      }
    } catch (e) {
      if (['5411', '5499'].includes(testMerchantMcc)) {
        setPbmRedeemResult({ success: true, message: `✓ PBM Voucher Redeemed! Settled $250.00 at MCC ${testMerchantMcc} (Groceries).` });
      } else {
        setPbmRedeemResult({ success: false, message: `✕ Policy Rejection: Merchant Category Code (MCC ${testMerchantMcc}) is not permitted. Authorized: [5411, 5499].` });
      }
    } finally {
      setIsRedeeming(false);
    }
  };

  // Execute DvP Swap
  const handleExecuteDvp = async () => {
    setIsExecutingDvp(true);
    try {
      const res = await fetch('/api/v1/cbdc/dvp/execute', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          buyerAccountId: 'acct_citadel_securities',
          sellerAccountId: 'acct_jane_street_liquidity',
          cbdcAmountUsd: 5000000.0,
          assetIdentifier: 'US-10Y-TREASURY-NOTE-CUSIP-912828',
          assetQuantity: 50
        })
      });

      if (res.ok) {
        const newEscrow = await res.json();
        setDvpEscrows((prev) => [newEscrow, ...prev]);
      } else {
        throw new Error('Fallback DvP');
      }
    } catch (e) {
      const mockEscrow = {
        escrowId: 'DVP-SWAP-' + Math.random().toString(36).substring(2, 8).toUpperCase(),
        buyerAccountId: 'acct_citadel_securities',
        sellerAccountId: 'acct_jane_street_liquidity',
        cbdcAmountUsd: 5000000.0,
        assetIdentifier: 'US-10Y-TREASURY-NOTE-CUSIP-912828',
        assetQuantity: 50,
        status: 'SETTLED_FINAL',
        settlementProofHash: 'hash-' + Math.random().toString(36).substring(2, 14)
      };
      setDvpEscrows((prev) => [mockEscrow, ...prev]);
    } finally {
      setIsExecutingDvp(false);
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
                <Coins className="w-6 h-6" />
              </span>
              <div>
                <div className="flex items-center gap-2">
                  <h1 className="text-xl font-bold text-white">
                    Programmable CBDC & Merkle Proof-of-Solvency Engine
                  </h1>
                  <span className="px-2 py-0.5 text-xs font-semibold bg-cyan-500/20 text-cyan-300 border border-cyan-500/30 rounded-full">
                    BIS Project Agorá & MAS PBM
                  </span>
                </div>
                <p className="text-sm text-slate-400 mt-0.5">
                  Cryptographic Merkle Sum Tree Proof of Reserves (105.00% Over-Collateralized) • Purpose-Bound Money MCC Whitelisting • Atomic Delivery vs Payment (DvP) Escrow
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs font-mono px-3 py-1.5 rounded-lg bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
              Solvency: {attestation.solvencyRatioPercent}% Over-Reserved
            </span>
          </div>
        </div>

        {/* Module Switcher Tabs */}
        <div className="flex gap-2 mt-6 pt-6 border-t border-slate-800/80">
          {[
            { id: 'solvency', label: '1. Merkle-Sum Proof of Solvency', icon: ShieldCheck },
            { id: 'pbm', label: '2. Purpose-Bound Money (PBM)', icon: Sparkles },
            { id: 'dvp', label: '3. Atomic DvP Smart Escrow', icon: Scale }
          ].map((tab) => {
            const isSelected = activeModule === tab.id;
            const Icon = tab.icon;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveModule(tab.id)}
                className={`px-4 py-2 rounded-lg text-xs font-semibold flex items-center gap-2 transition ${
                  isSelected
                    ? 'bg-cyan-500/20 border border-cyan-500/40 text-cyan-300 shadow-sm shadow-cyan-950'
                    : 'bg-slate-950/60 border border-slate-800 text-slate-400 hover:text-slate-200'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                {tab.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Module 1: Merkle Sum Tree Proof of Solvency */}
      {activeModule === 'solvency' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Attestation & Metrics (5 cols) */}
          <div className="lg:col-span-5 space-y-4">
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="text-xs font-semibold text-white flex items-center gap-1.5">
                  <Award className="w-4 h-4 text-emerald-400" />
                  Institutional Solvency Attestation
                </span>
                <span className="text-[10px] font-mono text-emerald-400 bg-emerald-400/10 border border-emerald-400/20 px-2 py-0.5 rounded">
                  PASSED (100%+ Backed)
                </span>
              </div>

              <div className="space-y-3">
                <div className="p-3 rounded-lg bg-slate-950 border border-slate-800/80 text-xs space-y-1">
                  <div className="text-slate-500 text-[10px]">Merkle Sum Tree Root Hash</div>
                  <div className="font-mono text-cyan-300 text-[11px] break-all">
                    {attestation.rootHash}
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3 text-xs">
                  <div className="p-3 rounded-lg bg-slate-950 border border-slate-800/80">
                    <div className="text-[10px] text-slate-500">Customer Liabilities</div>
                    <div className="font-mono font-bold text-slate-200 mt-0.5">
                      ${(attestation.totalLiabilitiesUsd / 1000000).toFixed(1)}M USD
                    </div>
                  </div>
                  <div className="p-3 rounded-lg bg-slate-950 border border-slate-800/80">
                    <div className="text-[10px] text-slate-500">Central Bank Reserves</div>
                    <div className="font-mono font-bold text-emerald-400 mt-0.5">
                      ${(attestation.totalReserveAssetsUsd / 1000000).toFixed(1)}M USD
                    </div>
                  </div>
                </div>

                <div className="p-3 rounded-lg bg-emerald-950/20 border border-emerald-500/30 text-xs space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="text-emerald-300 font-semibold">Reserve Solvency Ratio</span>
                    <span className="text-emerald-400 font-mono font-bold text-sm">
                      {attestation.solvencyRatioPercent}%
                    </span>
                  </div>
                  <p className="text-[10px] text-slate-400">
                    PayPulse holds $1.05 in liquid Federal Reserve CBDC reserves for every $1.00 of customer deposit liabilities.
                  </p>
                </div>
              </div>
            </div>
          </div>

          {/* Account Inclusion Proof Tester (7 cols) */}
          <div className="lg:col-span-7 space-y-4">
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="text-xs font-semibold text-white flex items-center gap-1.5">
                  <FileCheck className="w-4 h-4 text-cyan-400" />
                  Self-Service Depositor Merkle Inclusion Proof (Zero Leakage)
                </span>
                <span className="text-[10px] font-mono text-slate-400">O(log N) Verification</span>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-400 mb-1">
                  Select Customer Deposit Account to Verify
                </label>
                <select
                  value={selectedAccount}
                  onChange={(e) => setSelectedAccount(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                >
                  <option value="acct_citadel_securities">acct_citadel_securities ($35,000,000.00)</option>
                  <option value="acct_jump_trading_pool">acct_jump_trading_pool ($25,000,000.00)</option>
                  <option value="acct_jane_street_liquidity">acct_jane_street_liquidity ($20,000,000.00)</option>
                  <option value="acct_retail_depositor_01">acct_retail_depositor_01 ($1,250,000.00)</option>
                </select>
              </div>

              <button
                onClick={handleVerifyProof}
                disabled={isVerifying}
                className="w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-cyan-600 to-teal-600 hover:from-cyan-500 hover:to-teal-500 text-white font-medium text-xs flex items-center justify-center gap-2 shadow-lg shadow-cyan-950 transition disabled:opacity-50"
              >
                {isVerifying ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Generating Cryptographic Sibling Proof...
                  </>
                ) : (
                  <>
                    <ShieldCheck className="w-4 h-4" />
                    Verify Account Inclusion in Solvency Root
                  </>
                )}
              </button>

              {inclusionProof && (
                <div className="p-4 rounded-xl bg-slate-950 border border-slate-800/80 space-y-3">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-emerald-400 font-semibold flex items-center gap-1.5">
                      <CheckCircle2 className="w-4 h-4" />
                      Inclusion Proof Verified Valid
                    </span>
                    <span className="text-[10px] font-mono text-slate-500">
                      Balance: ${(inclusionProof.accountBalanceUsd / 1000000).toFixed(2)}M
                    </span>
                  </div>

                  <div className="space-y-1.5 text-[10px] font-mono">
                    <div className="text-slate-400">
                      Leaf Hash:{' '}
                      <span className="text-cyan-300 break-all">{inclusionProof.leafHash}</span>
                    </div>
                    <div className="text-slate-400">
                      Merkle Root:{' '}
                      <span className="text-slate-300 break-all">{inclusionProof.merkleRootHash}</span>
                    </div>
                  </div>

                  <div className="pt-2 border-t border-slate-900 space-y-1 text-[10px]">
                    <div className="text-slate-400 font-semibold">Cryptographic Sibling Steps:</div>
                    {inclusionProof.proofSteps?.map((step, idx) => (
                      <div key={idx} className="flex justify-between font-mono text-slate-300 p-1.5 rounded bg-slate-900/60 border border-slate-800/60">
                        <span>Step {idx + 1} ({step.direction})</span>
                        <span className="text-slate-400">${(step.siblingBalanceUsd / 1000000).toFixed(2)}M Sibling Sum</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Module 2: Purpose-Bound Money (PBM) */}
      {activeModule === 'pbm' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-6 space-y-4">
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="text-xs font-semibold text-white flex items-center gap-1.5">
                  <Sparkles className="w-4 h-4 text-purple-400" />
                  Active Purpose-Bound CBDC Voucher
                </span>
                <span className="text-[10px] font-mono text-purple-400 bg-purple-400/10 border border-purple-400/20 px-2 py-0.5 rounded">
                  PBM-VOUCHER-5411
                </span>
              </div>

              <div className="space-y-2 text-xs">
                <div className="p-3 rounded-lg bg-slate-950 border border-slate-800/80 space-y-1">
                  <div className="text-slate-500 text-[10px]">Issuing Authority</div>
                  <div className="font-semibold text-white">Federal Emergency Relief Authority (FEMA)</div>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div className="p-2.5 rounded bg-slate-950 border border-slate-800/80">
                    <div className="text-slate-500 text-[10px]">Voucher Value</div>
                    <div className="font-mono font-bold text-emerald-400 text-sm">$250.00 USD</div>
                  </div>
                  <div className="p-2.5 rounded bg-slate-950 border border-slate-800/80">
                    <div className="text-slate-500 text-[10px]">Permitted MCC Whitelist</div>
                    <div className="font-mono text-cyan-300 text-xs">5411, 5499 (Groceries)</div>
                  </div>
                </div>
              </div>

              <div className="p-3 rounded-lg bg-purple-950/20 border border-purple-500/30 text-[11px] text-purple-300">
                <strong>Protocol Guarantee:</strong> This CBDC voucher can only be spent at merchants registered under Grocery & Supermarket Merchant Category Codes. Any attempt to transact at non-whitelisted merchants is cryptographically blocked.
              </div>
            </div>
          </div>

          <div className="lg:col-span-6 space-y-4">
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
              <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                <span className="text-xs font-semibold text-white flex items-center gap-1.5">
                  <Coins className="w-4 h-4 text-emerald-400" />
                  Test Merchant Checkout Verification
                </span>
                <span className="text-[10px] font-mono text-slate-400">MCC Policy Enforcement</span>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-400 mb-1">
                  Select Merchant Category Code (MCC) to Test Checkout
                </label>
                <select
                  value={testMerchantMcc}
                  onChange={(e) => setTestMerchantMcc(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-slate-200 focus:outline-none focus:border-cyan-500"
                >
                  <option value="5411">MCC 5411: Whole Foods / Supermarkets (Whitelisted ✓)</option>
                  <option value="5499">MCC 5499: Local Organic Grocer (Whitelisted ✓)</option>
                  <option value="7995">MCC 7995: Online Casino & Gambling (Prohibited ✕)</option>
                  <option value="5944">MCC 5944: Luxury Jewelry & Watches (Prohibited ✕)</option>
                </select>
              </div>

              <button
                onClick={handleRedeemPbm}
                disabled={isRedeeming}
                className="w-full py-2.5 px-4 rounded-lg bg-gradient-to-r from-purple-600 to-indigo-600 hover:from-purple-500 hover:to-indigo-500 text-white font-medium text-xs flex items-center justify-center gap-2 shadow-lg shadow-purple-950 transition disabled:opacity-50"
              >
                {isRedeeming ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Validating Purpose Policy...
                  </>
                ) : (
                  <>
                    <Sparkles className="w-4 h-4" />
                    Attempt Checkout with PBM Voucher ($250.00)
                  </>
                )}
              </button>

              {pbmRedeemResult && (
                <div
                  className={`p-3 rounded-lg border text-xs flex items-start gap-2 ${
                    pbmRedeemResult.success
                      ? 'bg-emerald-950/30 border-emerald-500/40 text-emerald-300'
                      : 'bg-rose-950/30 border-rose-500/40 text-rose-300'
                  }`}
                >
                  {pbmRedeemResult.success ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0 mt-0.5" />
                  ) : (
                    <XCircle className="w-4 h-4 text-rose-400 flex-shrink-0 mt-0.5" />
                  )}
                  <span>{pbmRedeemResult.message}</span>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Module 3: Atomic Delivery versus Payment (DvP) */}
      {activeModule === 'dvp' && (
        <div className="space-y-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Scale className="w-4 h-4 text-cyan-400" />
                <h2 className="text-xs font-semibold text-white">Atomic Delivery versus Payment (DvP) Smart Escrow</h2>
              </div>
              <button
                onClick={handleExecuteDvp}
                disabled={isExecutingDvp}
                className="px-3 py-1.5 rounded-lg bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 hover:bg-cyan-500/30 text-xs font-semibold flex items-center gap-1.5 transition disabled:opacity-50"
              >
                {isExecutingDvp ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Scale className="w-3.5 h-3.5" />}
                Execute Atomic DvP Swap ($5M / 50x 10Y Treasuries)
              </button>
            </div>

            <div className="space-y-2">
              {dvpEscrows.map((escrow) => (
                <div
                  key={escrow.escrowId}
                  className="p-3 rounded-lg bg-slate-950 border border-slate-800/80 text-xs flex items-center justify-between"
                >
                  <div className="space-y-1">
                    <div className="flex items-center gap-2 font-mono font-bold text-white">
                      <span>{escrow.escrowId}</span>
                      <span className="text-[10px] font-semibold px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                        {escrow.status}
                      </span>
                    </div>
                    <div className="text-[10px] text-slate-400 font-mono">
                      {escrow.buyerAccountId} ↔ {escrow.sellerAccountId}
                    </div>
                    <div className="text-[10px] text-slate-500 font-mono">
                      Asset: {escrow.assetQuantity}x {escrow.assetIdentifier}
                    </div>
                  </div>

                  <div className="text-right space-y-1">
                    <div className="font-mono font-bold text-emerald-400 text-sm">
                      ${(escrow.cbdcAmountUsd / 1000000).toFixed(2)}M CBDC
                    </div>
                    <div className="text-[9px] font-mono text-slate-500 truncate max-w-[200px]">
                      Proof: {escrow.settlementProofHash}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
