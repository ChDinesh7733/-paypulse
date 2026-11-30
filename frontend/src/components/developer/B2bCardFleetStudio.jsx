import React, { useState } from 'react';
import { 
  CreditCard, Flame, Lock, ShieldCheck, ShieldAlert, 
  CheckCircle2, AlertTriangle, Plus, RefreshCw, Zap, 
  DollarSign, Building, Sparkles, Ban, ArrowRight, Eye, 
  Tag, Calendar, Check
} from 'lucide-react';

const INITIAL_FLEET = [
  {
    cardId: 'card_b2b_aws_ghost',
    cardholderName: 'DevOps Infrastructure Pool',
    department: 'Engineering',
    cardType: 'MERCHANT_LOCKED_GHOST',
    cardStatus: 'ACTIVE',
    maskedPan: '4000 1234 5678 9010',
    cardToken: 'tok_b2b_aws_01',
    expiryMonthYear: '12/28',
    monthlyVelocityLimit: 25000,
    maxSingleTxAmount: 10000,
    lockedMerchantDescriptor: 'Amazon Web Services',
    allowedMccs: ['7372', '5734'],
    lifetimeSpend: 14250,
    availableLimit: 10750,
    gradient: 'from-amber-600 via-yellow-600 to-amber-700'
  },
  {
    cardId: 'card_b2b_burner_figma',
    cardholderName: 'Sarah Lin (Design Lead)',
    department: 'Product Design',
    cardType: 'SINGLE_USE_BURNER',
    cardStatus: 'ACTIVE',
    maskedPan: '4111 2222 3333 4444',
    cardToken: 'tok_b2b_burner_02',
    expiryMonthYear: '06/27',
    monthlyVelocityLimit: 300,
    maxSingleTxAmount: 300,
    lockedMerchantDescriptor: null,
    allowedMccs: [],
    lifetimeSpend: 0,
    availableLimit: 300,
    gradient: 'from-rose-600 via-pink-600 to-rose-700'
  },
  {
    cardId: 'card_b2b_marketing_team',
    cardholderName: 'Alex Rivera (Growth VP)',
    department: 'Marketing & Growth',
    cardType: 'DEPARTMENTAL_EXPENSE',
    cardStatus: 'ACTIVE',
    maskedPan: '4242 5555 6666 7777',
    cardToken: 'tok_b2b_mkt_03',
    expiryMonthYear: '09/27',
    monthlyVelocityLimit: 15000,
    maxSingleTxAmount: 5000,
    lockedMerchantDescriptor: null,
    allowedMccs: [],
    lifetimeSpend: 4200,
    availableLimit: 10800,
    gradient: 'from-indigo-600 via-purple-600 to-indigo-800'
  }
];

export default function B2bCardFleetStudio() {
  const [cards, setCards] = useState(INITIAL_FLEET);
  const [selectedCardId, setSelectedCardId] = useState('card_b2b_burner_figma');
  const [simMerchant, setSimMerchant] = useState('Figma Design Tool Inc');
  const [simMcc, setSimMcc] = useState('7372');
  const [simAmount, setSimAmount] = useState('150');
  const [isEvaluating, setIsEvaluating] = useState(false);
  const [lastAuthDecision, setLastAuthDecision] = useState(null);
  const [isProvisioning, setIsProvisioning] = useState(false);

  // New Card Form State
  const [newCardholder, setNewCardholder] = useState('');
  const [newDepartment, setNewDepartment] = useState('Engineering');
  const [newCardType, setNewCardType] = useState('SINGLE_USE_BURNER');
  const [newLimit, setNewLimit] = useState('500');
  const [newLockedMerchant, setNewLockedMerchant] = useState('');

  const selectedCard = cards.find(c => c.cardId === selectedCardId) || cards[0];

  // Derived metrics
  const activeCardsCount = cards.filter(c => c.cardStatus === 'ACTIVE').length;
  const burnedCount = cards.filter(c => c.cardStatus === 'BURNED_TERMINATED').length;
  const totalLimit = cards.reduce((sum, c) => sum + c.monthlyVelocityLimit, 0);
  const totalSpend = cards.reduce((sum, c) => sum + c.lifetimeSpend, 0);

  // Card Lifecycle Actions
  const handleToggleFreeze = (cardId) => {
    setCards(prev => prev.map(c => {
      if (c.cardId === cardId) {
        const nextStatus = c.cardStatus === 'ACTIVE' ? 'FROZEN' : 'ACTIVE';
        return { ...c, cardStatus: nextStatus };
      }
      return c;
    }));
  };

  const handleManualBurn = (cardId) => {
    setCards(prev => prev.map(c => {
      if (c.cardId === cardId) {
        return { ...c, cardStatus: 'BURNED_TERMINATED', availableLimit: 0 };
      }
      return c;
    }));
  };

  // Webhook Evaluation Simulation
  const handleFireWebhook = () => {
    setIsEvaluating(true);
    setTimeout(() => {
      const amt = parseFloat(simAmount) || 0;
      let status = 'APPROVED';
      let code = '00 (Approved)';
      let reason = 'In-Policy Corporate Spend Approved';
      let postStatus = selectedCard.cardStatus;

      // 1. Status Check
      if (selectedCard.cardStatus === 'BURNED_TERMINATED') {
        status = 'DECLINED';
        code = '54 (Expired / Burned Card)';
        reason = 'Single-use card was previously burned and terminated';
      } else if (selectedCard.cardStatus === 'FROZEN') {
        status = 'DECLINED';
        code = '62 (Restricted Card)';
        reason = 'Card is temporarily frozen by corporate finance administrator';
      } else if (amt > selectedCard.maxSingleTxAmount) {
        status = 'DECLINED';
        code = '51 (Limit Exceeded)';
        reason = `Amount $${amt} exceeds max single-transaction ceiling of $${selectedCard.maxSingleTxAmount}`;
      } else if (amt > selectedCard.availableLimit) {
        status = 'DECLINED';
        code = '51 (Insufficient Funds)';
        reason = `Requested $${amt} exceeds remaining available envelope of $${selectedCard.availableLimit}`;
      } else if (selectedCard.cardType === 'MERCHANT_LOCKED_GHOST' && selectedCard.lockedMerchantDescriptor) {
        if (!simMerchant.toLowerCase().includes(selectedCard.lockedMerchantDescriptor.toLowerCase())) {
          status = 'DECLINED';
          code = '57 (Not Permitted)';
          reason = `Merchant descriptor mismatch: Locked to '${selectedCard.lockedMerchantDescriptor}' (received '${simMerchant}')`;
        }
      } else if (simMcc === '7995' || simMcc === '5921') {
        status = 'DECLINED';
        code = '57 (MCC Blocked)';
        reason = `Prohibited MCC category (${simMcc}) blocked by corporate spend policy`;
      }

      // If approved, mutate card
      if (status === 'APPROVED') {
        if (selectedCard.cardType === 'SINGLE_USE_BURNER') {
          postStatus = 'BURNED_TERMINATED';
          reason = 'Approved (ISO 00) - Single-Use Burner Auto-Terminated';
        }
        setCards(prev => prev.map(c => {
          if (c.cardId === selectedCard.cardId) {
            return {
              ...c,
              lifetimeSpend: c.lifetimeSpend + amt,
              availableLimit: Math.max(0, c.availableLimit - amt),
              cardStatus: postStatus
            };
          }
          return c;
        }));
      }

      setLastAuthDecision({
        authId: 'auth_b2b_' + Math.random().toString(36).substring(2, 9),
        status,
        code,
        reason,
        amount: amt,
        postStatus,
        latency: '18 ms',
        timestamp: new Date().toLocaleTimeString()
      });

      setIsEvaluating(false);
    }, 400);
  };

  // Provisioning Submission
  const handleProvisionSubmit = (e) => {
    e.preventDefault();
    if (!newCardholder) return;

    const limitNum = parseFloat(newLimit) || 1000;
    const gradients = [
      'from-cyan-600 via-blue-600 to-cyan-800',
      'from-emerald-600 via-teal-600 to-emerald-800',
      'from-violet-600 via-purple-600 to-violet-800'
    ];
    const pickedGradient = gradients[cards.length % gradients.length];

    const newCard = {
      cardId: 'card_b2b_' + Math.random().toString(36).substring(2, 9),
      cardholderName: newCardholder,
      department: newDepartment,
      cardType: newCardType,
      cardStatus: 'ACTIVE',
      maskedPan: '4' + Math.floor(100 + Math.random() * 899) + ' ' + Math.floor(1000 + Math.random() * 8999) + ' ' + Math.floor(1000 + Math.random() * 8999) + ' ' + Math.floor(1000 + Math.random() * 8999),
      cardToken: 'tok_b2b_' + Math.random().toString(36).substring(2, 10),
      expiryMonthYear: '12/28',
      monthlyVelocityLimit: limitNum,
      maxSingleTxAmount: limitNum,
      lockedMerchantDescriptor: newCardType === 'MERCHANT_LOCKED_GHOST' ? newLockedMerchant : null,
      allowedMccs: ['7372', '5734'],
      lifetimeSpend: 0,
      availableLimit: limitNum,
      gradient: pickedGradient
    };

    setCards([newCard, ...cards]);
    setSelectedCardId(newCard.cardId);
    setIsProvisioning(false);
    setNewCardholder('');
    setNewLockedMerchant('');
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 text-slate-100 shadow-2xl space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row items-start lg:items-center justify-between gap-4 border-b border-slate-800 pb-5">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 bg-blue-500/10 border border-blue-500/20 rounded-xl text-blue-400">
              <CreditCard className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold tracking-tight text-white">
                  Enterprise B2B Virtual Card Fleet & Spend Rules Engine
                </h2>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  Ramp / Brex Architecture
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/20">
                  Burner Auto-Term
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-1">
                Programmatic virtual card issuing with merchant-locked ghost tokens, single-use auto-burn rules, and sub-50ms webhook authorization interceptors.
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => setIsProvisioning(!isProvisioning)}
            className="px-3.5 py-2 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-500 text-white flex items-center gap-1.5 shadow-lg shadow-blue-600/20 transition-all"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Provision Virtual Card</span>
          </button>
        </div>
      </div>

      {/* Top 4 KPI Metrics */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Active Card Fleet</span>
            <CreditCard className="w-4 h-4 text-blue-400" />
          </div>
          <div className="text-2xl font-bold text-white tracking-tight">
            {activeCardsCount} Active
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            {burnedCount} auto-burned single-use
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Corporate Monthly Budget</span>
            <DollarSign className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-2xl font-bold text-emerald-400 tracking-tight">
            ${totalLimit.toLocaleString()}
          </div>
          <div className="text-[11px] text-emerald-400 mt-1 flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" />
            <span>Enforced across 3 departments</span>
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Month-to-Date Spend</span>
            <Building className="w-4 h-4 text-purple-400" />
          </div>
          <div className="text-2xl font-bold text-purple-400 tracking-tight">
            ${totalSpend.toLocaleString()}
          </div>
          <div className="text-[11px] text-slate-400 mt-1">
            {((totalSpend / totalLimit) * 100).toFixed(1)}% of total budget utilized
          </div>
        </div>

        <div className="bg-slate-950/60 border border-slate-800 rounded-xl p-4">
          <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
            <span>Policy Interceptor Engine</span>
            <ShieldCheck className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-2xl font-bold text-cyan-400 tracking-tight">
            &lt; 25ms SLA
          </div>
          <div className="text-[11px] text-cyan-400 mt-1">
            Zero rogue employee leakages
          </div>
        </div>
      </div>

      {/* Provisioning Drawer */}
      {isProvisioning && (
        <form onSubmit={handleProvisionSubmit} className="bg-slate-950 border border-blue-500/40 rounded-xl p-5 space-y-4 animate-in fade-in">
          <div className="flex items-center justify-between border-b border-slate-800 pb-3">
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <Sparkles className="w-4 h-4 text-blue-400" />
              Programmatic Card Issuance Wizard
            </h3>
            <button
              type="button"
              onClick={() => setIsProvisioning(false)}
              className="text-xs text-slate-400 hover:text-white"
            >
              Cancel
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-4 gap-3 text-xs">
            <div>
              <label className="text-slate-400 mb-1 block">Cardholder Name</label>
              <input
                type="text"
                placeholder="e.g. David Kim"
                value={newCardholder}
                onChange={(e) => setNewCardholder(e.target.value)}
                required
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500"
              />
            </div>
            <div>
              <label className="text-slate-400 mb-1 block">Department</label>
              <select
                value={newDepartment}
                onChange={(e) => setNewDepartment(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500"
              >
                <option value="Engineering">Engineering</option>
                <option value="Product Design">Product Design</option>
                <option value="Marketing & Growth">Marketing & Growth</option>
                <option value="Operations">Operations</option>
              </select>
            </div>
            <div>
              <label className="text-slate-400 mb-1 block">Card Type</label>
              <select
                value={newCardType}
                onChange={(e) => setNewCardType(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500"
              >
                <option value="SINGLE_USE_BURNER">Single-Use Burner</option>
                <option value="MERCHANT_LOCKED_GHOST">Merchant-Locked Ghost</option>
                <option value="DEPARTMENTAL_EXPENSE">Departmental Expense</option>
              </select>
            </div>
            <div>
              <label className="text-slate-400 mb-1 block">Spend Limit ($)</label>
              <input
                type="number"
                value={newLimit}
                onChange={(e) => setNewLimit(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500 font-mono"
              />
            </div>
          </div>

          {newCardType === 'MERCHANT_LOCKED_GHOST' && (
            <div className="text-xs">
              <label className="text-slate-400 mb-1 block">Locked Merchant Descriptor</label>
              <input
                type="text"
                placeholder="e.g. Amazon Web Services, Datadog, Figma"
                value={newLockedMerchant}
                onChange={(e) => setNewLockedMerchant(e.target.value)}
                required
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500"
              />
            </div>
          )}

          <button
            type="submit"
            className="px-4 py-2 bg-blue-600 hover:bg-blue-500 text-white rounded-lg text-xs font-semibold flex items-center gap-1.5 shadow-lg shadow-blue-600/20"
          >
            <Check className="w-3.5 h-3.5" />
            <span>Generate & Activate Virtual Card</span>
          </button>
        </form>
      )}

      {/* Card Fleet Showcase Grid */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
        {cards.map(card => {
          const isSelected = card.cardId === selectedCardId;
          const isBurned = card.cardStatus === 'BURNED_TERMINATED';
          const isFrozen = card.cardStatus === 'FROZEN';

          return (
            <div
              key={card.cardId}
              onClick={() => setSelectedCardId(card.cardId)}
              className={`p-5 rounded-2xl border transition-all cursor-pointer relative overflow-hidden flex flex-col justify-between h-56 ${
                isSelected 
                  ? 'border-blue-500 ring-2 ring-blue-500/20 shadow-xl' 
                  : 'border-slate-800 hover:border-slate-700 bg-slate-950/60'
              } ${isBurned ? 'opacity-60 grayscale-[40%]' : ''}`}
            >
              {/* Background gradient banner */}
              <div className={`absolute top-0 left-0 right-0 h-2 bg-gradient-to-r ${card.gradient}`} />

              <div>
                <div className="flex items-center justify-between">
                  <span className="text-[11px] font-semibold text-slate-400 tracking-wider uppercase">
                    {card.department}
                  </span>
                  {isBurned ? (
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-rose-500/20 text-rose-400 border border-rose-500/30 flex items-center gap-1">
                      <Flame className="w-3 h-3 text-rose-400 animate-pulse" />
                      BURNED
                    </span>
                  ) : isFrozen ? (
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-amber-500/20 text-amber-400 border border-amber-500/30 flex items-center gap-1">
                      <Lock className="w-3 h-3" />
                      FROZEN
                    </span>
                  ) : (
                    <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30">
                      ACTIVE
                    </span>
                  )}
                </div>

                <div className="mt-4">
                  <div className="text-sm font-bold text-white tracking-wide">{card.cardholderName}</div>
                  <div className="text-xs font-mono text-slate-300 tracking-widest mt-1">{card.maskedPan}</div>
                </div>
              </div>

              <div>
                <div className="text-[11px] text-slate-400 flex items-center justify-between mb-1">
                  <span>Available: <strong className="text-emerald-400 font-mono">${card.availableLimit.toLocaleString()}</strong></span>
                  <span>Limit: <strong className="text-white font-mono">${card.monthlyVelocityLimit.toLocaleString()}</strong></span>
                </div>

                {card.lockedMerchantDescriptor && (
                  <div className="text-[10px] text-amber-300/90 truncate flex items-center gap-1 bg-amber-500/10 px-1.5 py-0.5 rounded border border-amber-500/20">
                    <Lock className="w-2.5 h-2.5" />
                    <span>Locked to {card.lockedMerchantDescriptor}</span>
                  </div>
                )}

                {card.cardType === 'SINGLE_USE_BURNER' && (
                  <div className="text-[10px] text-rose-300/90 truncate flex items-center gap-1 bg-rose-500/10 px-1.5 py-0.5 rounded border border-rose-500/20 mt-1">
                    <Flame className="w-2.5 h-2.5" />
                    <span>Auto-burns on 1st auth</span>
                  </div>
                )}

                <div className="flex items-center gap-2 mt-3 pt-2 border-t border-slate-800/80">
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      handleToggleFreeze(card.cardId);
                    }}
                    disabled={isBurned}
                    className="text-[10px] px-2 py-1 rounded bg-slate-800 hover:bg-slate-700 text-slate-200 transition-colors disabled:opacity-30"
                  >
                    {isFrozen ? 'Unfreeze' : 'Freeze'}
                  </button>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      handleManualBurn(card.cardId);
                    }}
                    disabled={isBurned}
                    className="text-[10px] px-2 py-1 rounded bg-rose-500/10 text-rose-400 hover:bg-rose-500/20 border border-rose-500/20 transition-colors disabled:opacity-30 flex items-center gap-1"
                  >
                    <Flame className="w-2.5 h-2.5" />
                    <span>Burn</span>
                  </button>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Real-Time Webhook Simulator Terminal */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-6 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div>
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <Zap className="w-4 h-4 text-blue-400" />
              Sub-50ms Webhook Authorization Simulator (ISO 8583 MTI 0100)
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Simulate an incoming point-of-sale or online card swipe to trigger real-time policy evaluation.
            </p>
          </div>

          <div className="space-y-3 text-xs">
            <div>
              <label className="text-slate-400 block mb-1">Target Card</label>
              <div className="p-2.5 bg-slate-900 border border-slate-800 rounded-lg text-white font-semibold flex justify-between">
                <span>{selectedCard.cardholderName} ({selectedCard.maskedPan})</span>
                <span className="text-blue-400 font-mono">{selectedCard.cardType}</span>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="text-slate-400 block mb-1">Merchant Descriptor</label>
                <input
                  type="text"
                  value={simMerchant}
                  onChange={(e) => setSimMerchant(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500"
                />
              </div>
              <div>
                <label className="text-slate-400 block mb-1">Merchant Category Code (MCC)</label>
                <input
                  type="text"
                  value={simMcc}
                  onChange={(e) => setSimMcc(e.target.value)}
                  placeholder="e.g. 7372 (SaaS), 7995 (Gambling)"
                  className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500 font-mono"
                />
              </div>
            </div>

            <div>
              <label className="text-slate-400 block mb-1">Authorization Amount ($ USD)</label>
              <input
                type="number"
                value={simAmount}
                onChange={(e) => setSimAmount(e.target.value)}
                className="w-full bg-slate-900 border border-slate-800 rounded p-2 text-white focus:outline-none focus:border-blue-500 font-mono"
              />
            </div>

            <button
              onClick={handleFireWebhook}
              disabled={isEvaluating}
              className="w-full py-2.5 bg-blue-600 hover:bg-blue-500 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-blue-600/20 transition-all disabled:opacity-50"
            >
              {isEvaluating ? (
                <>
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                  <span>Evaluating Corporate Spend Rules...</span>
                </>
              ) : (
                <>
                  <Zap className="w-3.5 h-3.5" />
                  <span>Fire ISO 8583 Authorization Webhook (MTI 0100)</span>
                </>
              )}
            </button>
          </div>
        </div>

        {/* Right Column: Webhook Decision Receipt */}
        <div className="lg:col-span-6 bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
          <div>
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <ShieldAlert className="w-4 h-4 text-emerald-400" />
              Real-Time Policy Interceptor Decision
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Live authorization response payload and policy rule justification.
            </p>
          </div>

          {lastAuthDecision ? (
            <div className={`p-4 rounded-xl border text-xs space-y-3 animate-in fade-in ${
              lastAuthDecision.status === 'APPROVED'
                ? 'bg-emerald-500/10 border-emerald-500/30'
                : 'bg-rose-500/10 border-rose-500/30'
            }`}>
              <div className="flex items-center justify-between border-b border-slate-800/80 pb-2">
                <span className="font-bold flex items-center gap-1.5">
                  {lastAuthDecision.status === 'APPROVED' ? (
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                  ) : (
                    <AlertTriangle className="w-4 h-4 text-rose-400" />
                  )}
                  <span className={lastAuthDecision.status === 'APPROVED' ? 'text-emerald-400' : 'text-rose-400'}>
                    {lastAuthDecision.status}: {lastAuthDecision.code}
                  </span>
                </span>
                <span className="font-mono text-[11px] text-slate-400">{lastAuthDecision.latency}</span>
              </div>

              <div className="text-xs text-slate-300">
                <strong>Decision Reason:</strong> {lastAuthDecision.reason}
              </div>

              <div className="grid grid-cols-2 gap-2 text-[11px] font-mono text-slate-400 pt-1 border-t border-slate-800/80">
                <div>Amount: <strong className="text-white">${lastAuthDecision.amount.toFixed(2)}</strong></div>
                <div>Status Post Auth: <strong className="text-white">{lastAuthDecision.postStatus}</strong></div>
              </div>

              {lastAuthDecision.postStatus === 'BURNED_TERMINATED' && (
                <div className="p-2 bg-rose-950/60 border border-rose-500/30 rounded text-[11px] text-rose-300 flex items-center gap-1.5">
                  <Flame className="w-3.5 h-3.5 text-rose-400" />
                  <span>Card Token Permanently Destroyed: No further authorizations permitted.</span>
                </div>
              )}
            </div>
          ) : (
            <div className="p-8 text-center text-slate-500 text-xs border border-dashed border-slate-800 rounded-xl">
              Fire a webhook transaction to inspect real-time policy evaluation.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
