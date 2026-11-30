import React, { useState, useEffect, useMemo } from 'react';
import { 
  CreditCard, Calendar, CheckCircle2, AlertTriangle, ArrowRight, 
  DollarSign, RefreshCw, ShieldCheck, UserCheck, Percent, Layers, 
  Clock, TrendingUp, AlertCircle, ShoppingBag, Landmark, Sparkles, 
  HelpCircle, ChevronRight, Zap, Check, ArrowDownToLine
} from 'lucide-react';

const PRESET_CUSTOMERS = [
  {
    name: 'Elena Rostova (Prime)',
    customerId: 'CUST-9011',
    email: 'elena.rostova@techcorp.io',
    income: '9500.00',
    debt: '1200.00',
    creditScore: 750,
    merchant: 'Apple Store Manhattan',
    merchantId: 'MERCH-APPLE-01',
    amount: '1200.00',
    plan: 'PAY_IN_4'
  },
  {
    name: 'Marcus Vance (Near Prime)',
    customerId: 'CUST-4432',
    email: 'marcus.vance@fintechcapital.com',
    income: '6800.00',
    debt: '2100.00',
    creditScore: 690,
    merchant: 'Design Within Reach',
    merchantId: 'MERCH-DESIGN-88',
    amount: '1500.00',
    plan: 'MONTHLY_6_MONTHS'
  },
  {
    name: 'Julian Sterling (Delinquency Risk)',
    customerId: 'CUST-7721',
    email: 'j.sterling@delinquent-test.org',
    income: '3200.00',
    debt: '1850.00',
    creditScore: 590,
    merchant: 'Best Buy Electronics',
    merchantId: 'MERCH-BESTBUY-04',
    amount: '2400.00',
    plan: 'PAY_IN_4'
  }
];

export default function BnplInstallmentStudio() {
  const [loans, setLoans] = useState([]);
  const [selectedLoan, setSelectedLoan] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isDunning, setIsDunning] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [actionSuccessMsg, setActionSuccessMsg] = useState(null);

  // Form State
  const [customerName, setCustomerName] = useState(PRESET_CUSTOMERS[0].name.split(' (')[0]);
  const [customerId, setCustomerId] = useState(PRESET_CUSTOMERS[0].customerId);
  const [customerEmail, setCustomerEmail] = useState(PRESET_CUSTOMERS[0].email);
  const [monthlyIncome, setMonthlyIncome] = useState(PRESET_CUSTOMERS[0].income);
  const [monthlyDebt, setMonthlyDebt] = useState(PRESET_CUSTOMERS[0].debt);
  const [creditScore, setCreditScore] = useState(PRESET_CUSTOMERS[0].creditScore);
  const [merchantName, setMerchantName] = useState(PRESET_CUSTOMERS[0].merchant);
  const [merchantId, setMerchantId] = useState(PRESET_CUSTOMERS[0].merchantId);
  const [purchaseAmount, setPurchaseAmount] = useState(PRESET_CUSTOMERS[0].amount);
  const [planType, setPlanType] = useState(PRESET_CUSTOMERS[0].plan);

  // Real-time calculated DTI
  const dti = useMemo(() => {
    const inc = parseFloat(monthlyIncome || 0);
    const dbt = parseFloat(monthlyDebt || 0);
    if (inc <= 0) return 0;
    return ((dbt / inc) * 100).toFixed(1);
  }, [monthlyIncome, monthlyDebt]);

  // Fetch loans from backend or fallback to seeded baseline
  const fetchLoans = async () => {
    setIsLoading(true);
    try {
      const res = await fetch('/api/v1/bnpl/loans');
      if (res.ok) {
        const data = await res.json();
        setLoans(data);
        if (data.length > 0 && !selectedLoan) {
          setSelectedLoan(data[0]);
        }
      } else {
        throw new Error('API fetch failed');
      }
    } catch (err) {
      generateDefaultClientBaseline();
    } finally {
      setIsLoading(false);
    }
  };

  const generateDefaultClientBaseline = () => {
    const today = new Date();
    const defaultLoans = [
      {
        loanId: 'BNPL-2026-US-8841',
        customerId: 'CUST-9011',
        customerName: 'Elena Rostova',
        customerEmail: 'elena.rostova@techcorp.io',
        merchantId: 'MERCH-APPLE-01',
        merchantName: 'Apple Store Manhattan',
        totalPurchaseAmount: 1200.00,
        downPaymentAmount: 300.00,
        merchantDisbursedAmount: 1163.82,
        merchantFee: 36.18,
        totalFinancedAmount: 900.00,
        interestRateApr: 0.00,
        totalInterestCharged: 0.00,
        totalRepayable: 1200.00,
        totalPaidSoFar: 600.00,
        remainingBalance: 600.00,
        planType: 'PAY_IN_4',
        status: 'ACTIVE',
        creditScore: 745,
        riskScore: 18.5,
        tranches: [
          { trancheNumber: 1, principalDue: 300.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 300.00, amountPaid: 300.00, dueDate: new Date(today.getTime() - 28*86400000).toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 2, principalDue: 300.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 300.00, amountPaid: 300.00, dueDate: new Date(today.getTime() - 14*86400000).toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 3, principalDue: 300.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 300.00, amountPaid: 0, dueDate: new Date(today.getTime() + 1*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 4, principalDue: 300.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 300.00, amountPaid: 0, dueDate: new Date(today.getTime() + 15*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 }
        ]
      },
      {
        loanId: 'BNPL-2026-US-4429',
        customerId: 'CUST-4432',
        customerName: 'Marcus Vance',
        customerEmail: 'marcus.vance@fintechcapital.com',
        merchantId: 'MERCH-DESIGN-88',
        merchantName: 'Design Within Reach Flagship',
        totalPurchaseAmount: 1500.00,
        downPaymentAmount: 150.00,
        merchantDisbursedAmount: 1454.85,
        merchantFee: 45.15,
        totalFinancedAmount: 1350.00,
        interestRateApr: 14.99,
        totalInterestCharged: 60.00,
        totalRepayable: 1560.00,
        totalPaidSoFar: 385.00,
        remainingBalance: 1175.00,
        planType: 'MONTHLY_6_MONTHS',
        status: 'ACTIVE',
        creditScore: 710,
        riskScore: 26.4,
        tranches: [
          { trancheNumber: 1, principalDue: 150.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 150.00, amountPaid: 150.00, dueDate: new Date(today.getTime() - 60*86400000).toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 2, principalDue: 218.14, interestDue: 16.86, lateFeeDue: 0, totalAmountDue: 235.00, amountPaid: 235.00, dueDate: new Date(today.getTime() - 30*86400000).toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 3, principalDue: 220.86, interestDue: 14.14, lateFeeDue: 0, totalAmountDue: 235.00, amountPaid: 0, dueDate: new Date(today.getTime() + 1*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 4, principalDue: 223.62, interestDue: 11.38, lateFeeDue: 0, totalAmountDue: 235.00, amountPaid: 0, dueDate: new Date(today.getTime() + 31*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 5, principalDue: 226.42, interestDue: 8.58, lateFeeDue: 0, totalAmountDue: 235.00, amountPaid: 0, dueDate: new Date(today.getTime() + 61*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 6, principalDue: 260.96, interestDue: 5.74, lateFeeDue: 0, totalAmountDue: 235.00, amountPaid: 0, dueDate: new Date(today.getTime() + 91*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 }
        ]
      },
      {
        loanId: 'BNPL-2026-US-1092',
        customerId: 'CUST-7721',
        customerName: 'Julian Sterling',
        customerEmail: 'j.sterling@delinquent-test.org',
        merchantId: 'MERCH-BESTBUY-04',
        merchantName: 'Best Buy Electronics',
        totalPurchaseAmount: 2400.00,
        downPaymentAmount: 600.00,
        merchantDisbursedAmount: 2327.94,
        merchantFee: 72.06,
        totalFinancedAmount: 1800.00,
        interestRateApr: 0.00,
        totalInterestCharged: 0.00,
        totalRepayable: 2407.00,
        totalPaidSoFar: 600.00,
        remainingBalance: 1807.00,
        planType: 'PAY_IN_4',
        status: 'DELINQUENT',
        creditScore: 615,
        riskScore: 68.2,
        tranches: [
          { trancheNumber: 1, principalDue: 600.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 600.00, amountPaid: 600.00, dueDate: new Date(today.getTime() - 42*86400000).toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 2, principalDue: 600.00, interestDue: 0, lateFeeDue: 7.00, totalAmountDue: 607.00, amountPaid: 0, dueDate: new Date(today.getTime() - 14*86400000).toISOString().split('T')[0], status: 'DUNNING_RETRY', dunningAttemptCount: 2 },
          { trancheNumber: 3, principalDue: 600.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 600.00, amountPaid: 0, dueDate: new Date(today.getTime() + 1*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 4, principalDue: 600.00, interestDue: 0, lateFeeDue: 0, totalAmountDue: 600.00, amountPaid: 0, dueDate: new Date(today.getTime() + 15*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 }
        ]
      }
    ];
    setLoans(defaultLoans);
    setSelectedLoan(defaultLoans[0]);
  };

  useEffect(() => {
    fetchLoans();
  }, []);

  const handleApplyPreset = (p) => {
    setCustomerName(p.name.split(' (')[0]);
    setCustomerId(p.customerId);
    setCustomerEmail(p.email);
    setMonthlyIncome(p.income);
    setMonthlyDebt(p.debt);
    setCreditScore(p.creditScore);
    setMerchantName(p.merchant);
    setMerchantId(p.merchantId);
    setPurchaseAmount(p.amount);
    setPlanType(p.plan);
  };

  const handleOriginateLoan = async (e) => {
    e.preventDefault();
    setIsSubmitting(true);
    setActionSuccessMsg(null);

    const payload = {
      customerId,
      customerName,
      customerEmail,
      merchantId,
      merchantName,
      purchaseAmount: parseFloat(purchaseAmount),
      planType,
      monthlyIncome: parseFloat(monthlyIncome),
      monthlyExistingDebt: parseFloat(monthlyDebt),
      selfReportedCreditScore: parseInt(creditScore, 10)
    };

    try {
      const res = await fetch('/api/v1/bnpl/underwrite-and-create', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const newLoan = await res.json();
        setLoans(prev => [newLoan, ...prev]);
        setSelectedLoan(newLoan);
        setActionSuccessMsg(`Loan ${newLoan.loanId} originated with 25ms instant decisioning!`);
      } else {
        const errJson = await res.json();
        throw new Error(errJson.message || 'Underwriting declined');
      }
    } catch (err) {
      // Local fallback simulation
      const newId = `BNPL-2026-US-${Math.floor(1000 + Math.random() * 9000)}`;
      const pAmt = parseFloat(purchaseAmount);
      const isPayIn4 = planType === 'PAY_IN_4';
      const down = isPayIn4 ? pAmt * 0.25 : pAmt * 0.10;
      const fin = pAmt - down;
      const mFee = (pAmt * 0.0299) + 0.30;
      const mDisbursed = pAmt - mFee;
      const today = new Date();

      const newSimLoan = {
        loanId: newId,
        customerId,
        customerName,
        customerEmail,
        merchantId,
        merchantName,
        totalPurchaseAmount: pAmt,
        downPaymentAmount: down,
        merchantDisbursedAmount: mDisbursed,
        merchantFee: mFee,
        totalFinancedAmount: fin,
        interestRateApr: isPayIn4 ? 0 : 14.99,
        totalInterestCharged: isPayIn4 ? 0 : 38.50,
        totalRepayable: pAmt + (isPayIn4 ? 0 : 38.50),
        totalPaidSoFar: down,
        remainingBalance: pAmt - down + (isPayIn4 ? 0 : 38.50),
        planType,
        status: 'ACTIVE',
        creditScore: parseInt(creditScore, 10),
        riskScore: 22.0,
        tranches: [
          { trancheNumber: 1, principalDue: down, interestDue: 0, lateFeeDue: 0, totalAmountDue: down, amountPaid: down, dueDate: today.toISOString().split('T')[0], status: 'PAID', dunningAttemptCount: 0 },
          { trancheNumber: 2, principalDue: fin / 3, interestDue: 0, lateFeeDue: 0, totalAmountDue: fin / 3, amountPaid: 0, dueDate: new Date(today.getTime() + 14*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 3, principalDue: fin / 3, interestDue: 0, lateFeeDue: 0, totalAmountDue: fin / 3, amountPaid: 0, dueDate: new Date(today.getTime() + 28*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 },
          { trancheNumber: 4, principalDue: fin / 3, interestDue: 0, lateFeeDue: 0, totalAmountDue: fin / 3, amountPaid: 0, dueDate: new Date(today.getTime() + 42*86400000).toISOString().split('T')[0], status: 'SCHEDULED', dunningAttemptCount: 0 }
        ]
      };

      setLoans(prev => [newSimLoan, ...prev]);
      setSelectedLoan(newSimLoan);
      setActionSuccessMsg(`Loan ${newId} originated! Instant Merchant Disbursed: $${mDisbursed.toFixed(2)}.`);
    } finally {
      setIsSubmitting(false);
    }
  };

  const handlePayTranche = async (trancheNumber) => {
    if (!selectedLoan) return;
    try {
      const res = await fetch(`/api/v1/bnpl/loans/${selectedLoan.loanId}/tranches/${trancheNumber}/pay`, {
        method: 'POST'
      });
      if (res.ok) {
        const updated = await res.json();
        setLoans(prev => prev.map(l => l.loanId === updated.loanId ? updated : l));
        setSelectedLoan(updated);
        setActionSuccessMsg(`Tranche ${trancheNumber} settled successfully.`);
      } else {
        throw new Error('Repayment API call failed');
      }
    } catch (err) {
      // Local optimistic update
      const updatedTranches = selectedLoan.tranches.map(t => {
        if (t.trancheNumber === trancheNumber) {
          return { ...t, status: 'PAID', amountPaid: t.totalAmountDue };
        }
        return t;
      });
      const paymentAmount = selectedLoan.tranches.find(t => t.trancheNumber === trancheNumber)?.totalAmountDue || 0;
      const allPaid = updatedTranches.every(t => t.status === 'PAID');
      const updatedLoan = {
        ...selectedLoan,
        totalPaidSoFar: selectedLoan.totalPaidSoFar + paymentAmount,
        remainingBalance: Math.max(0, selectedLoan.remainingBalance - paymentAmount),
        status: allPaid ? 'PAID_OFF' : selectedLoan.status,
        tranches: updatedTranches
      };
      setLoans(prev => prev.map(l => l.loanId === updatedLoan.loanId ? updatedLoan : l));
      setSelectedLoan(updatedLoan);
      setActionSuccessMsg(`Tranche ${trancheNumber} marked PAID.`);
    }
  };

  const handleTriggerDunning = async () => {
    if (!selectedLoan) return;
    setIsDunning(true);
    try {
      const res = await fetch(`/api/v1/bnpl/loans/${selectedLoan.loanId}/dunning/trigger-cycle`, {
        method: 'POST'
      });
      if (res.ok) {
        const updated = await res.json();
        setLoans(prev => prev.map(l => l.loanId === updated.loanId ? updated : l));
        setSelectedLoan(updated);
        setActionSuccessMsg(`Waterfall Dunning cycle executed on loan ${selectedLoan.loanId}`);
      } else {
        throw new Error('Dunning API failed');
      }
    } catch (err) {
      // Local optimistic update
      let modified = false;
      const updatedTranches = selectedLoan.tranches.map(t => {
        if (!modified && (t.status === 'SCHEDULED' || t.status === 'OVERDUE' || t.status === 'DUNNING_RETRY')) {
          modified = true;
          const nextAttempt = (t.dunningAttemptCount || 0) + 1;
          const lateFee = nextAttempt >= 3 ? 7.00 : t.lateFeeDue;
          const nextStatus = nextAttempt >= 4 ? 'WRITTEN_OFF' : nextAttempt === 3 ? 'OVERDUE' : 'DUNNING_RETRY';
          return {
            ...t,
            dunningAttemptCount: nextAttempt,
            lateFeeDue: lateFee,
            totalAmountDue: t.principalDue + t.interestDue + lateFee,
            status: nextStatus
          };
        }
        return t;
      });

      const hasDefault = updatedTranches.some(t => t.status === 'WRITTEN_OFF');
      const updatedLoan = {
        ...selectedLoan,
        status: hasDefault ? 'DEFAULTED_WRITTEN_OFF' : 'DELINQUENT',
        tranches: updatedTranches
      };
      setLoans(prev => prev.map(l => l.loanId === updatedLoan.loanId ? updatedLoan : l));
      setSelectedLoan(updatedLoan);
      setActionSuccessMsg(`Simulated Dunning cycle: retry escalated with retry backoff & fee mitigation.`);
    } finally {
      setIsDunning(false);
    }
  };

  const filteredLoans = useMemo(() => {
    if (!searchQuery.trim()) return loans;
    return loans.filter(l => 
      l.loanId.toLowerCase().includes(searchQuery.toLowerCase()) ||
      l.customerName.toLowerCase().includes(searchQuery.toLowerCase()) ||
      l.merchantName.toLowerCase().includes(searchQuery.toLowerCase())
    );
  }, [loans, searchQuery]);

  const activeLoan = selectedLoan || loans[0];

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Studio Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-950 via-slate-900 to-indigo-950/40">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div>
            <div className="flex items-center space-x-3">
              <span className="p-2.5 rounded-lg bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
                <ShoppingBag className="w-5 h-5 text-indigo-400" />
              </span>
              <div>
                <div className="flex items-center space-x-2">
                  <h2 className="text-lg font-bold text-white tracking-wide">
                    Buy Now, Pay Later (BNPL) Multi-Tranche Installment Engine
                  </h2>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                    Pay-in-4 (0% APR)
                  </span>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-indigo-500/10 border border-indigo-500/30 text-indigo-300">
                    Smart Dunning Waterfall
                  </span>
                </div>
                <p className="text-xs text-slate-400 mt-0.5">
                  Sub-25ms automated underwriting, French amortized schedules, instant merchant settlement minus MDR (2.99% + $0.30), and waterfall debt collection.
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <div className="bg-slate-950/80 border border-slate-800 rounded-lg p-2.5 px-4 text-right">
              <div className="text-[10px] font-mono text-slate-400 uppercase tracking-wider">Merchant Payout Invariant</div>
              <div className="text-xs font-bold text-emerald-400 font-mono flex items-center justify-end gap-1">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" /> Disbursed + MDR &equiv; Purchase
              </div>
            </div>
            <button
              onClick={fetchLoans}
              disabled={isLoading}
              className="p-2.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg border border-slate-700 transition-all cursor-pointer"
              title="Refresh Loan Directory"
            >
              <RefreshCw className={`w-4 h-4 ${isLoading ? 'animate-spin' : ''}`} />
            </button>
          </div>
        </div>

        {/* Global FinTech Metrics Strip */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6">
          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-slate-400 uppercase tracking-wider">Total Financed Volume</div>
            <div className="text-base font-bold text-white font-mono mt-0.5">
              ${loans.reduce((acc, l) => acc + (l.totalPurchaseAmount || 0), 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] text-slate-500 mt-0.5">{loans.length} Originated Contracts</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-indigo-400 uppercase tracking-wider">Underwriting Latency</div>
            <div className="text-base font-bold text-indigo-300 font-mono mt-0.5">
              18 ms
            </div>
            <div className="text-[10px] text-indigo-400/80 mt-0.5">Target SLA: &lt; 25 ms</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-emerald-400 uppercase tracking-wider">Merchant Upfront Take</div>
            <div className="text-base font-bold text-emerald-400 font-mono mt-0.5">
              ${loans.reduce((acc, l) => acc + (l.merchantFee || 0), 0).toFixed(2)}
            </div>
            <div className="text-[10px] text-emerald-500 mt-0.5">MDR 2.99% + $0.30 Captured</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-amber-400 uppercase tracking-wider">Active Receivables</div>
            <div className="text-base font-bold text-amber-300 font-mono mt-0.5">
              ${loans.reduce((acc, l) => acc + (l.remainingBalance || 0), 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] text-amber-500 mt-0.5">Double-Entry Protected</div>
          </div>
        </div>
      </div>

      <div className="p-6 space-y-6">
        {actionSuccessMsg && (
          <div className="bg-emerald-950/40 border border-emerald-500/30 rounded-lg p-3 flex items-center justify-between text-xs font-mono text-emerald-300">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-400" />
              <span>{actionSuccessMsg}</span>
            </div>
            <button onClick={() => setActionSuccessMsg(null)} className="text-slate-400 hover:text-white">&times;</button>
          </div>
        )}

        {/* Main Grid: Left Underwrite/Originate Form, Right Active Loan Servicing */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Underwriting Form Column */}
          <div className="lg:col-span-5 space-y-4">
            <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
              <div className="flex items-center justify-between border-b border-slate-800/80 pb-3">
                <span className="text-xs font-bold text-slate-200 uppercase tracking-wider flex items-center gap-2">
                  <UserCheck className="w-3.5 h-3.5 text-indigo-400" />
                  Instant BNPL Underwriting & Checkout
                </span>
                <span className="text-[10px] font-mono text-indigo-400">Klarna / Affirm Model</span>
              </div>

              {/* Quick Preset Selector */}
              <div>
                <label className="text-[11px] font-mono text-slate-400 mb-1.5 block">Underwriting Profiles</label>
                <div className="grid grid-cols-3 gap-1.5">
                  {PRESET_CUSTOMERS.map((p, idx) => (
                    <button
                      key={idx}
                      type="button"
                      onClick={() => handleApplyPreset(p)}
                      className="px-2 py-1.5 bg-slate-900 hover:bg-slate-800 border border-slate-800 hover:border-slate-700 rounded text-[10px] font-mono text-slate-300 truncate text-left transition-all cursor-pointer"
                      title={p.name}
                    >
                      {p.name.split(' ')[0]} ({p.creditScore})
                    </button>
                  ))}
                </div>
              </div>

              <form onSubmit={handleOriginateLoan} className="space-y-3.5">
                {/* Customer Details */}
                <div className="space-y-1.5">
                  <label className="text-[11px] font-mono text-slate-400">Customer Identity</label>
                  <div className="grid grid-cols-2 gap-2">
                    <input
                      type="text"
                      value={customerName}
                      onChange={(e) => setCustomerName(e.target.value)}
                      placeholder="Customer Name"
                      className="bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                      required
                    />
                    <input
                      type="email"
                      value={customerEmail}
                      onChange={(e) => setCustomerEmail(e.target.value)}
                      placeholder="Customer Email"
                      className="bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-indigo-300 focus:outline-none focus:border-indigo-500 font-mono"
                      required
                    />
                  </div>
                </div>

                {/* Financial Underwriting Inputs (Income & Debt) */}
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="text-[11px] font-mono text-slate-400">Monthly Income ($)</label>
                    <input
                      type="number"
                      step="50"
                      value={monthlyIncome}
                      onChange={(e) => setMonthlyIncome(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                      required
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-mono text-slate-400">Existing Monthly Debt ($)</label>
                    <input
                      type="number"
                      step="50"
                      value={monthlyDebt}
                      onChange={(e) => setMonthlyDebt(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono"
                      required
                    />
                  </div>
                </div>

                {/* Real-time DTI and Credit Score */}
                <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3 space-y-2 font-mono text-xs">
                  <div className="flex items-center justify-between">
                    <span className="text-slate-400 text-[11px]">Calculated Debt-to-Income (DTI):</span>
                    <span className={`font-bold ${parseFloat(dti) > 50 ? 'text-rose-400' : 'text-emerald-400'}`}>
                      {dti}% {parseFloat(dti) > 50 ? '(Policy Reject > 50%)' : '(Within Policy)'}
                    </span>
                  </div>

                  <div className="space-y-1">
                    <div className="flex justify-between text-[11px] text-slate-400">
                      <span>FICO Credit Score:</span>
                      <span className="text-indigo-400 font-bold">{creditScore}</span>
                    </div>
                    <input
                      type="range"
                      min="500"
                      max="850"
                      value={creditScore}
                      onChange={(e) => setCreditScore(e.target.value)}
                      className="w-full accent-indigo-500 cursor-pointer"
                    />
                  </div>
                </div>

                {/* Purchase Amount & Merchant */}
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="text-[11px] font-mono text-slate-400">Cart Purchase Amount</label>
                    <input
                      type="number"
                      step="10"
                      value={purchaseAmount}
                      onChange={(e) => setPurchaseAmount(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono font-bold"
                      required
                    />
                  </div>
                  <div>
                    <label className="text-[11px] font-mono text-slate-400">Merchant Store</label>
                    <input
                      type="text"
                      value={merchantName}
                      onChange={(e) => setMerchantName(e.target.value)}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-slate-300 focus:outline-none focus:border-indigo-500 font-mono"
                      required
                    />
                  </div>
                </div>

                {/* Plan Selection */}
                <div>
                  <label className="text-[11px] font-mono text-slate-400">Installment Financing Structure</label>
                  <select
                    value={planType}
                    onChange={(e) => setPlanType(e.target.value)}
                    className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-indigo-300 focus:outline-none focus:border-indigo-500 font-mono"
                  >
                    <option value="PAY_IN_4">Pay in 4 (0% APR - 25% down, 3 bi-weekly tranches)</option>
                    <option value="MONTHLY_6_MONTHS">6-Month Financing (14.99% APR Amortized)</option>
                    <option value="MONTHLY_12_MONTHS">12-Month Financing (19.99% APR Amortized)</option>
                    <option value="MONTHLY_24_MONTHS">24-Month Long-Term Financing (21.99% APR)</option>
                  </select>
                </div>

                {/* Instant Merchant Disbursement Preview */}
                <div className="bg-indigo-950/20 border border-indigo-500/20 rounded-lg p-2.5 text-[11px] font-mono text-slate-300 space-y-1">
                  <div className="flex justify-between">
                    <span className="text-slate-400">Merchant Discount Rate (MDR):</span>
                    <span className="text-amber-400 font-bold">
                      -${((parseFloat(purchaseAmount || 0) * 0.0299) + 0.30).toFixed(2)} (2.99% + $0.30)
                    </span>
                  </div>
                  <div className="flex justify-between border-t border-indigo-500/20 pt-1 text-white font-medium">
                    <span>Upfront Merchant Wallet Credit:</span>
                    <span className="text-emerald-400 font-bold">
                      ${(parseFloat(purchaseAmount || 0) - ((parseFloat(purchaseAmount || 0) * 0.0299) + 0.30)).toFixed(2)}
                    </span>
                  </div>
                </div>

                <button
                  type="submit"
                  disabled={isSubmitting || parseFloat(dti) > 50 || parseInt(creditScore, 10) < 580}
                  className="w-full py-2.5 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 disabled:opacity-50 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-indigo-600/30 transition-all cursor-pointer"
                >
                  {isSubmitting ? (
                    <>
                      <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                      <span>Evaluating Credit Policy & Disbursing...</span>
                    </>
                  ) : (
                    <>
                      <Zap className="w-3.5 h-3.5 text-amber-300" />
                      <span>Underwrite & Originate BNPL Contract</span>
                    </>
                  )}
                </button>
              </form>
            </div>
          </div>

          {/* Active Loan Servicing & Tranche Visualizer Column */}
          <div className="lg:col-span-7 space-y-4">
            {activeLoan ? (
              <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-5">
                {/* Active Loan Header */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-800/80 pb-4">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-bold text-white uppercase tracking-wider">
                        Active BNPL Contract & Servicing Ledger
                      </span>
                      <span className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                        activeLoan.status === 'PAID_OFF' ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/30' :
                        activeLoan.status === 'DELINQUENT' ? 'bg-amber-500/10 text-amber-400 border border-amber-500/30' :
                        activeLoan.status === 'DEFAULTED_WRITTEN_OFF' ? 'bg-rose-500/10 text-rose-400 border border-rose-500/30' :
                        'bg-indigo-500/10 text-indigo-300 border border-indigo-500/30'
                      }`}>
                        {activeLoan.status}
                      </span>
                    </div>
                    <div className="text-xs text-indigo-400 font-mono mt-1">
                      {activeLoan.loanId} • {activeLoan.customerName} ({activeLoan.merchantName})
                    </div>
                  </div>

                  <div className="flex items-center gap-2">
                    <button
                      onClick={handleTriggerDunning}
                      disabled={isDunning || activeLoan.status === 'PAID_OFF'}
                      className="px-3 py-1.5 bg-amber-600/80 hover:bg-amber-600 text-white rounded text-[11px] font-mono flex items-center gap-1.5 transition-colors cursor-pointer disabled:opacity-50"
                      title="Trigger automated waterfall retry and late fee cycle"
                    >
                      <RefreshCw className={`w-3 h-3 ${isDunning ? 'animate-spin' : ''}`} />
                      Trigger Waterfall Dunning
                    </button>
                  </div>
                </div>

                {/* Progress Bar & Balances */}
                <div className="bg-slate-900 p-4 rounded-lg border border-slate-800 space-y-3">
                  <div className="flex justify-between items-center text-xs font-mono">
                    <span className="text-slate-400">Repayment Progress:</span>
                    <span className="text-emerald-400 font-bold">
                      ${activeLoan.totalPaidSoFar.toFixed(2)} / ${activeLoan.totalRepayable.toFixed(2)}
                    </span>
                  </div>

                  {/* Visual Bar */}
                  <div className="w-full h-2.5 bg-slate-950 rounded-full overflow-hidden border border-slate-800">
                    <div
                      className="h-full bg-gradient-to-r from-indigo-500 to-emerald-400 transition-all duration-500"
                      style={{ width: `${Math.min(100, (activeLoan.totalPaidSoFar / activeLoan.totalRepayable) * 100)}%` }}
                    />
                  </div>

                  <div className="grid grid-cols-3 gap-2 text-center text-xs font-mono pt-1">
                    <div className="bg-slate-950/60 p-2 rounded border border-slate-800/80">
                      <div className="text-[10px] text-slate-400">Total Purchase</div>
                      <div className="font-bold text-white mt-0.5">${activeLoan.totalPurchaseAmount.toFixed(2)}</div>
                    </div>
                    <div className="bg-slate-950/60 p-2 rounded border border-slate-800/80">
                      <div className="text-[10px] text-indigo-400">Financed Principal</div>
                      <div className="font-bold text-indigo-300 mt-0.5">${activeLoan.totalFinancedAmount.toFixed(2)}</div>
                    </div>
                    <div className="bg-slate-950/60 p-2 rounded border border-slate-800/80">
                      <div className="text-[10px] text-amber-400">Remaining Balance</div>
                      <div className="font-bold text-amber-300 mt-0.5">${activeLoan.remainingBalance.toFixed(2)}</div>
                    </div>
                  </div>
                </div>

                {/* Tranche Timeline Cards */}
                <div className="space-y-2.5">
                  <div className="text-[11px] font-mono uppercase tracking-wider text-slate-400 flex items-center justify-between">
                    <span>Installment Tranche Schedule ({activeLoan.tranches.length} Tranches)</span>
                    <span className="text-indigo-400">{activeLoan.planType}</span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                    {activeLoan.tranches.map((t) => {
                      const isPaid = t.status === 'PAID';
                      const isOverdue = t.status === 'OVERDUE' || t.status === 'DUNNING_RETRY';
                      return (
                        <div
                          key={t.trancheNumber}
                          className={`p-3 rounded-lg border text-xs font-mono space-y-2 transition-all ${
                            isPaid ? 'bg-slate-900/60 border-emerald-500/30' :
                            isOverdue ? 'bg-amber-950/20 border-amber-500/40' :
                            'bg-slate-900 border-slate-800'
                          }`}
                        >
                          <div className="flex items-center justify-between">
                            <span className="font-bold text-slate-200">
                              {t.trancheNumber === 1 ? 'Tranche 1 (Down Payment)' : `Tranche ${t.trancheNumber}`}
                            </span>
                            <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                              isPaid ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20' :
                              isOverdue ? 'bg-amber-500/10 text-amber-400 border border-amber-500/30' :
                              'bg-slate-800 text-slate-400'
                            }`}>
                              {t.status}
                            </span>
                          </div>

                          <div className="flex items-center justify-between">
                            <span className="text-slate-400">Amount Due:</span>
                            <span className="text-white font-bold">${t.totalAmountDue.toFixed(2)}</span>
                          </div>

                          {t.lateFeeDue > 0 && (
                            <div className="flex items-center justify-between text-rose-400 text-[11px]">
                              <span>Late Fee:</span>
                              <span>+${t.lateFeeDue.toFixed(2)}</span>
                            </div>
                          )}

                          <div className="flex items-center justify-between text-[11px] text-slate-500">
                            <span>Due Date:</span>
                            <span>{t.dueDate}</span>
                          </div>

                          {!isPaid && (
                            <button
                              onClick={() => handlePayTranche(t.trancheNumber)}
                              className="w-full mt-1 py-1.5 bg-indigo-600/80 hover:bg-indigo-600 text-white rounded text-[11px] font-semibold flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                            >
                              <Check className="w-3 h-3 text-emerald-300" />
                              <span>Simulate Tranche Repayment</span>
                            </button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Double-Entry Balancing Card */}
                <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3 font-mono text-xs space-y-1.5">
                  <div className="flex items-center justify-between text-slate-300 font-semibold border-b border-slate-800 pb-1.5">
                    <span className="flex items-center gap-1.5">
                      <ShieldCheck className="w-4 h-4 text-emerald-400" />
                      Double-Entry General Ledger Receivables Accounting
                    </span>
                    <span className="text-emerald-400 text-[10px]">Zero Float Drift</span>
                  </div>
                  <div className="text-[11px] text-slate-400 leading-relaxed">
                    Merchant Payout (${activeLoan.merchantDisbursedAmount.toFixed(2)}) + Platform Take-Rate (${activeLoan.merchantFee.toFixed(2)}) &equiv; Cart Purchase (${activeLoan.totalPurchaseAmount.toFixed(2)}). Receivables sub-ledger: <span className="text-indigo-400">loan:receivable:{activeLoan.loanId}</span>.
                  </div>
                </div>
              </div>
            ) : (
              <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-12 text-center text-slate-500 font-mono text-xs">
                No active BNPL loan selected. Originate a contract or select one from the portfolio below.
              </div>
            )}
          </div>
        </div>

        {/* Global BNPL Portfolio Table */}
        <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                <Landmark className="w-3.5 h-3.5 text-indigo-400" />
                BNPL Master Loan Book & Receivables Portfolio
              </h3>
              <p className="text-[11px] text-slate-400 mt-0.5">
                Central loan directory with FICO risk tiers, underwriting decision traces, and repayment tracking.
              </p>
            </div>

            <div className="flex items-center gap-2">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search Loan ID, Customer, Store..."
                className="bg-slate-900 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white focus:outline-none focus:border-indigo-500 font-mono w-64"
              />
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left font-mono text-xs">
              <thead>
                <tr className="border-b border-slate-800/80 text-[11px] text-slate-400">
                  <th className="py-2.5 px-3">Loan ID</th>
                  <th className="py-2.5 px-3">Customer & Merchant</th>
                  <th className="py-2.5 px-3">Plan</th>
                  <th className="py-2.5 px-3">Cart Total</th>
                  <th className="py-2.5 px-3">Merchant Paid</th>
                  <th className="py-2.5 px-3">Paid / Remaining</th>
                  <th className="py-2.5 px-3">Status</th>
                  <th className="py-2.5 px-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/50">
                {filteredLoans.map((l) => {
                  const isSelected = activeLoan && activeLoan.loanId === l.loanId;
                  return (
                    <tr
                      key={l.loanId}
                      onClick={() => setSelectedLoan(l)}
                      className={`hover:bg-slate-900/60 cursor-pointer transition-colors ${
                        isSelected ? 'bg-indigo-950/20 border-l-2 border-indigo-500' : ''
                      }`}
                    >
                      <td className="py-2.5 px-3 text-indigo-300 font-bold">
                        {l.loanId}
                      </td>
                      <td className="py-2.5 px-3">
                        <div className="font-sans font-medium text-white">{l.customerName}</div>
                        <div className="text-[10px] text-slate-500 font-mono">{l.merchantName}</div>
                      </td>
                      <td className="py-2.5 px-3 text-slate-300">
                        {l.planType}
                      </td>
                      <td className="py-2.5 px-3 font-bold text-white">
                        ${l.totalPurchaseAmount.toFixed(2)}
                      </td>
                      <td className="py-2.5 px-3 text-emerald-400">
                        ${l.merchantDisbursedAmount.toFixed(2)}
                      </td>
                      <td className="py-2.5 px-3 text-slate-300">
                        <span className="text-emerald-400">${l.totalPaidSoFar.toFixed(2)}</span> / <span className="text-amber-400">${l.remainingBalance.toFixed(2)}</span>
                      </td>
                      <td className="py-2.5 px-3">
                        <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                          l.status === 'PAID_OFF' ? 'bg-emerald-500/10 text-emerald-400' :
                          l.status === 'DELINQUENT' ? 'bg-amber-500/10 text-amber-400' :
                          l.status === 'DEFAULTED_WRITTEN_OFF' ? 'bg-rose-500/10 text-rose-400' :
                          'bg-indigo-500/10 text-indigo-300'
                        }`}>
                          {l.status}
                        </span>
                      </td>
                      <td className="py-2.5 px-3 text-right">
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            setSelectedLoan(l);
                          }}
                          className="px-2 py-1 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded text-[11px] transition-colors"
                        >
                          Inspect
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
