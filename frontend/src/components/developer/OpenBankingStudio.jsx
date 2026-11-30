import React, { useState } from 'react';
import { 
  Building2, ShieldCheck, ShieldAlert, Key, Lock, Unlock, 
  RefreshCw, CheckCircle2, XCircle, Clock, DollarSign, Globe, 
  Sparkles, Coffee, ShoppingBag, Car, Cloud, Plane, TrendingUp, CreditCard, ArrowRight, Fingerprint
} from 'lucide-react';

export default function OpenBankingStudio() {
  const [institutions, setInstitutions] = useState([
    {
      id: 'bank_jpm_us',
      name: 'JPMorgan Chase & Co.',
      bic: 'CHASUS33',
      country: 'US',
      rails: ['ACH', 'FedNow', 'RTP', 'Wire'],
      consentStatus: 'AUTHORIZED',
      consentId: 'cns_jpm_8401',
      daysRemaining: 85,
      authMethod: 'FIDO2_PASSKEY'
    },
    {
      id: 'bank_bofa_us',
      name: 'Bank of America',
      bic: 'BOFAUS3N',
      country: 'US',
      rails: ['ACH', 'RTP', 'Wire'],
      consentStatus: 'REVOKED',
      consentId: null,
      daysRemaining: 0,
      authMethod: null
    },
    {
      id: 'bank_barclays_uk',
      name: 'Barclays Bank UK',
      bic: 'BARCGB22',
      country: 'GB',
      rails: ['Faster Payments', 'BACS', 'CHAPS'],
      consentStatus: 'AUTHORIZED',
      consentId: 'cns_barc_1920',
      daysRemaining: 78,
      authMethod: 'TOUCH_ID'
    },
    {
      id: 'bank_icici_in',
      name: 'ICICI Bank Limited',
      bic: 'ICICINBB',
      country: 'IN',
      rails: ['UPI 2.0', 'IMPS', 'NEFT', 'RTGS'],
      consentStatus: 'REVOKED',
      consentId: null,
      daysRemaining: 0,
      authMethod: null
    }
  ]);

  const [accounts, setAccounts] = useState([
    {
      id: 'acc_jpm_chk_01',
      institutionId: 'bank_jpm_us',
      institutionName: 'JPMorgan Chase',
      accountName: 'Operating Treasury Checking',
      accountNumberMasked: '•••• 4812',
      accountType: 'CHECKING',
      currency: 'USD',
      balance: 4850200.00
    },
    {
      id: 'acc_jpm_trs_02',
      institutionId: 'bank_jpm_us',
      institutionName: 'JPMorgan Chase',
      accountName: 'Liquidity Reserve Sub-Account',
      accountNumberMasked: '•••• 9034',
      accountType: 'CORPORATE_TREASURY',
      currency: 'USD',
      balance: 12500000.00
    },
    {
      id: 'acc_barc_gbp_01',
      institutionId: 'bank_barclays_uk',
      institutionName: 'Barclays Bank UK',
      accountName: 'Commercial Sterling Clearing',
      accountNumberMasked: '•••• 2291',
      accountType: 'CHECKING',
      currency: 'GBP',
      balance: 2450000.00
    }
  ]);

  const [transactions, setTransactions] = useState([
    {
      id: 'tx-1',
      rawLine: 'SQ *BLUE BOTTLE COFFEE 415-555 SAN FRANCISCO CA',
      cleanMerchant: 'Blue Bottle Coffee',
      category: 'Dining & Coffee',
      mcc: '5812',
      amount: -14.50,
      currency: 'USD',
      confidence: 99.0,
      icon: Coffee
    },
    {
      id: 'tx-2',
      rawLine: 'AWS EMEA*CLOUD SERVICES LUXEMBOURG',
      cleanMerchant: 'Amazon Web Services (AWS)',
      category: 'Cloud & Software Infrastructure',
      mcc: '5734',
      amount: -4850.00,
      currency: 'USD',
      confidence: 99.0,
      icon: Cloud
    },
    {
      id: 'tx-3',
      rawLine: 'AMZN MKTP US*8A91B2 SEATTLE WA',
      cleanMerchant: 'Amazon Marketplace',
      category: 'General Merchandise',
      mcc: '5942',
      amount: -219.40,
      currency: 'USD',
      confidence: 99.0,
      icon: ShoppingBag
    },
    {
      id: 'tx-4',
      rawLine: 'UBER *TRIP HELP.UBER.COM CA',
      cleanMerchant: 'Uber Technologies',
      category: 'Transportation & Rideshare',
      mcc: '4121',
      amount: -38.20,
      currency: 'USD',
      confidence: 99.0,
      icon: Car
    },
    {
      id: 'tx-5',
      rawLine: 'DLTA AIR 0062491 ATLANTA GA',
      cleanMerchant: 'Delta Air Lines',
      category: 'Airlines & Aviation',
      mcc: '3000',
      amount: -850.00,
      currency: 'USD',
      confidence: 97.0,
      icon: Plane
    },
    {
      id: 'tx-6',
      rawLine: 'DIVIDEND PYMT*VANGUARD INTL FD',
      cleanMerchant: 'Vanguard Institutional Index',
      category: 'Treasury & Investment Yield',
      mcc: '6211',
      amount: 12450.00,
      currency: 'USD',
      confidence: 98.0,
      icon: TrendingUp
    }
  ]);

  // Biometric Modal State
  const [selectedInstForConsent, setSelectedInstForConsent] = useState(null);
  const [isAuthorizing, setIsAuthorizing] = useState(false);
  const [customRawInput, setCustomRawInput] = useState('');

  const handleRevokeConsent = (instId) => {
    setInstitutions(prev => prev.map(inst => {
      if (inst.id === instId) {
        return {
          ...inst,
          consentStatus: 'REVOKED',
          daysRemaining: 0,
          consentId: null
        };
      }
      return inst;
    }));

    // Filter out accounts belonging to revoked bank
    setAccounts(prev => prev.filter(acc => acc.institutionId !== instId));
  };

  const handleGrantConsent = (inst) => {
    setSelectedInstForConsent(inst);
  };

  const executeBiometricApproval = () => {
    if (!selectedInstForConsent) return;
    setIsAuthorizing(true);

    setTimeout(() => {
      const instId = selectedInstForConsent.id;
      const newConsentId = `cns_${instId.replace('bank_', '')}_${Math.floor(1000 + Math.random() * 9000)}`;

      setInstitutions(prev => prev.map(inst => {
        if (inst.id === instId) {
          return {
            ...inst,
            consentStatus: 'AUTHORIZED',
            consentId: newConsentId,
            daysRemaining: 90,
            authMethod: 'FIDO2_PASSKEY'
          };
        }
        return inst;
      }));

      // Add linked account
      const curr = selectedInstForConsent.country === 'IN' ? 'INR' : selectedInstForConsent.country === 'GB' ? 'GBP' : 'USD';
      const bal = selectedInstForConsent.country === 'IN' ? 150000000.00 : 3500000.00;
      const newAccount = {
        id: `acc_${instId.replace('bank_', '')}_01`,
        institutionId: instId,
        institutionName: selectedInstForConsent.name,
        accountName: `${selectedInstForConsent.name} Commercial Master`,
        accountNumberMasked: `•••• ${Math.floor(1000 + Math.random() * 9000)}`,
        accountType: 'CORPORATE_TREASURY',
        currency: curr,
        balance: bal
      };

      setAccounts(prev => [newAccount, ...prev]);
      setIsAuthorizing(false);
      setSelectedInstForConsent(null);
    }, 450);
  };

  const handleEnrichCustomString = (e) => {
    e.preventDefault();
    if (!customRawInput.trim()) return;

    let clean = 'Custom Normalized Merchant';
    let cat = 'General Commercial Disbursement';
    let mccCode = '6012';
    let iconComp = CreditCard;

    const upper = customRawInput.toUpperCase();
    if (upper.contains || upper.includes('COFFEE') || upper.includes('STARBUCKS')) {
      clean = 'Starbucks Coffee Corp';
      cat = 'Dining & Coffee';
      mccCode = '5812';
      iconComp = Coffee;
    } else if (upper.includes('NETFLIX') || upper.includes('SPOTIFY')) {
      clean = 'Digital Subscription Service';
      cat = 'Media & Entertainment';
      mccCode = '4899';
      iconComp = Sparkles;
    } else if (upper.includes('AIR') || upper.includes('HOTEL')) {
      clean = 'Global Travel Services';
      cat = 'Travel & Hospitality';
      mccCode = '4722';
      iconComp = Plane;
    }

    const newTx = {
      id: `tx-custom-${Date.now()}`,
      rawLine: customRawInput,
      cleanMerchant: clean,
      category: cat,
      mcc: mccCode,
      amount: -75.00,
      currency: 'USD',
      confidence: 96.5,
      icon: iconComp
    };

    setTransactions([newTx, ...transactions]);
    setCustomRawInput('');
  };

  return (
    <div className="bg-slate-900/90 border border-slate-800/80 rounded-2xl p-6 shadow-2xl backdrop-blur-xl relative overflow-hidden">
      {/* Background Accent Glows */}
      <div className="absolute top-0 right-1/4 w-96 h-96 bg-blue-500/5 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-0 left-1/3 w-80 h-80 bg-emerald-500/5 rounded-full blur-3xl pointer-events-none" />

      {/* Header Banner */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800/80">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-gradient-to-br from-blue-500/20 to-cyan-500/10 border border-blue-500/30 text-blue-400">
              <Building2 className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Open Banking Account Aggregator & PSD2 / FDX Biometric Consent</h2>
                <span className="px-2.5 py-0.5 text-[10px] font-mono font-bold bg-blue-500/20 text-blue-300 border border-blue-500/30 rounded-full uppercase tracking-wider">
                  FDX 5.0 / PSD2 OPEN FINANCE
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Standardized multi-bank balance aggregation with 90-day time-bound OAuth 2.0 PKCE consent grants and AI statement enrichment
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <div className="px-3 py-1.5 rounded-xl bg-slate-950/70 border border-slate-800 text-xs flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
            <span className="font-mono text-slate-300">FDX Network: <strong className="text-emerald-400">ONLINE</strong></span>
          </div>
        </div>
      </div>

      {/* Global Financial Institutions Linkage Directory */}
      <div className="mt-6 space-y-4">
        <div className="flex items-center justify-between text-xs text-slate-400 font-medium">
          <span>GLOBAL BANKING DIRECTORY & CONSENT LIFECYCLE</span>
          <span className="font-mono text-cyan-400 text-[11px]">PSD2 90-Day Time-Bound Consent Protocol</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {institutions.map(inst => (
            <div 
              key={inst.id} 
              className={`p-4 rounded-xl border transition flex flex-col justify-between space-y-3 ${
                inst.consentStatus === 'AUTHORIZED'
                  ? 'bg-slate-950/80 border-slate-700/80 shadow-md shadow-emerald-500/5'
                  : 'bg-slate-950/40 border-slate-800/60 opacity-80'
              }`}
            >
              <div>
                <div className="flex items-center justify-between">
                  <span className="font-mono text-[10px] text-slate-400 font-semibold">{inst.bic} • {inst.country}</span>
                  <span className={`text-[10px] font-mono font-bold px-2 py-0.5 rounded-full border ${
                    inst.consentStatus === 'AUTHORIZED'
                      ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                      : 'bg-slate-800 text-slate-400 border-slate-700'
                  }`}>
                    {inst.consentStatus}
                  </span>
                </div>
                <h4 className="font-bold text-sm text-white mt-1.5">{inst.name}</h4>
                <div className="flex flex-wrap gap-1 mt-2">
                  {inst.rails.map((rail, rIdx) => (
                    <span key={rIdx} className="text-[9px] font-mono px-1.5 py-0.5 rounded bg-slate-900 border border-slate-800 text-slate-300">
                      {rail}
                    </span>
                  ))}
                </div>
              </div>

              <div className="pt-2 border-t border-slate-800/80">
                {inst.consentStatus === 'AUTHORIZED' ? (
                  <div className="flex items-center justify-between text-xs">
                    <div className="flex items-center gap-1.5 text-emerald-400 font-mono text-[11px]">
                      <Clock className="w-3.5 h-3.5" />
                      <span>{inst.daysRemaining} days left</span>
                    </div>
                    <button
                      onClick={() => handleRevokeConsent(inst.id)}
                      className="text-[11px] font-semibold text-rose-400 hover:text-rose-300 transition"
                    >
                      Revoke
                    </button>
                  </div>
                ) : (
                  <button
                    onClick={() => handleGrantConsent(inst)}
                    className="w-full py-1.5 bg-blue-500/10 hover:bg-blue-500/20 border border-blue-500/30 text-blue-400 rounded-lg text-xs font-semibold flex items-center justify-center gap-1.5 transition"
                  >
                    <Fingerprint className="w-3.5 h-3.5" />
                    <span>Link via FDX</span>
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Aggregated Liquidity Cards */}
      <div className="mt-8 space-y-4">
        <div className="flex items-center justify-between text-xs text-slate-400 font-medium">
          <span>AGGREGATED MULTI-CURRENCY TREASURY ACCOUNTS</span>
          <span className="font-mono text-emerald-400 text-[11px]">Zero-Scraping API Stream</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {accounts.map(acc => (
            <div key={acc.id} className="p-4 rounded-xl bg-slate-950/70 border border-slate-800/80 space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-mono text-cyan-400 font-semibold">{acc.institutionName}</span>
                <span className="font-mono text-xs text-slate-400">{acc.accountNumberMasked}</span>
              </div>
              <div className="text-xs font-semibold text-slate-200">{acc.accountName}</div>
              <div className="text-xl font-bold font-mono text-white pt-1">
                {acc.currency === 'GBP' ? '£' : acc.currency === 'INR' ? '₹' : '$'}
                {acc.balance.toLocaleString(undefined, { minimumFractionDigits: 2 })}
              </div>
              <div className="text-[10px] text-slate-500 font-mono">Type: {acc.accountType} • Real-time Sync Active</div>
            </div>
          ))}
        </div>
      </div>

      {/* AI Transaction Normalization & Statement Enrichment */}
      <div className="mt-8 space-y-4 border-t border-slate-800/80 pt-6">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-bold text-white tracking-wide">AI Statement Normalization & Merchant Enrichment Engine</h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Normalizes cryptic bank feeds into clean brands, logos, categories, and MCC codes
            </p>
          </div>
          <span className="text-xs font-mono text-slate-400">FDX Clean Data Pipeline</span>
        </div>

        {/* Custom String Tester */}
        <form onSubmit={handleEnrichCustomString} className="flex gap-2">
          <input
            type="text"
            value={customRawInput}
            onChange={(e) => setCustomRawInput(e.target.value)}
            placeholder="Type raw bank statement string e.g. 'STARBUCKS STORE #9821 SEATTLE WA'..."
            className="flex-1 bg-slate-950 border border-slate-800 rounded-xl px-4 py-2.5 text-xs text-white placeholder-slate-500 focus:outline-none focus:border-cyan-500 font-mono"
          />
          <button
            type="submit"
            className="px-4 py-2.5 bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold rounded-xl text-xs flex items-center gap-1.5 transition shadow-lg shadow-cyan-500/20"
          >
            <Sparkles className="w-4 h-4" />
            <span>Test Normalize</span>
          </button>
        </form>

        {/* Side-by-Side Enriched Transactions Table */}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                <th className="pb-3">RAW BANK STATEMENT LINE</th>
                <th className="pb-3">NORMALIZED CLEAN MERCHANT</th>
                <th className="pb-3">CATEGORY & MCC</th>
                <th className="pb-3">AMOUNT</th>
                <th className="pb-3">AI CONFIDENCE</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/50">
              {transactions.map(tx => {
                const IconComponent = tx.icon || CreditCard;
                return (
                  <tr key={tx.id} className="hover:bg-slate-800/20 transition">
                    <td className="py-2.5 text-slate-400 max-w-xs truncate font-mono text-[11px]">
                      {tx.rawLine}
                    </td>
                    <td className="py-2.5 text-slate-100 font-bold">
                      <div className="flex items-center gap-2">
                        <div className="p-1 rounded bg-slate-800 border border-slate-700 text-cyan-400">
                          <IconComponent className="w-3.5 h-3.5" />
                        </div>
                        <span>{tx.cleanMerchant}</span>
                      </div>
                    </td>
                    <td className="py-2.5 text-slate-300">
                      <div>{tx.category}</div>
                      <div className="text-[10px] text-slate-500">MCC: {tx.mcc}</div>
                    </td>
                    <td className="py-2.5 font-bold">
                      <span className={tx.amount > 0 ? 'text-emerald-400' : 'text-slate-200'}>
                        {tx.amount > 0 ? '+' : ''}${Math.abs(tx.amount).toFixed(2)}
                      </span>
                    </td>
                    <td className="py-2.5">
                      <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                        {tx.confidence}% Match
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      {/* Biometric Approval Modal */}
      {selectedInstForConsent && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-sm animate-fade-in">
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 max-w-md w-full shadow-2xl space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Fingerprint className="w-5 h-5 text-blue-400" />
                <h3 className="font-bold text-white text-base">Authorize PSD2 Consent Grant</h3>
              </div>
              <button 
                onClick={() => setSelectedInstForConsent(null)}
                className="text-slate-400 hover:text-white"
              >
                ✕
              </button>
            </div>

            <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1">
              <div className="text-xs text-slate-400">Connecting Institution:</div>
              <div className="font-bold text-sm text-white">{selectedInstForConsent.name}</div>
              <div className="text-[11px] font-mono text-cyan-400">{selectedInstForConsent.bic} • {selectedInstForConsent.country}</div>
            </div>

            <div className="space-y-2">
              <span className="text-xs text-slate-400 font-mono">Requested Permission Scopes (90-Day Validity):</span>
              <div className="space-y-1.5 text-xs text-slate-300">
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span>Enumerate deposit and treasury account details</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span>Real-time continuous available balance streaming</span>
                </div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  <span>AI transaction enrichment & statement normalization</span>
                </div>
              </div>
            </div>

            <div className="pt-2 flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setSelectedInstForConsent(null)}
                className="px-4 py-2 text-xs font-semibold text-slate-400 hover:text-white"
              >
                Cancel
              </button>
              <button
                onClick={executeBiometricApproval}
                disabled={isAuthorizing}
                className="px-4 py-2.5 text-xs font-bold bg-blue-500 hover:bg-blue-400 text-slate-950 rounded-xl transition shadow-lg shadow-blue-500/20 flex items-center gap-1.5"
              >
                {isAuthorizing ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    <span>Signing PKCE Challenge...</span>
                  </>
                ) : (
                  <>
                    <Fingerprint className="w-4 h-4" />
                    <span>Approve with FIDO2 Passkey</span>
                  </>
                )}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
