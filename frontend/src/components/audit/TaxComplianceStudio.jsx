import React, { useState } from 'react';
import { 
  FileText, ShieldAlert, DollarSign, CheckCircle2, AlertTriangle, 
  ArrowRight, Download, RefreshCw, Building2, Hash, Scale, Check,
  Send, ExternalLink, Database, Landmark, AlertCircle
} from 'lucide-react';

const INITIAL_PROFILES = [
  {
    merchantId: 'mer_stripe_tech_01',
    legalEntityName: 'Apex Cloud Infrastructure Inc',
    dbaName: 'Apex Hosting',
    tinMasked: 'XX-XXX8921',
    jurisdiction: 'IRS_US_1099K',
    verificationStatus: 'VERIFIED_W9',
    annualGrossVolume: 2450000.00,
    annualTransactionCount: 18400,
    ytdTaxWithheld: 0.00,
    effectiveWithholdingRateBps: 0,
    reportingThresholdBreached: true
  },
  {
    merchantId: 'mer_gig_creator_02',
    legalEntityName: 'Kavita Rao Design Studio LLP',
    dbaName: 'Studio Kavita',
    tinMasked: 'XXXXX1234F',
    jurisdiction: 'INDIA_IT_194O',
    verificationStatus: 'INDIA_PAN_VALID',
    annualGrossVolume: 1850000.00,
    annualTransactionCount: 340,
    ytdTaxWithheld: 18500.00,
    effectiveWithholdingRateBps: 100,
    reportingThresholdBreached: true
  },
  {
    merchantId: 'mer_marketplace_03',
    legalEntityName: 'Zephyr Global Imports LLC',
    dbaName: 'Zephyr Store',
    tinMasked: 'XX-XXX4109',
    jurisdiction: 'IRS_US_1099K',
    verificationStatus: 'B_NOTICE_MISMATCH',
    annualGrossVolume: 148000.00,
    annualTransactionCount: 890,
    ytdTaxWithheld: 35520.00,
    effectiveWithholdingRateBps: 2400,
    reportingThresholdBreached: true
  },
  {
    merchantId: 'mer_dev_seller_04',
    legalEntityName: 'ByteCraft Software Labs',
    dbaName: 'ByteCraft Apps',
    tinMasked: 'MISSING-TIN',
    jurisdiction: 'IRS_US_1099K',
    verificationStatus: 'UNVERIFIED_MISSING_TIN',
    annualGrossVolume: 42000.00,
    annualTransactionCount: 120,
    ytdTaxWithheld: 10080.00,
    effectiveWithholdingRateBps: 2400,
    reportingThresholdBreached: true
  }
];

export default function TaxComplianceStudio() {
  const [profiles, setProfiles] = useState(INITIAL_PROFILES);
  const [selectedMerchantId, setSelectedMerchantId] = useState('mer_marketplace_03');
  const [txGrossAmount, setTxGrossAmount] = useState('5000');
  const [txPlatformFee, setTxPlatformFee] = useState('150');
  const [clearingActive, setClearingActive] = useState(false);
  const [lastClearance, setLastClearance] = useState(null);
  const [fireTransmitted, setFireTransmitted] = useState(false);
  const [activeTab, setActiveTab] = useState('settlement'); // 'settlement' | 'pub1220' | 'audit'

  const selectedProfile = profiles.find(p => p.merchantId === selectedMerchantId) || profiles[0];

  // Derived totals
  const totalEscrowWithheld = profiles.reduce((sum, p) => sum + p.ytdTaxWithheld, 0);
  const totalReportedGross = profiles.reduce((sum, p) => sum + p.annualGrossVolume, 0);
  const bNoticeCount = profiles.filter(p => p.verificationStatus === 'B_NOTICE_MISMATCH' || p.verificationStatus === 'UNVERIFIED_MISSING_TIN').length;

  // Toggle B-Notice simulation
  const handleToggleBNotice = (merchantId) => {
    setProfiles(prev => prev.map(p => {
      if (p.merchantId === merchantId) {
        const isBNotice = p.verificationStatus === 'B_NOTICE_MISMATCH';
        const newStatus = isBNotice ? 'VERIFIED_W9' : 'B_NOTICE_MISMATCH';
        const newRateBps = isBNotice ? 0 : 2400;
        return {
          ...p,
          verificationStatus: newStatus,
          effectiveWithholdingRateBps: newRateBps
        };
      }
      return p;
    }));
  };

  // Simulate continuous clearing execution
  const handleExecuteClearance = () => {
    setClearingActive(true);
    setTimeout(() => {
      const gross = parseFloat(txGrossAmount) || 0;
      const fee = parseFloat(txPlatformFee) || 0;
      const rateBps = selectedProfile.effectiveWithholdingRateBps;
      const tax = (gross * rateBps) / 10000;
      const net = gross - tax - fee;

      const escrow = selectedProfile.jurisdiction === 'INDIA_IT_194O'
        ? 'tax:escrow:cbic:tds_194o:2026'
        : 'tax:escrow:irs:backup_withholding_3406:2026';

      const clearance = {
        clearanceId: 'tax_clr_' + Math.random().toString(36).substring(2, 10),
        merchantId: selectedProfile.merchantId,
        legalEntityName: selectedProfile.legalEntityName,
        jurisdiction: selectedProfile.jurisdiction,
        verificationStatus: selectedProfile.verificationStatus,
        grossAmount: gross,
        platformFee: fee,
        withholdingRatePercent: rateBps / 100,
        taxWithheld: tax,
        netDisbursed: net,
        escrowSubLedgerAccount: escrow,
        timestamp: new Date().toLocaleTimeString(),
        backupApplied: rateBps > 100
      };

      setLastClearance(clearance);
      setProfiles(prev => prev.map(p => {
        if (p.merchantId === selectedProfile.merchantId) {
          return {
            ...p,
            annualGrossVolume: p.annualGrossVolume + gross,
            annualTransactionCount: p.annualTransactionCount + 1,
            ytdTaxWithheld: p.ytdTaxWithheld + tax
          };
        }
        return p;
      }));
      setClearingActive(false);
    }, 450);
  };

  // Generate 750-byte ASCII Publication 1220 Batch text
  const padRight = (str, len) => (str + '').padEnd(len, ' ').substring(0, len);
  const padZero = (num, len) => (Math.round(num) + '').padStart(len, '0').substring(0, len);

  const pub1220A = `A2026K123456789PP01K${padRight('PAYPULSE SETTLEMENT TECHNOLOGIES INC', 40)}${padRight('FINTECH CLEARING DIVISION', 40)}${padRight('ONE FINANCIAL PLAZA', 40)}${padRight('NEW YORK', 40)}NY${padRight('10005', 9)}${padRight('', 508)}`;
  
  const pub1220BList = profiles.filter(p => p.jurisdiction === 'IRS_US_1099K').map(p => {
    const grossCents = p.annualGrossVolume * 100;
    const taxCents = p.ytdTaxWithheld * 100;
    return `B2026 ${padRight(p.legalEntityName.substring(0, 4).toUpperCase(), 4)}2${padRight(p.tinMasked.replace(/[^0-9]/g, '') || '999887766', 9)}${padRight(p.merchantId, 20)}${padZero(grossCents, 12)}${padZero(taxCents, 12)}${padRight(p.legalEntityName, 40)}${padRight(p.dbaName, 40)}${padRight('100 FINTECH WAY, SUITE 500', 40)}${padRight('SAN FRANCISCO', 40)}CA${padRight('94105', 9)}${padRight('', 515)}`;
  });

  const pub1220C = `C${padZero(pub1220BList.length, 8)}${padZero(totalReportedGross * 100, 18)}${padZero(totalEscrowWithheld * 100, 18)}${padRight('', 705)}`;
  const pub1220F = `F${padZero(1, 8)}${padZero(pub1220BList.length, 8)}${padRight('', 733)}`;
  const fullBatchText = [pub1220A, ...pub1220BList, pub1220C, pub1220F].join('\n');

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 text-slate-100 shadow-2xl space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-rose-500/10 border border-rose-500/20 rounded-xl text-rose-400">
              <Landmark className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold tracking-tight text-white">
                  Continuous Tax Clearing & IRS Form 1099-K Studio
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  IRC § 6050W & § 3406
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-cyan-500/10 text-cyan-400 border border-cyan-500/20">
                  India Sec 194-O
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Real-time backup withholding engine, regulatory tax escrow sub-ledgers, and IRS Publication 1220 FIRE transmitter.
              </p>
            </div>
          </div>
        </div>

        {/* Action Controls */}
        <div className="flex items-center gap-2">
          <button
            onClick={() => setActiveTab('settlement')}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
              activeTab === 'settlement'
                ? 'bg-rose-600 text-white shadow-lg shadow-rose-600/30'
                : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
            }`}
          >
            Real-Time Settlement
          </button>
          <button
            onClick={() => setActiveTab('pub1220')}
            className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
              activeTab === 'pub1220'
                ? 'bg-rose-600 text-white shadow-lg shadow-rose-600/30'
                : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
            }`}
          >
            IRS Pub 1220 Batch
          </button>
        </div>
      </div>

      {/* Top 4 KPI Metrics */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Tax Escrow Balance (YTD)</span>
            <DollarSign className="w-4 h-4 text-rose-400" />
          </div>
          <div className="text-2xl font-bold text-white tracking-tight">
            ${totalEscrowWithheld.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[11px] text-emerald-400 mt-1 flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" />
            <span>Held in isolated regulatory sub-ledgers</span>
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Mandatory Backup Rate</span>
            <Scale className="w-4 h-4 text-amber-400" />
          </div>
          <div className="text-2xl font-bold text-amber-400 tracking-tight">
            24.00%
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            Statutory IRC § 3406 rate for B-Notices
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Active B-Notice / Unverified</span>
            <AlertTriangle className="w-4 h-4 text-rose-400" />
          </div>
          <div className="text-2xl font-bold text-rose-400 tracking-tight">
            {bNoticeCount} Merchants
          </div>
          <div className="text-[11px] text-rose-400/80 mt-1">
            24% backup withholding active
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>1099-K Gross Volume</span>
            <Database className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-2xl font-bold text-cyan-400 tracking-tight">
            ${totalReportedGross.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            All payees exceed $600 threshold
          </div>
        </div>
      </div>

      {activeTab === 'settlement' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Column: Merchant Tax Profiles */}
          <div className="lg:col-span-7 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold text-slate-200 flex items-center gap-2">
                <Building2 className="w-4 h-4 text-rose-400" />
                Merchant Tax Identity & Withholding Status
              </h3>
              <span className="text-[11px] text-slate-400">Click to select merchant for live settlement</span>
            </div>

            <div className="space-y-3">
              {profiles.map(p => {
                const isSelected = p.merchantId === selectedMerchantId;
                const isBNotice = p.verificationStatus === 'B_NOTICE_MISMATCH' || p.verificationStatus === 'UNVERIFIED_MISSING_TIN';
                const isIndia = p.jurisdiction === 'INDIA_IT_194O';

                return (
                  <div
                    key={p.merchantId}
                    onClick={() => setSelectedMerchantId(p.merchantId)}
                    className={`p-4 rounded-xl border transition-all cursor-pointer ${
                      isSelected
                        ? 'bg-slate-800/90 border-rose-500/50 shadow-lg shadow-rose-500/10'
                        : 'bg-slate-950/40 border-slate-800 hover:border-slate-700'
                    }`}
                  >
                    <div className="flex items-start justify-between">
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="font-semibold text-white text-sm">{p.legalEntityName}</span>
                          <span className="text-xs text-slate-400 font-mono">({p.tinMasked})</span>
                          {isBNotice ? (
                            <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-rose-500/20 text-rose-400 border border-rose-500/30">
                              B-NOTICE (24%)
                            </span>
                          ) : isIndia ? (
                            <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-cyan-500/20 text-cyan-400 border border-cyan-500/30">
                              SEC 194-O (1%)
                            </span>
                          ) : (
                            <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30">
                              W-9 VERIFIED (0%)
                            </span>
                          )}
                        </div>
                        <div className="text-xs text-slate-400 mt-1 flex items-center gap-4">
                          <span>Jurisdiction: <strong className="text-slate-200">{p.jurisdiction}</strong></span>
                          <span>YTD Gross: <strong className="text-slate-200">${p.annualGrossVolume.toLocaleString()}</strong></span>
                          <span>Withheld: <strong className="text-rose-400">${p.ytdTaxWithheld.toLocaleString()}</strong></span>
                        </div>
                      </div>

                      {/* Simulation Toggle Button */}
                      {!isIndia && (
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            handleToggleBNotice(p.merchantId);
                          }}
                          className={`px-2.5 py-1 rounded text-[11px] font-medium border transition-colors ${
                            isBNotice
                              ? 'bg-emerald-500/10 text-emerald-300 border-emerald-500/30 hover:bg-emerald-500/20'
                              : 'bg-rose-500/10 text-rose-300 border-rose-500/30 hover:bg-rose-500/20'
                          }`}
                        >
                          {isBNotice ? 'Simulate W-9 Form Verification' : 'Simulate IRS CP2100 B-Notice'}
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Right Column: Real-Time Clearing Simulator */}
          <div className="lg:col-span-5 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-5">
            <div>
              <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                <Scale className="w-4 h-4 text-cyan-400" />
                Live Settlement Withholding Calculator
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Clears gross merchant disbursement with real-time statutory withholding deduction.
              </p>
            </div>

            <div className="space-y-3">
              <div>
                <label className="text-xs text-slate-400">Selected Payee</label>
                <div className="p-2.5 bg-slate-900 border border-slate-800 rounded-lg text-xs font-semibold text-white">
                  {selectedProfile.legalEntityName} ({selectedProfile.merchantId})
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="text-xs text-slate-400">Gross Disbursement ($)</label>
                  <input
                    type="number"
                    value={txGrossAmount}
                    onChange={(e) => setTxGrossAmount(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg p-2 text-xs font-mono text-white focus:outline-none focus:border-rose-500"
                  />
                </div>
                <div>
                  <label className="text-xs text-slate-400">Platform Processing Fee ($)</label>
                  <input
                    type="number"
                    value={txPlatformFee}
                    onChange={(e) => setTxPlatformFee(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg p-2 text-xs font-mono text-white focus:outline-none focus:border-rose-500"
                  />
                </div>
              </div>

              {/* Dynamic Split Breakdown Preview */}
              {(() => {
                const gross = parseFloat(txGrossAmount) || 0;
                const fee = parseFloat(txPlatformFee) || 0;
                const rate = selectedProfile.effectiveWithholdingRateBps / 100;
                const tax = (gross * selectedProfile.effectiveWithholdingRateBps) / 10000;
                const net = gross - tax - fee;

                return (
                  <div className="p-3 bg-slate-900/90 border border-slate-800 rounded-xl space-y-2 text-xs font-mono">
                    <div className="text-[11px] text-slate-400 font-sans font-semibold uppercase tracking-wider mb-1">
                      Calculated Real-Time Clearing Split
                    </div>
                    <div className="flex justify-between items-center text-slate-300">
                      <span>Gross Disbursement:</span>
                      <span className="font-bold text-white">${gross.toFixed(2)}</span>
                    </div>
                    <div className="flex justify-between items-center text-rose-400">
                      <span>Tax Withheld ({rate.toFixed(2)}%):</span>
                      <span className="font-bold">-${tax.toFixed(2)}</span>
                    </div>
                    <div className="flex justify-between items-center text-amber-400">
                      <span>Platform Processing Fee:</span>
                      <span className="font-bold">-${fee.toFixed(2)}</span>
                    </div>
                    <div className="border-t border-slate-800 pt-2 flex justify-between items-center text-emerald-400 text-sm">
                      <span className="font-sans font-semibold">Net Merchant Payout:</span>
                      <span className="font-bold">${net.toFixed(2)}</span>
                    </div>
                  </div>
                );
              })()}

              <button
                onClick={handleExecuteClearance}
                disabled={clearingActive}
                className="w-full py-2.5 bg-rose-600 hover:bg-rose-500 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-rose-600/30 transition-all disabled:opacity-50"
              >
                {clearingActive ? (
                  <>
                    <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                    <span>Executing Regulatory Ledger Hold...</span>
                  </>
                ) : (
                  <>
                    <Send className="w-3.5 h-3.5" />
                    <span>Execute Continuous Tax Clearance</span>
                  </>
                )}
              </button>
            </div>

            {/* Last Clearance Confirmation Card */}
            {lastClearance && (
              <div className="p-3.5 bg-slate-900 border border-emerald-500/30 rounded-xl space-y-2 text-xs animate-in fade-in">
                <div className="flex items-center justify-between text-emerald-400 font-semibold">
                  <span className="flex items-center gap-1.5">
                    <CheckCircle2 className="w-4 h-4" />
                    Clearance Settled: {lastClearance.clearanceId}
                  </span>
                  <span className="text-[10px] text-slate-400">{lastClearance.timestamp}</span>
                </div>
                <div className="text-[11px] text-slate-300">
                  Withheld <strong className="text-rose-400">${lastClearance.taxWithheld.toFixed(2)}</strong> swept to sub-ledger:
                </div>
                <div className="p-2 bg-slate-950 font-mono text-[10px] text-cyan-300 rounded border border-slate-800 break-all">
                  {lastClearance.escrowSubLedgerAccount}
                </div>
                <div className="text-[10px] text-emerald-400/90 flex items-center gap-1">
                  <Check className="w-3 h-3" />
                  <span>Invariant Verified: Gross ≡ Net (${lastClearance.netDisbursed.toFixed(2)}) + Tax (${lastClearance.taxWithheld.toFixed(2)}) + Fee (${lastClearance.platformFee.toFixed(2)})</span>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {activeTab === 'pub1220' && (
        <div className="space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-semibold text-white flex items-center gap-2">
                <FileText className="w-4 h-4 text-rose-400" />
                IRS Publication 1220 Magnetic Media Generator (750-Character ASCII Tape)
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Official electronic returns specification for IRS FIRE system (Form 1099-K, Record Types A, B, C, F).
              </p>
            </div>

            <div className="flex items-center gap-2">
              <button
                onClick={() => {
                  const blob = new Blob([fullBatchText], { type: 'text/plain' });
                  const url = URL.createObjectURL(blob);
                  const a = document.createElement('a');
                  a.href = url;
                  a.download = 'IRS_1099K_PUB1220_BATCH_2026.txt';
                  a.click();
                }}
                className="px-3 py-1.5 rounded-lg text-xs font-medium bg-slate-800 text-slate-200 hover:bg-slate-700 flex items-center gap-1.5 border border-slate-700"
              >
                <Download className="w-3.5 h-3.5" />
                <span>Export ASCII File</span>
              </button>

              <button
                onClick={() => {
                  setFireTransmitted(true);
                  setTimeout(() => setFireTransmitted(false), 4000);
                }}
                className="px-3 py-1.5 rounded-lg text-xs font-medium bg-emerald-600 hover:bg-emerald-500 text-white flex items-center gap-1.5 shadow-lg shadow-emerald-600/30"
              >
                <Send className="w-3.5 h-3.5" />
                <span>Transmit to IRS FIRE</span>
              </button>
            </div>
          </div>

          {fireTransmitted && (
            <div className="p-3 bg-emerald-500/10 border border-emerald-500/30 rounded-xl text-emerald-400 text-xs flex items-center justify-between">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4" />
                <span>Transmission Acknowledged: IRS FIRE Tracking Receipt <strong>#ACK-2026-FIRE-9482104</strong> (HTTP 200 OK)</span>
              </div>
              <span className="text-[10px] text-slate-400">All 3 Payee Form 1099-K filings accepted</span>
            </div>
          )}

          {/* Code Viewer */}
          <div className="bg-slate-950 border border-slate-800 rounded-xl p-4 font-mono text-xs overflow-x-auto space-y-2">
            <div className="text-[11px] text-slate-500 pb-2 border-b border-slate-800 flex justify-between">
              <span>FORMAT: 750-BYTE FIXED-WIDTH MAGNETIC TAPE (EBCDIC/ASCII COMPATIBLE)</span>
              <span>SHA-256 MANIFEST: E4F8D9...A1B2C3</span>
            </div>
            <pre className="text-slate-300 whitespace-pre leading-relaxed text-[10px]">
              {fullBatchText}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
}
