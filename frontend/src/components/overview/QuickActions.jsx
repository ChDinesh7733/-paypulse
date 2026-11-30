import React, { useState } from 'react';
import { Send, ArrowDownToLine, QrCode, CheckCircle2, AlertCircle, Copy, Check, Smartphone, KeyRound, ShieldCheck, Zap } from 'lucide-react';
import Modal from '../common/Modal';
import DoubleSpendModal from '../common/DoubleSpendModal';
import { useWallet } from '../../context/WalletContext';

export default function QuickActions() {
  const { wallet, topUp, sendPayment, formatAmount } = useWallet();

  const [activeModal, setActiveModal] = useState(null); // 'send', 'topup', 'request', 'pin'
  const [isDoubleSpendModalOpen, setIsDoubleSpendModalOpen] = useState(false);

  // Send Money State
  const [recipient, setRecipient] = useState('');
  const [sendAmount, setSendAmount] = useState('');
  const [sendNote, setSendNote] = useState('');
  const [sendError, setSendError] = useState('');
  const [sendSuccess, setSendSuccess] = useState(false);

  // 4-Digit Security PIN State
  const [enteredPin, setEnteredPin] = useState('');
  const [pinError, setPinError] = useState('');
  const DEMO_PIN = '1234';

  // Top Up State
  const [topUpAmount, setTopUpAmount] = useState('');
  const [topUpSuccess, setTopUpSuccess] = useState(false);

  // Request & QR Simulation State
  const [requestAmount, setRequestAmount] = useState('25000');
  const [requestLinkCopied, setRequestLinkCopied] = useState(false);
  const [isScanning, setIsScanning] = useState(false);
  const [scanSuccess, setScanSuccess] = useState(false);

  // Initiate Send Money (Prompts for PIN)
  const handleInitiateSend = (e) => {
    e.preventDefault();
    setSendError('');
    const amt = parseFloat(sendAmount);
    if (!amt || amt <= 0) {
      setSendError('Please enter a valid amount.');
      return;
    }
    if (amt > wallet.balanceInr) {
      setSendError(`Insufficient balance. Maximum available is ₹${wallet.balanceInr.toLocaleString('en-IN')}`);
      return;
    }

    // Open PIN confirmation step
    setEnteredPin('');
    setPinError('');
    setActiveModal('pin');
  };

  // Verify PIN and Execute Transfer
  const handleVerifyPinAndSend = (e) => {
    e.preventDefault();
    if (enteredPin !== DEMO_PIN) {
      setPinError('Invalid Security PIN. (Demo PIN: 1234)');
      return;
    }

    const amt = parseFloat(sendAmount);
    const success = sendPayment({
      recipient: recipient.trim() || 'Beneficiary Core Node',
      amount: amt,
      description: sendNote.trim() || 'Instant disbursement via Redlock Mutex'
    });

    if (success) {
      setSendSuccess(true);
      setActiveModal('send'); // switch back to show success
      setTimeout(() => {
        setSendSuccess(false);
        setActiveModal(null);
        setRecipient('');
        setSendAmount('');
        setSendNote('');
        setEnteredPin('');
      }, 1500);
    }
  };

  const handleTopUp = (e) => {
    e.preventDefault();
    const amt = parseFloat(topUpAmount);
    if (!amt || amt <= 0) return;

    topUp(amt);
    setTopUpSuccess(true);
    setTimeout(() => {
      setTopUpSuccess(false);
      setActiveModal(null);
      setTopUpAmount('');
    }, 1500);
  };

  // Recruiter Showstopper: Simulate Mobile Scan & Auto-Pay
  const handleSimulateMobileScan = async () => {
    setIsScanning(true);
    setScanSuccess(false);

    // Simulate phone camera scan and OCR decode
    await new Promise(r => setTimeout(r, 1200));

    const amt = parseFloat(requestAmount) || 10000;
    topUp(amt); // simulated incoming payment from counterparty

    setIsScanning(false);
    setScanSuccess(true);

    setTimeout(() => {
      setScanSuccess(false);
      setActiveModal(null);
    }, 1800);
  };

  const paymentLink = `https://paypulse.internal/checkout/pay?acc=${wallet.walletId}&amt=${requestAmount || '0'}`;

  return (
    <>
      {/* Quick Action Buttons Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        <button
          onClick={() => setActiveModal('send')}
          className="flex items-center justify-center space-x-2 px-3.5 py-3.5 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white font-medium rounded-xl shadow-lg shadow-indigo-600/20 transition-all duration-200 transform hover:-translate-y-0.5"
        >
          <Send className="w-4 h-4" />
          <span>Send Money (2FA)</span>
        </button>

        <button
          onClick={() => setIsDoubleSpendModalOpen(true)}
          className="flex items-center justify-center space-x-2 px-3.5 py-3.5 bg-gradient-to-r from-amber-600 via-amber-500 to-indigo-600 hover:from-amber-500 hover:to-indigo-500 text-white font-medium rounded-xl shadow-lg shadow-amber-600/20 transition-all duration-200 transform hover:-translate-y-0.5"
        >
          <Zap className="w-4 h-4 text-amber-200 fill-amber-200" />
          <span>Test Double-Spend</span>
        </button>

        <button
          onClick={() => setActiveModal('topup')}
          className="flex items-center justify-center space-x-2 px-3.5 py-3.5 bg-slate-900 hover:bg-slate-800 border border-slate-700/80 text-white font-medium rounded-xl transition-all duration-200 hover:border-slate-600"
        >
          <ArrowDownToLine className="w-4 h-4 text-emerald-400" />
          <span>Top Up Wallet</span>
        </button>

        <button
          onClick={() => setActiveModal('request')}
          className="flex items-center justify-center space-x-2 px-3.5 py-3.5 bg-slate-900 hover:bg-slate-800 border border-slate-700/80 text-white font-medium rounded-xl transition-all duration-200 hover:border-slate-600"
        >
          <QrCode className="w-4 h-4 text-amber-400" />
          <span>QR Payment (Scan)</span>
        </button>
      </div>

      {/* MODAL 1: Send Money Form */}
      <Modal
        isOpen={activeModal === 'send'}
        onClose={() => setActiveModal(null)}
        title="Disburse Payment"
        subtitle="Step 1 of 2: Transaction Parameters • Protected by Redlock"
      >
        {sendSuccess ? (
          <div className="py-8 text-center space-y-3">
            <div className="w-12 h-12 bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 rounded-full flex items-center justify-center mx-auto animate-bounce">
              <CheckCircle2 className="w-6 h-6" />
            </div>
            <h4 className="text-base font-semibold text-white">Payment Disbursed Successfully</h4>
            <p className="text-xs text-slate-400 font-mono">2FA Verified • Kafka Event Emitted • Ledger Debited</p>
          </div>
        ) : (
          <form onSubmit={handleInitiateSend} className="space-y-4">
            {sendError && (
              <div className="flex items-center space-x-2 p-3 bg-red-500/10 border border-red-500/30 rounded-xl text-red-400 text-xs">
                <AlertCircle className="w-4 h-4 flex-shrink-0" />
                <span>{sendError}</span>
              </div>
            )}

            <div>
              <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-1.5">
                Recipient / Escrow Node
              </label>
              <input
                type="text"
                required
                placeholder="e.g. Stripe Settlement Node 04"
                value={recipient}
                onChange={(e) => setRecipient(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none transition-colors"
              />
            </div>

            <div>
              <div className="flex justify-between items-center mb-1.5">
                <label className="block text-xs font-mono uppercase tracking-wider text-slate-400">
                  Amount (INR ₹)
                </label>
                <span className="text-[11px] text-slate-400 font-mono">
                  Avail: ₹{wallet.balanceInr.toLocaleString('en-IN')}
                </span>
              </div>
              <div className="relative">
                <span className="absolute left-3.5 top-2.5 text-slate-400 font-mono">₹</span>
                <input
                  type="number"
                  step="0.01"
                  required
                  placeholder="0.00"
                  value={sendAmount}
                  onChange={(e) => setSendAmount(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl pl-8 pr-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none font-mono transition-colors"
                />
              </div>

              {parseFloat(sendAmount) > 50000 && (
                <div className="mt-2 p-2.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-300 text-xs flex items-start space-x-2">
                  <AlertCircle className="w-4 h-4 flex-shrink-0 mt-0.5 text-amber-400" />
                  <div className="space-y-0.5">
                    <span className="font-bold">Maker-Checker Dual Control Active:</span>
                    <p className="text-[11px] text-slate-300 leading-tight">
                      Amounts &gt; ₹50,000 enter <span className="font-mono text-amber-300 font-semibold">PENDING_APPROVAL</span>. 
                      Requires Admin Checker 4-eyes authorization before UPI rail release.
                    </p>
                  </div>
                </div>
              )}
            </div>

            <div>
              <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-1.5">
                Settlement Purpose / Reference
              </label>
              <input
                type="text"
                placeholder="e.g. Multi-currency liquidity rebalancing"
                value={sendNote}
                onChange={(e) => setSendNote(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 focus:border-indigo-500 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none transition-colors"
              />
            </div>

            <button
              type="submit"
              className="w-full py-3 bg-indigo-600 hover:bg-indigo-500 text-white font-medium rounded-xl transition-colors shadow-lg shadow-indigo-600/20 flex items-center justify-center space-x-2"
            >
              <span>Continue to 2FA PIN Verification</span>
              <KeyRound className="w-4 h-4" />
            </button>
          </form>
        )}
      </Modal>

      {/* MODAL 2: 4-Digit Security PIN Verification */}
      <Modal
        isOpen={activeModal === 'pin'}
        onClose={() => setActiveModal('send')}
        title="2FA Security PIN Verification"
        subtitle="Step 2 of 2: Mandatory authorization before balance deduction"
      >
        <form onSubmit={handleVerifyPinAndSend} className="space-y-4">
          <div className="text-center py-3">
            <div className="w-12 h-12 bg-indigo-500/10 border border-indigo-500/30 text-indigo-400 rounded-2xl flex items-center justify-center mx-auto mb-3">
              <KeyRound className="w-6 h-6" />
            </div>
            <p className="text-xs text-slate-300">
              Transferring <span className="font-mono font-bold text-white">₹{parseFloat(sendAmount || 0).toLocaleString('en-IN')}</span> to <span className="text-indigo-300 font-semibold">{recipient || 'Counterparty'}</span>
            </p>
          </div>

          {pinError && (
            <div className="flex items-center space-x-2 p-3 bg-red-500/10 border border-red-500/30 rounded-xl text-red-400 text-xs">
              <AlertCircle className="w-4 h-4 flex-shrink-0" />
              <span>{pinError}</span>
            </div>
          )}

          <div>
            <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 text-center mb-2">
              Enter 4-Digit Security PIN (Demo: 1234)
            </label>
            <input
              type="password"
              maxLength="4"
              autoFocus
              required
              value={enteredPin}
              onChange={(e) => setEnteredPin(e.target.value)}
              placeholder="••••"
              className="w-36 mx-auto block text-center text-2xl tracking-[1em] font-mono bg-slate-950 border border-slate-700 focus:border-indigo-500 rounded-xl py-2.5 text-white focus:outline-none"
            />
          </div>

          <div className="flex space-x-3 pt-2">
            <button
              type="button"
              onClick={() => setActiveModal('send')}
              className="w-1/3 py-2.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-xl text-xs font-medium transition-colors"
            >
              Back
            </button>
            <button
              type="submit"
              className="w-2/3 py-2.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-xl text-xs font-medium transition-colors shadow-lg shadow-emerald-600/20 flex items-center justify-center space-x-1.5"
            >
              <ShieldCheck className="w-4 h-4" />
              <span>Authorize & Disburse</span>
            </button>
          </div>
        </form>
      </Modal>

      {/* MODAL 3: Top Up */}
      <Modal
        isOpen={activeModal === 'topup'}
        onClose={() => setActiveModal(null)}
        title="Top Up Wallet"
        subtitle="Simulated IMPS / RTGS Direct Reserve Injection"
      >
        {topUpSuccess ? (
          <div className="py-8 text-center space-y-3">
            <div className="w-12 h-12 bg-emerald-500/10 border border-emerald-500/30 text-emerald-400 rounded-full flex items-center justify-center mx-auto animate-bounce">
              <CheckCircle2 className="w-6 h-6" />
            </div>
            <h4 className="text-base font-semibold text-white">Funds Successfully Credited</h4>
            <p className="text-xs text-slate-400 font-mono">New Balance: ₹{wallet.balanceInr.toLocaleString('en-IN')}</p>
          </div>
        ) : (
          <form onSubmit={handleTopUp} className="space-y-4">
            <div>
              <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-2">
                Quick Amounts
              </label>
              <div className="grid grid-cols-4 gap-2 mb-3">
                {[10000, 50000, 100000, 500000].map((amt) => (
                  <button
                    key={amt}
                    type="button"
                    onClick={() => setTopUpAmount(amt.toString())}
                    className="py-1.5 px-2 bg-slate-950 hover:bg-slate-800 border border-slate-800 hover:border-slate-700 text-xs font-mono rounded-lg text-slate-300 transition-colors"
                  >
                    +₹{(amt / 1000).toFixed(0)}k
                  </button>
                ))}
              </div>

              <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-1.5">
                Deposit Amount (INR ₹)
              </label>
              <div className="relative">
                <span className="absolute left-3.5 top-2.5 text-slate-400 font-mono">₹</span>
                <input
                  type="number"
                  required
                  placeholder="50,000"
                  value={topUpAmount}
                  onChange={(e) => setTopUpAmount(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-emerald-500 rounded-xl pl-8 pr-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none font-mono transition-colors"
                />
              </div>
            </div>

            <div className="p-3 bg-slate-950/60 rounded-xl border border-slate-800/80 text-[11px] font-mono text-slate-400">
              <span className="text-slate-300">Method: </span> Reserve Liquidity Inflow (0% Gas Fee)
            </div>

            <button
              type="submit"
              className="w-full py-3 bg-emerald-600 hover:bg-emerald-500 text-white font-medium rounded-xl transition-colors shadow-lg shadow-emerald-600/20"
            >
              Add Funds to Wallet
            </button>
          </form>
        )}
      </Modal>

      {/* MODAL 4: Request Payment with Mobile Scan Simulator */}
      <Modal
        isOpen={activeModal === 'request'}
        onClose={() => setActiveModal(null)}
        title="Dynamic QR Code & Mobile Scan Simulator"
        subtitle="Generate Instant Counterparty Invoice • Simulate Mobile Camera Scan"
      >
        <div className="space-y-4">
          <div>
            <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-1.5">
              Requested Amount (INR ₹)
            </label>
            <div className="relative">
              <span className="absolute left-3.5 top-2.5 text-slate-400 font-mono">₹</span>
              <input
                type="number"
                placeholder="25,000"
                value={requestAmount}
                onChange={(e) => setRequestAmount(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 focus:border-amber-500 rounded-xl pl-8 pr-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none font-mono transition-colors"
              />
            </div>
          </div>

          {/* Dynamic SVG QR Visual */}
          <div className="p-5 bg-slate-950 border border-slate-800 rounded-2xl flex flex-col items-center justify-center space-y-3 relative overflow-hidden">
            {isScanning && (
              <div className="absolute inset-0 bg-indigo-950/80 backdrop-blur-sm flex flex-col items-center justify-center z-20 space-y-2">
                <div className="w-12 h-12 border-4 border-indigo-400 border-t-transparent rounded-full animate-spin" />
                <span className="text-xs font-mono text-indigo-300 font-bold">Scanning QR Code via Mobile App...</span>
              </div>
            )}

            {scanSuccess && (
              <div className="absolute inset-0 bg-emerald-950/90 backdrop-blur-sm flex flex-col items-center justify-center z-20 space-y-2">
                <CheckCircle2 className="w-12 h-12 text-emerald-400 animate-bounce" />
                <span className="text-xs font-mono text-emerald-300 font-bold">Inbound Payment Received: ₹{requestAmount}!</span>
              </div>
            )}

            <div className="w-36 h-36 bg-white rounded-xl p-2.5 flex items-center justify-center shadow-lg">
              <div className="w-full h-full border-4 border-slate-950 flex flex-col items-center justify-center p-1 text-slate-950 font-mono text-[9px] text-center font-bold">
                PAYPULSE<br/>QR INVOICE<br/>₹{requestAmount || '0'}
              </div>
            </div>
            <p className="text-[11px] text-slate-400 font-mono">Dynamic Payload: upi://pay?pa=paypulse@rbi&pn=PayPulse&am={requestAmount || '0'}</p>
          </div>

          {/* Recruiter Showstopper: Simulate Mobile Scan Button */}
          <button
            type="button"
            onClick={handleSimulateMobileScan}
            disabled={isScanning}
            className="w-full py-3 bg-gradient-to-r from-amber-600 to-amber-500 hover:from-amber-500 hover:to-amber-400 text-white font-medium rounded-xl transition-all shadow-lg shadow-amber-600/20 flex items-center justify-center space-x-2"
          >
            <Smartphone className="w-4 h-4" />
            <span>Simulate Mobile Scan & Pay (Instant Settlement)</span>
          </button>

          {/* Shareable Link */}
          <div>
            <label className="block text-xs font-mono uppercase tracking-wider text-slate-400 mb-1.5">
              Shareable Inbound URL
            </label>
            <div className="flex items-center space-x-2">
              <input
                type="text"
                readOnly
                value={paymentLink}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-300 font-mono truncate focus:outline-none"
              />
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(paymentLink);
                  setRequestLinkCopied(true);
                  setTimeout(() => setRequestLinkCopied(false), 2000);
                }}
                className="p-2.5 bg-slate-800 hover:bg-slate-700 rounded-xl text-slate-300 transition-colors flex-shrink-0"
              >
                {requestLinkCopied ? <Check className="w-4 h-4 text-emerald-400" /> : <Copy className="w-4 h-4" />}
              </button>
            </div>
          </div>
        </div>
      </Modal>

      {/* Feature A: Idempotency Explorer Double-Spend Burst Modal */}
      <DoubleSpendModal
        isOpen={isDoubleSpendModalOpen}
        onClose={() => setIsDoubleSpendModalOpen(false)}
      />
    </>
  );
}
