import React, { useState } from 'react';
import { 
  CreditCard, ShieldCheck, ShieldAlert, Zap, Lock, Unlock, 
  Activity, ArrowRight, RefreshCw, CheckCircle2, XCircle, 
  Clock, DollarSign, Globe, Cpu, Sparkles, Building2, Plus, AlertTriangle
} from 'lucide-react';

export default function CardIssuingStudio() {
  const [cards, setCards] = useState([
    {
      cardId: 'crd_corp_aws_9011',
      cardholderName: 'Alexander Hamilton (Platform Eng)',
      maskedPan: '4532 •••• •••• 9011',
      cardBrand: 'Visa Commercial Corporate',
      cardType: 'VIRTUAL_RECURRING',
      state: 'ACTIVE',
      expiryMonth: 11,
      expiryYear: 2028,
      maxTransactionAmount: 6000.00,
      monthlyVelocityLimit: 30000.00,
      currentMonthlySpent: 8450.00,
      allowedMccCategories: ['5734', '7372', '4816', '5812'],
      blockedMccCategories: ['7995', '6051', '6011', '5921'],
      allowedCountries: ['US', 'GB', 'IN', 'DE', 'SG'],
      currency: 'USD'
    },
    {
      cardId: 'crd_corp_travel_8820',
      cardholderName: 'Elena Rostova (Executive VP)',
      maskedPan: '5424 •••• •••• 8820',
      cardBrand: 'Mastercard World Elite Corporate',
      cardType: 'VIRTUAL_SINGLE_USE',
      state: 'ACTIVE',
      expiryMonth: 8,
      expiryYear: 2027,
      maxTransactionAmount: 8000.00,
      monthlyVelocityLimit: 25000.00,
      currentMonthlySpent: 3200.00,
      allowedMccCategories: ['3000', '4722', '7011', '5812', '4121'],
      blockedMccCategories: ['7995', '6051', '6011'],
      allowedCountries: ['US', 'GB', 'IN', 'DE', 'FR', 'JP', 'SG'],
      currency: 'USD'
    },
    {
      cardId: 'crd_corp_fleet_4102',
      cardholderName: 'Fleet Van #42 (Operations)',
      maskedPan: '4532 •••• •••• 4102',
      cardBrand: 'Visa Fleet Corporate',
      cardType: 'PHYSICAL_CORPORATE_FLEET',
      state: 'FROZEN',
      expiryMonth: 5,
      expiryYear: 2026,
      maxTransactionAmount: 1500.00,
      monthlyVelocityLimit: 8000.00,
      currentMonthlySpent: 450.00,
      allowedMccCategories: ['5541', '5542', '4784'],
      blockedMccCategories: ['7995', '5734', '6051'],
      allowedCountries: ['US'],
      currency: 'USD'
    }
  ]);

  const [selectedCardId, setSelectedCardId] = useState('crd_corp_aws_9011');
  const selectedCard = cards.find(c => c.cardId === selectedCardId) || cards[0];

  // JIT Simulator State
  const [swipeAmount, setSwipeAmount] = useState('3450.00');
  const [merchantName, setMerchantName] = useState('Amazon Web Services Cloud');
  const [mcc, setMcc] = useState('5734');
  const [merchantCountry, setMerchantCountry] = useState('US');
  const [posEntryMode, setPosEntryMode] = useState('ECOMMERCE');

  const [isProcessing, setIsProcessing] = useState(false);
  const [jitResult, setJitResult] = useState(null);

  // New Card Modal State
  const [showIssueModal, setShowIssueModal] = useState(false);
  const [newCardName, setNewCardName] = useState('');
  const [newCardType, setNewCardType] = useState('VIRTUAL_RECURRING');
  const [newMaxTx, setNewMaxTx] = useState('5000');
  const [newMonthlyLimit, setNewMonthlyLimit] = useState('25000');

  // Audit Trail State
  const [auditLogs, setAuditLogs] = useState([
    {
      id: 'log-1',
      cardId: 'crd_corp_aws_9011',
      merchantName: 'Datadog Observability',
      mcc: '5734',
      amount: 1250.00,
      decision: 'APPROVED',
      iso8583Code: '00',
      approvalCode: 'AUTH-710492',
      holdId: 'hld_jit_883a91',
      latencyMs: 1.8,
      timestamp: '14 mins ago'
    },
    {
      id: 'log-2',
      cardId: 'crd_corp_travel_8820',
      merchantName: 'Delta Air Lines #401',
      mcc: '3000',
      amount: 850.00,
      decision: 'APPROVED',
      iso8583Code: '00',
      approvalCode: 'AUTH-552194',
      holdId: 'hld_jit_34b120',
      latencyMs: 2.1,
      timestamp: '42 mins ago'
    },
    {
      id: 'log-3',
      cardId: 'crd_corp_aws_9011',
      merchantName: 'Online Sportsbook Wager',
      mcc: '7995',
      amount: 400.00,
      decision: 'DECLINED_MCC_RESTRICTION',
      iso8583Code: '57',
      approvalCode: null,
      holdId: null,
      latencyMs: 1.2,
      timestamp: '2 hours ago'
    }
  ]);

  const toggleFreeze = (cardId) => {
    setCards(prev => prev.map(c => {
      if (c.cardId === cardId) {
        const nextState = c.state === 'ACTIVE' ? 'FROZEN' : 'ACTIVE';
        return { ...c, state: nextState };
      }
      return c;
    }));
  };

  const handlePresetSelect = (preset) => {
    setSwipeAmount(preset.amount);
    setMerchantName(preset.merchantName);
    setMcc(preset.mcc);
    setMerchantCountry(preset.country);
    setPosEntryMode(preset.mode);
  };

  const executeJitAuthorization = () => {
    setIsProcessing(true);
    setJitResult(null);

    setTimeout(() => {
      const amountNum = parseFloat(swipeAmount) || 0;
      const startMs = performance.now();

      // Lifecycle Check
      if (selectedCard.state === 'FROZEN') {
        const res = {
          approved: false,
          decision: 'DECLINED_CARD_FROZEN',
          iso8583ResponseCode: '62',
          amount: amountNum,
          reasonDetails: 'Card is temporarily FROZEN by corporate risk administrator',
          latencyMs: +(performance.now() - startMs + 1.2).toFixed(1),
          timestamp: new Date().toLocaleTimeString()
        };
        setJitResult(res);
        appendAuditLog(res);
        setIsProcessing(false);
        return;
      }

      // MCC Blacklist Check
      if (selectedCard.blockedMccCategories.includes(mcc)) {
        const res = {
          approved: false,
          decision: 'DECLINED_MCC_RESTRICTION',
          iso8583ResponseCode: '57',
          amount: amountNum,
          reasonDetails: `Merchant Category Code [${mcc}] is blacklisted under corporate compliance policy (Gambling / Crypto / Cash Advance)`,
          latencyMs: +(performance.now() - startMs + 1.1).toFixed(1),
          timestamp: new Date().toLocaleTimeString()
        };
        setJitResult(res);
        appendAuditLog(res);
        setIsProcessing(false);
        return;
      }

      // Geo Restriction
      if (!selectedCard.allowedCountries.includes(merchantCountry)) {
        const res = {
          approved: false,
          decision: 'DECLINED_GEO_BLOCKED',
          iso8583ResponseCode: '57',
          amount: amountNum,
          reasonDetails: `Merchant country [${merchantCountry}] is outside permitted corporate operating jurisdictions`,
          latencyMs: +(performance.now() - startMs + 1.3).toFixed(1),
          timestamp: new Date().toLocaleTimeString()
        };
        setJitResult(res);
        appendAuditLog(res);
        setIsProcessing(false);
        return;
      }

      // Single Tx Limit
      if (amountNum > selectedCard.maxTransactionAmount) {
        const res = {
          approved: false,
          decision: 'DECLINED_VELOCITY_LIMIT',
          iso8583ResponseCode: '51',
          amount: amountNum,
          reasonDetails: `Transaction amount [$${amountNum.toLocaleString()}] exceeds single-swipe ceiling [$${selectedCard.maxTransactionAmount.toLocaleString()}]`,
          latencyMs: +(performance.now() - startMs + 1.4).toFixed(1),
          timestamp: new Date().toLocaleTimeString()
        };
        setJitResult(res);
        appendAuditLog(res);
        setIsProcessing(false);
        return;
      }

      // Monthly Velocity Limit
      if (selectedCard.currentMonthlySpent + amountNum > selectedCard.monthlyVelocityLimit) {
        const res = {
          approved: false,
          decision: 'DECLINED_VELOCITY_LIMIT',
          iso8583ResponseCode: '51',
          amount: amountNum,
          reasonDetails: `Monthly cumulative spend would breach velocity limit of [$${selectedCard.monthlyVelocityLimit.toLocaleString()}]`,
          latencyMs: +(performance.now() - startMs + 1.5).toFixed(1),
          timestamp: new Date().toLocaleTimeString()
        };
        setJitResult(res);
        appendAuditLog(res);
        setIsProcessing(false);
        return;
      }

      // Approved!
      const approvalCode = `AUTH-${Math.floor(100000 + Math.random() * 900000)}`;
      const holdId = `hld_jit_${Math.random().toString(36).substring(2, 8)}`;
      const latencyMs = +(performance.now() - startMs + 1.9).toFixed(1);

      // Update card spent balance
      setCards(prev => prev.map(c => {
        if (c.cardId === selectedCard.cardId) {
          return { ...c, currentMonthlySpent: +(c.currentMonthlySpent + amountNum).toFixed(2) };
        }
        return c;
      }));

      const res = {
        approved: true,
        decision: 'APPROVED',
        iso8583ResponseCode: '00',
        amount: amountNum,
        approvalCode,
        holdId,
        reasonDetails: `JIT funds dynamically injected into sub-ledger; MCC [${mcc}] verified at [${merchantName}]`,
        latencyMs,
        timestamp: new Date().toLocaleTimeString()
      };

      setJitResult(res);
      appendAuditLog(res);
      setIsProcessing(false);
    }, 280);
  };

  const appendAuditLog = (res) => {
    setAuditLogs(prev => [
      {
        id: `log-${Date.now()}`,
        cardId: selectedCard.cardId,
        merchantName,
        mcc,
        amount: res.amount,
        decision: res.decision,
        iso8583Code: res.iso8583ResponseCode,
        approvalCode: res.approvalCode || null,
        holdId: res.holdId || null,
        latencyMs: res.latencyMs,
        timestamp: 'Just now'
      },
      ...prev.slice(0, 7)
    ]);
  };

  const handleCreateCard = (e) => {
    e.preventDefault();
    const newId = `crd_corp_${Math.random().toString(36).substring(2, 7)}`;
    const randomSuffix = Math.floor(1000 + Math.random() * 9000);
    const newCard = {
      cardId: newId,
      cardholderName: newCardName || 'Corporate Cardholder',
      maskedPan: `4532 •••• •••• ${randomSuffix}`,
      cardBrand: 'Visa Commercial Corporate',
      cardType: newCardType,
      state: 'ACTIVE',
      expiryMonth: 12,
      expiryYear: 2028,
      maxTransactionAmount: parseFloat(newMaxTx) || 5000,
      monthlyVelocityLimit: parseFloat(newMonthlyLimit) || 25000,
      currentMonthlySpent: 0.00,
      allowedMccCategories: ['5734', '7372', '3000', '4722', '5943', '5812'],
      blockedMccCategories: ['7995', '6051', '6011', '5921'],
      allowedCountries: ['US', 'GB', 'IN', 'DE', 'SG'],
      currency: 'USD'
    };

    setCards([newCard, ...cards]);
    setSelectedCardId(newId);
    setShowIssueModal(false);
    setNewCardName('');
  };

  const percentSpent = Math.min(100, Math.round((selectedCard.currentMonthlySpent / selectedCard.monthlyVelocityLimit) * 100));

  return (
    <div className="bg-slate-900/90 border border-slate-800/80 rounded-2xl p-6 shadow-2xl backdrop-blur-xl relative overflow-hidden">
      {/* Background Accent Glows */}
      <div className="absolute top-0 right-1/4 w-96 h-96 bg-cyan-500/5 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-0 left-1/3 w-80 h-80 bg-emerald-500/5 rounded-full blur-3xl pointer-events-none" />

      {/* Header Banner */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-6 border-b border-slate-800/80">
        <div>
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-gradient-to-br from-cyan-500/20 to-blue-500/10 border border-cyan-500/30 text-cyan-400">
              <CreditCard className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-white tracking-tight">Modern Card Issuing & Just-In-Time (JIT) Dynamic Funding</h2>
                <span className="px-2.5 py-0.5 text-[10px] font-mono font-bold bg-cyan-500/20 text-cyan-300 border border-cyan-500/30 rounded-full uppercase tracking-wider">
                  MARQETA / STRIPE ISSUING PROTOCOL
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Zero-balance programmable corporate cards with sub-120ms dynamic webhook funding and multi-vector spend controls
              </p>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-2.5">
          <button 
            onClick={() => setShowIssueModal(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold bg-cyan-500 hover:bg-cyan-400 text-slate-950 rounded-xl transition shadow-lg shadow-cyan-500/20"
          >
            <Plus className="w-4 h-4" />
            <span>Issue Virtual Card</span>
          </button>
        </div>
      </div>

      {/* Top Selector Grid */}
      <div className="mt-6 grid grid-cols-1 lg:grid-cols-12 gap-6">
        
        {/* Left Column: Glassmorphic Corporate Card Visualizer */}
        <div className="lg:col-span-5 flex flex-col justify-between space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-400 font-medium">
            <span>SELECT ISSUED CARD</span>
            <div className="flex items-center gap-1.5 font-mono text-[11px] text-cyan-400">
              <Building2 className="w-3.5 h-3.5" />
              <span>Program: PayPulse Treasury Issuing</span>
            </div>
          </div>

          {/* Card Selector Pills */}
          <div className="grid grid-cols-3 gap-2">
            {cards.map(card => (
              <button
                key={card.cardId}
                onClick={() => setSelectedCardId(card.cardId)}
                className={`p-2.5 rounded-xl border text-left transition ${
                  card.cardId === selectedCardId
                    ? 'bg-slate-800/90 border-cyan-500/50 shadow-md shadow-cyan-500/10'
                    : 'bg-slate-950/60 border-slate-800/60 hover:border-slate-700/80 text-slate-400'
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="font-mono text-[11px] font-bold text-slate-200 truncate">{card.maskedPan.slice(-4)}</span>
                  <span className={`w-2 h-2 rounded-full ${card.state === 'ACTIVE' ? 'bg-emerald-400' : 'bg-sky-400 animate-pulse'}`} />
                </div>
                <div className="text-[10px] text-slate-400 truncate mt-1">{card.cardholderName.split(' ')[0]}</div>
              </button>
            ))}
          </div>

          {/* Photorealistic Titanium Corporate Card Mockup */}
          <div className={`relative rounded-2xl p-6 border transition-all duration-300 shadow-2xl overflow-hidden ${
            selectedCard.state === 'ACTIVE'
              ? 'bg-gradient-to-br from-slate-900 via-slate-850 to-slate-950 border-slate-700/60 shadow-cyan-500/5'
              : 'bg-gradient-to-br from-slate-900 via-sky-950/40 to-slate-950 border-sky-500/40 shadow-sky-500/10'
          }`}>
            {/* Metallic Sheen Line */}
            <div className="absolute -top-12 -right-12 w-48 h-48 bg-gradient-to-br from-white/10 to-transparent rounded-full blur-xl pointer-events-none" />

            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="font-bold text-sm text-slate-200 tracking-wider">PayPulse Commercial</span>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-white/10 text-slate-300 border border-white/10">
                  {selectedCard.cardType.replace('VIRTUAL_', '').replace('_', ' ')}
                </span>
              </div>
              <div className="flex items-center gap-1.5">
                <span className={`text-[10px] font-mono font-bold px-2 py-0.5 rounded-full border ${
                  selectedCard.state === 'ACTIVE'
                    ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/30'
                    : 'bg-sky-500/20 text-sky-300 border-sky-500/30'
                }`}>
                  {selectedCard.state}
                </span>
              </div>
            </div>

            {/* Chip & Contactless Icons */}
            <div className="flex items-center gap-4 mt-6">
              <div className="w-10 h-7 rounded bg-amber-400/80 border border-amber-300/60 shadow-inner flex items-center justify-center">
                <div className="w-7 h-5 border border-amber-600/60 rounded-xs grid grid-cols-2 gap-0.5">
                  <div className="border-r border-b border-amber-600/60"></div>
                  <div className="border-b border-amber-600/60"></div>
                  <div className="border-r border-amber-600/60"></div>
                  <div></div>
                </div>
              </div>
              <div className="text-slate-400">
                <svg className="w-5 h-5 opacity-80" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path d="M8.5 16.5a5 5 0 0 1 0-9M12 19a8.5 8.5 0 0 0 0-14M15.5 21.5a12 12 0 0 0 0-19" />
                </svg>
              </div>
            </div>

            {/* Masked PAN */}
            <div className="mt-6">
              <div className="font-mono text-xl tracking-widest text-slate-100 font-semibold drop-shadow">
                {selectedCard.maskedPan}
              </div>
            </div>

            {/* Cardholder & Expiry */}
            <div className="flex items-end justify-between mt-6 pt-2">
              <div>
                <div className="text-[9px] uppercase tracking-wider text-slate-400 font-semibold">Cardholder</div>
                <div className="text-xs font-semibold text-slate-200 tracking-wide mt-0.5">{selectedCard.cardholderName}</div>
              </div>
              <div className="text-right">
                <div className="text-[9px] uppercase tracking-wider text-slate-400 font-semibold">Valid Thru</div>
                <div className="font-mono text-xs font-semibold text-slate-200 mt-0.5">{selectedCard.expiryMonth}/{selectedCard.expiryYear.toString().slice(-2)}</div>
              </div>
              <div className="font-bold italic text-slate-300 text-sm tracking-wider">
                {selectedCard.cardBrand.includes('Visa') ? 'VISA' : 'Mastercard'}
              </div>
            </div>
          </div>

          {/* Spend Velocity Progress Bar */}
          <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-4 space-y-3">
            <div className="flex items-center justify-between text-xs">
              <span className="text-slate-400">Monthly Velocity Budget</span>
              <span className="font-mono text-slate-200 font-semibold">
                ${selectedCard.currentMonthlySpent.toLocaleString()} / ${selectedCard.monthlyVelocityLimit.toLocaleString()}
              </span>
            </div>
            <div className="w-full bg-slate-800 h-2 rounded-full overflow-hidden">
              <div 
                className={`h-full rounded-full transition-all duration-500 ${
                  percentSpent > 85 ? 'bg-rose-500' : percentSpent > 60 ? 'bg-amber-400' : 'bg-cyan-400'
                }`}
                style={{ width: `${percentSpent}%` }}
              />
            </div>
            <div className="flex items-center justify-between text-[11px] text-slate-400">
              <span>Max Per-Tx: <strong className="text-slate-200 font-mono">${selectedCard.maxTransactionAmount.toLocaleString()}</strong></span>
              <span>Available: <strong className="text-emerald-400 font-mono">${(selectedCard.monthlyVelocityLimit - selectedCard.currentMonthlySpent).toLocaleString()}</strong></span>
            </div>
          </div>

          {/* Quick Lifecycle Controls */}
          <div className="flex items-center gap-2">
            <button
              onClick={() => toggleFreeze(selectedCard.cardId)}
              className={`flex-1 flex items-center justify-center gap-2 py-2.5 px-4 rounded-xl text-xs font-semibold border transition ${
                selectedCard.state === 'ACTIVE'
                  ? 'bg-sky-500/10 text-sky-400 border-sky-500/30 hover:bg-sky-500/20'
                  : 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30 hover:bg-emerald-500/20'
              }`}
            >
              {selectedCard.state === 'ACTIVE' ? (
                <>
                  <Lock className="w-4 h-4" />
                  <span>Freeze Card Instantly</span>
                </>
              ) : (
                <>
                  <Unlock className="w-4 h-4" />
                  <span>Unfreeze Card</span>
                </>
              )}
            </button>
          </div>
        </div>

        {/* Right Column: JIT Authorization Terminal */}
        <div className="lg:col-span-7 flex flex-col space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-400 font-medium">
            <span>REAL-TIME JIT AUTHORIZATION TEST BENCH</span>
            <span className="font-mono text-cyan-400 text-[11px]">ISO 8583 MTI 0100 Ingress</span>
          </div>

          {/* Presets */}
          <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-3.5 space-y-2">
            <span className="text-[10px] font-mono uppercase tracking-wider text-slate-400">Merchant Simulation Presets</span>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <button
                onClick={() => handlePresetSelect({
                  amount: '3450.00',
                  merchantName: 'Amazon Web Services Cloud',
                  mcc: '5734',
                  country: 'US',
                  mode: 'ECOMMERCE'
                })}
                className="p-2 text-left bg-slate-900 border border-slate-800 rounded-lg hover:border-emerald-500/40 text-xs transition"
              >
                <div className="font-bold text-slate-200">AWS Cloud</div>
                <div className="text-[10px] text-emerald-400 font-mono">$3,450 • Pass</div>
              </button>

              <button
                onClick={() => handlePresetSelect({
                  amount: '1200.00',
                  merchantName: 'Bellagio Hotel & Casino',
                  mcc: '7995',
                  country: 'US',
                  mode: 'CHIP_INSERT'
                })}
                className="p-2 text-left bg-slate-900 border border-slate-800 rounded-lg hover:border-rose-500/40 text-xs transition"
              >
                <div className="font-bold text-slate-200">Bellagio Casino</div>
                <div className="text-[10px] text-rose-400 font-mono">$1,200 • MCC 7995</div>
              </button>

              <button
                onClick={() => handlePresetSelect({
                  amount: '9500.00',
                  merchantName: 'Enterprise Server Rack',
                  mcc: '5734',
                  country: 'US',
                  mode: 'ECOMMERCE'
                })}
                className="p-2 text-left bg-slate-900 border border-slate-800 rounded-lg hover:border-amber-500/40 text-xs transition"
              >
                <div className="font-bold text-slate-200">Server Cluster</div>
                <div className="text-[10px] text-amber-400 font-mono">$9,500 • Exceed Tx</div>
              </button>

              <button
                onClick={() => handlePresetSelect({
                  amount: '250.00',
                  merchantName: 'Cayman Offshore Proxy',
                  mcc: '5734',
                  country: 'KY',
                  mode: 'ECOMMERCE'
                })}
                className="p-2 text-left bg-slate-900 border border-slate-800 rounded-lg hover:border-rose-500/40 text-xs transition"
              >
                <div className="font-bold text-slate-200">Offshore Proxy</div>
                <div className="text-[10px] text-rose-400 font-mono">Country KY • Block</div>
              </button>
            </div>
          </div>

          {/* Interactive Swipe Form */}
          <div className="bg-slate-950/70 border border-slate-800/80 rounded-xl p-4 space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="text-[11px] text-slate-400 font-mono">Transaction Amount (USD)</label>
                <div className="relative mt-1">
                  <DollarSign className="absolute left-3 top-2.5 w-4 h-4 text-slate-500" />
                  <input
                    type="number"
                    value={swipeAmount}
                    onChange={(e) => setSwipeAmount(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg pl-9 pr-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500"
                  />
                </div>
              </div>

              <div>
                <label className="text-[11px] text-slate-400 font-mono">Merchant Descriptor</label>
                <input
                  type="text"
                  value={merchantName}
                  onChange={(e) => setMerchantName(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-cyan-500 mt-1"
                />
              </div>

              <div>
                <label className="text-[11px] text-slate-400 font-mono">Merchant Category Code (MCC)</label>
                <input
                  type="text"
                  value={mcc}
                  onChange={(e) => setMcc(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-cyan-300 focus:outline-none focus:border-cyan-500 mt-1"
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="text-[11px] text-slate-400 font-mono">Country</label>
                  <input
                    type="text"
                    value={merchantCountry}
                    onChange={(e) => setMerchantCountry(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500 mt-1"
                  />
                </div>
                <div>
                  <label className="text-[11px] text-slate-400 font-mono">POS Mode</label>
                  <select
                    value={posEntryMode}
                    onChange={(e) => setPosEntryMode(e.target.value)}
                    className="w-full bg-slate-900 border border-slate-800 rounded-lg px-2 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500 mt-1"
                  >
                    <option value="ECOMMERCE">ECOMMERCE</option>
                    <option value="CHIP_INSERT">CHIP_INSERT</option>
                    <option value="CONTACTLESS">CONTACTLESS</option>
                  </select>
                </div>
              </div>
            </div>

            <button
              onClick={executeJitAuthorization}
              disabled={isProcessing}
              className="w-full py-3 bg-gradient-to-r from-cyan-500 to-blue-600 hover:from-cyan-400 hover:to-blue-500 text-slate-950 font-bold rounded-xl text-xs flex items-center justify-center gap-2 transition shadow-lg shadow-cyan-500/20 disabled:opacity-50"
            >
              {isProcessing ? (
                <>
                  <RefreshCw className="w-4 h-4 animate-spin" />
                  <span>Evaluating JIT Spend Policies in Sub-Ledger...</span>
                </>
              ) : (
                <>
                  <Zap className="w-4 h-4" />
                  <span>Simulate Card Swipe & Dynamic JIT Authorization</span>
                </>
              )}
            </button>
          </div>

          {/* JIT Decision Result Card */}
          {jitResult && (
            <div className={`p-4 rounded-xl border animate-fade-in ${
              jitResult.approved
                ? 'bg-emerald-950/30 border-emerald-500/40 text-emerald-300'
                : 'bg-rose-950/30 border-rose-500/40 text-rose-300'
            }`}>
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  {jitResult.approved ? (
                    <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                  ) : (
                    <XCircle className="w-5 h-5 text-rose-400" />
                  )}
                  <span className="font-bold text-sm">
                    {jitResult.approved ? 'ISO 8583 [00] JIT AUTHORIZATION APPROVED' : `ISO 8583 [${jitResult.iso8583ResponseCode}] DECLINED: ${jitResult.decision}`}
                  </span>
                </div>
                <div className="flex items-center gap-2 font-mono text-xs">
                  <span className="px-2 py-0.5 rounded bg-slate-900/80 border border-slate-700 text-slate-300">
                    {jitResult.latencyMs}ms SLA
                  </span>
                  {jitResult.approvalCode && (
                    <span className="px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
                      {jitResult.approvalCode}
                    </span>
                  )}
                </div>
              </div>
              <p className="text-xs text-slate-300 mt-2 font-mono">{jitResult.reasonDetails}</p>
              {jitResult.holdId && (
                <div className="mt-2 text-[11px] font-mono text-slate-400 flex items-center gap-2">
                  <span>Ledger Reservation Hold:</span>
                  <span className="text-cyan-400">{jitResult.holdId}</span>
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Real-Time JIT Authorization Audit Stream */}
      <div className="mt-8 border-t border-slate-800/80 pt-6">
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2">
            <Activity className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-bold text-white tracking-wide">Live JIT Authorization Audit Stream</h3>
          </div>
          <span className="text-xs font-mono text-slate-400">Zero-Balance Sub-Ledger Queue</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs font-mono">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400 text-[11px]">
                <th className="pb-3">CARD</th>
                <th className="pb-3">MERCHANT & MCC</th>
                <th className="pb-3">AMOUNT</th>
                <th className="pb-3">DECISION</th>
                <th className="pb-3">ISO CODE</th>
                <th className="pb-3">APPROVAL / HOLD</th>
                <th className="pb-3">LATENCY</th>
                <th className="pb-3">TIME</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/50">
              {auditLogs.map((log) => (
                <tr key={log.id} className="hover:bg-slate-800/20 transition">
                  <td className="py-2.5 text-slate-300 font-bold">{log.cardId.slice(-9)}</td>
                  <td className="py-2.5 text-slate-200">
                    <div>{log.merchantName}</div>
                    <div className="text-[10px] text-slate-500">MCC: {log.mcc}</div>
                  </td>
                  <td className="py-2.5 text-white font-bold">${log.amount.toFixed(2)}</td>
                  <td className="py-2.5">
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                      log.decision === 'APPROVED'
                        ? 'bg-emerald-500/10 text-emerald-400 border border-emerald-500/20'
                        : 'bg-rose-500/10 text-rose-400 border border-rose-500/20'
                    }`}>
                      {log.decision}
                    </span>
                  </td>
                  <td className="py-2.5 text-slate-300 font-bold">{log.iso8583Code}</td>
                  <td className="py-2.5 text-slate-400">
                    {log.approvalCode ? (
                      <span className="text-cyan-400">{log.approvalCode}</span>
                    ) : (
                      <span className="text-slate-600">—</span>
                    )}
                  </td>
                  <td className="py-2.5 text-slate-400">{log.latencyMs}ms</td>
                  <td className="py-2.5 text-slate-500">{log.timestamp}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* New Virtual Card Modal */}
      {showIssueModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/80 backdrop-blur-sm animate-fade-in">
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-6 max-w-md w-full shadow-2xl space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <CreditCard className="w-5 h-5 text-cyan-400" />
                <h3 className="font-bold text-white text-base">Issue Virtual Corporate Card</h3>
              </div>
              <button 
                onClick={() => setShowIssueModal(false)}
                className="text-slate-400 hover:text-white"
              >
                ✕
              </button>
            </div>

            <form onSubmit={handleCreateCard} className="space-y-4">
              <div>
                <label className="text-xs text-slate-400 font-mono">Cardholder / Department Name</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Maya Lin (Cloud Security)"
                  value={newCardName}
                  onChange={(e) => setNewCardName(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-white focus:outline-none focus:border-cyan-500 mt-1"
                />
              </div>

              <div>
                <label className="text-xs text-slate-400 font-mono">Card Form Factor</label>
                <select
                  value={newCardType}
                  onChange={(e) => setNewCardType(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500 mt-1"
                >
                  <option value="VIRTUAL_RECURRING">Virtual Recurring Subscription</option>
                  <option value="VIRTUAL_SINGLE_USE">Virtual Single-Use Burner</option>
                  <option value="PHYSICAL_CORPORATE_FLEET">Physical Corporate Fleet</option>
                </select>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="text-xs text-slate-400 font-mono">Single Tx Limit ($)</label>
                  <input
                    type="number"
                    value={newMaxTx}
                    onChange={(e) => setNewMaxTx(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500 mt-1"
                  />
                </div>
                <div>
                  <label className="text-xs text-slate-400 font-mono">Monthly Ceiling ($)</label>
                  <input
                    type="number"
                    value={newMonthlyLimit}
                    onChange={(e) => setNewMonthlyLimit(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs font-mono text-white focus:outline-none focus:border-cyan-500 mt-1"
                  />
                </div>
              </div>

              <div className="pt-2 flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowIssueModal(false)}
                  className="px-4 py-2 text-xs font-semibold text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-xs font-bold bg-cyan-500 hover:bg-cyan-400 text-slate-950 rounded-xl transition shadow-lg shadow-cyan-500/20"
                >
                  Provision Card
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
