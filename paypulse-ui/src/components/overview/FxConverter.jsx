import React, { useState } from 'react';
import { ArrowLeftRight, TrendingUp, Globe, ShieldCheck, CheckCircle2, RefreshCw, Zap, ArrowDown, DollarSign } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';

// Interbank spot rates (Base: INR)
const FX_RATES = {
  INR: { rate: 1.0, symbol: '₹', name: 'Indian Rupee' },
  USD: { rate: 83.35, symbol: '$', name: 'US Dollar' },
  EUR: { rate: 90.45, symbol: '€', name: 'Euro' },
  GBP: { rate: 105.20, symbol: '£', name: 'British Pound' },
  AED: { rate: 22.70, symbol: 'د.إ', name: 'UAE Dirham' },
  SGD: { rate: 61.80, symbol: 'S$', name: 'Singapore Dollar' }
};

export default function FxConverter() {
  const { wallet, sendPayment } = useWallet();

  // Multi-currency treasury reserves
  const [reserves, setReserves] = useState({
    INR: wallet.balanceInr,
    USD: 4250.00,
    EUR: 1850.00,
    GBP: 920.00
  });

  const [fromCurr, setFromCurr] = useState('USD');
  const [toCurr, setToCurr] = useState('INR');
  const [amount, setAmount] = useState('500');
  const [isSwapping, setIsSwapping] = useState(false);
  const [lastSwapResult, setLastSwapResult] = useState(null);

  // Conversion calculations:
  // Convert fromCurr to INR, then INR to toCurr
  const parsedAmount = parseFloat(amount) || 0;
  const inrEquivalent = parsedAmount * FX_RATES[fromCurr].rate;
  const rawTargetAmount = inrEquivalent / FX_RATES[toCurr].rate;
  
  // Institutional Tier-1 spread fee (0.12%)
  const spreadPercent = 0.0012;
  const spreadFee = rawTargetAmount * spreadPercent;
  const netReceived = Math.max(0, rawTargetAmount - spreadFee);

  const exchangeRate = FX_RATES[fromCurr].rate / FX_RATES[toCurr].rate;

  const handleFlip = () => {
    setFromCurr(toCurr);
    setToCurr(fromCurr);
  };

  const handleExecuteSwap = async () => {
    if (parsedAmount <= 0) return;
    setIsSwapping(true);
    setLastSwapResult(null);

    await new Promise(r => setTimeout(r, 650));

    // Update reserves
    setReserves(prev => {
      const currentFrom = prev[fromCurr] || 0;
      const currentTo = prev[toCurr] || 0;
      return {
        ...prev,
        [fromCurr]: Math.max(0, currentFrom - parsedAmount),
        [toCurr]: (currentTo + netReceived)
      };
    });

    // If toCurr is INR, add transaction to ledger
    if (toCurr === 'INR') {
      sendPayment({
        recipient: `FX Inward Swap: Sold ${parsedAmount} ${fromCurr}`,
        amount: 0.01, // ledger audit entry
        description: `Executed Tier-1 FX Spot Swap: ${parsedAmount} ${fromCurr} -> ₹${netReceived.toFixed(2)} @ 1 ${fromCurr} = ${exchangeRate.toFixed(4)} ${toCurr}`
      });
    }

    setLastSwapResult({
      swapId: 'fx_' + Math.random().toString(36).substring(2, 9),
      sold: `${FX_RATES[fromCurr].symbol}${parsedAmount.toLocaleString()} ${fromCurr}`,
      bought: `${FX_RATES[toCurr].symbol}${netReceived.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })} ${toCurr}`,
      rate: `1 ${fromCurr} = ${exchangeRate.toFixed(4)} ${toCurr}`,
      timestamp: new Date().toLocaleTimeString()
    });

    setIsSwapping(false);
  };

  return (
    <div className="bg-slate-900/80 border border-slate-800/80 rounded-2xl p-6 backdrop-blur-sm space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center space-x-3">
          <div className="p-2.5 bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 rounded-xl">
            <Globe className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <h3 className="text-base font-semibold text-white tracking-tight">
                Multi-Currency Treasury & FX Spot Desk
              </h3>
              <span className="text-[10px] font-mono bg-indigo-500/10 text-indigo-300 border border-indigo-500/20 px-2 py-0.5 rounded-full">
                0.12% Spread
              </span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">
              Live interbank foreign exchange clearing with instant Nostro/Vostro liquidity rebalancing
            </p>
          </div>
        </div>

        {/* Live Market Status */}
        <div className="flex items-center space-x-2 font-mono text-xs">
          <div className="bg-slate-950 px-3 py-1.5 rounded-xl border border-slate-800 flex items-center space-x-2">
            <span className="w-2 h-2 rounded-full bg-emerald-400 animate-ping" />
            <span className="text-slate-400">Interbank Corridor:</span>
            <span className="text-emerald-400 font-bold">1 USD = ₹{FX_RATES.USD.rate.toFixed(2)}</span>
          </div>
        </div>
      </div>

      {/* Multi-Currency Balances Bar */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>INR Treasury</span>
            <span className="text-emerald-400">₹ Active</span>
          </div>
          <div className="text-base font-bold text-white font-mono mt-1">
            ₹{wallet.balanceInr.toLocaleString('en-IN', { maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">Domestic Escrow Pool</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>USD Reserves</span>
            <span className="text-indigo-400">$ NY Desk</span>
          </div>
          <div className="text-base font-bold text-white font-mono mt-1">
            ${reserves.USD.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">≈ ₹{(reserves.USD * FX_RATES.USD.rate).toLocaleString('en-IN', { maximumFractionDigits: 0 })}</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>EUR Liquidity</span>
            <span className="text-purple-400">€ Frankfurt</span>
          </div>
          <div className="text-base font-bold text-white font-mono mt-1">
            €{reserves.EUR.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">≈ ₹{(reserves.EUR * FX_RATES.EUR.rate).toLocaleString('en-IN', { maximumFractionDigits: 0 })}</div>
        </div>

        <div className="bg-slate-950/80 border border-slate-800/80 p-3.5 rounded-xl">
          <div className="flex items-center justify-between text-[11px] text-slate-400 font-mono">
            <span>GBP Clearing</span>
            <span className="text-amber-400">£ London</span>
          </div>
          <div className="text-base font-bold text-white font-mono mt-1">
            £{reserves.GBP.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
          <div className="text-[10px] text-slate-500 font-mono mt-0.5">≈ ₹{(reserves.GBP * FX_RATES.GBP.rate).toLocaleString('en-IN', { maximumFractionDigits: 0 })}</div>
        </div>
      </div>

      {/* Interactive FX Converter Panel */}
      <div className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-5 space-y-4">
        <div className="grid grid-cols-1 md:grid-cols-5 gap-3 items-center">
          {/* Sell Box */}
          <div className="md:col-span-2 bg-slate-900 border border-slate-800 rounded-xl p-3.5 space-y-1.5">
            <div className="flex justify-between items-center text-[10px] font-mono text-slate-400 uppercase">
              <span>You Sell</span>
              <span>Balance: {FX_RATES[fromCurr].symbol}{(reserves[fromCurr] || 0).toLocaleString()}</span>
            </div>
            <div className="flex items-center space-x-2">
              <input
                type="number"
                min="1"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                className="w-full bg-transparent text-lg font-mono font-bold text-white focus:outline-none"
                placeholder="0.00"
              />
              <select
                value={fromCurr}
                onChange={(e) => setFromCurr(e.target.value)}
                className="bg-slate-950 border border-slate-800 text-white rounded-lg px-2.5 py-1 text-xs font-mono font-semibold focus:outline-none focus:border-indigo-500"
              >
                {Object.keys(FX_RATES).map((curr) => (
                  <option key={curr} value={curr}>
                    {curr} ({FX_RATES[curr].symbol})
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Flip Button */}
          <div className="flex justify-center">
            <button
              onClick={handleFlip}
              className="p-2.5 rounded-full bg-slate-900 border border-slate-700/80 hover:bg-slate-800 text-indigo-400 transition-transform active:scale-95 shadow-md"
              title="Invert currencies"
            >
              <ArrowLeftRight className="w-4 h-4" />
            </button>
          </div>

          {/* Buy Box */}
          <div className="md:col-span-2 bg-slate-900 border border-slate-800 rounded-xl p-3.5 space-y-1.5">
            <div className="flex justify-between items-center text-[10px] font-mono text-slate-400 uppercase">
              <span>You Receive (Estimated)</span>
              <span className="text-emerald-400 font-semibold">Tier-1 Guaranteed</span>
            </div>
            <div className="flex items-center space-x-2">
              <div className="w-full text-lg font-mono font-bold text-emerald-400">
                {netReceived.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
              </div>
              <select
                value={toCurr}
                onChange={(e) => setToCurr(e.target.value)}
                className="bg-slate-950 border border-slate-800 text-white rounded-lg px-2.5 py-1 text-xs font-mono font-semibold focus:outline-none focus:border-indigo-500"
              >
                {Object.keys(FX_RATES).map((curr) => (
                  <option key={curr} value={curr}>
                    {curr} ({FX_RATES[curr].symbol})
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        {/* Rates & Spread Info Bar */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between text-xs font-mono text-slate-400 border-t border-slate-800/80 pt-3 gap-2">
          <div className="flex items-center space-x-2">
            <TrendingUp className="w-3.5 h-3.5 text-indigo-400" />
            <span>Spot Rate: <strong className="text-white">1 {fromCurr} = {exchangeRate.toFixed(4)} {toCurr}</strong></span>
            <span className="text-slate-600">|</span>
            <span>Spread (0.12%): <strong className="text-slate-300">{FX_RATES[toCurr].symbol}{spreadFee.toFixed(2)}</strong></span>
          </div>

          <button
            onClick={handleExecuteSwap}
            disabled={isSwapping || parsedAmount <= 0}
            className="flex items-center justify-center space-x-1.5 px-5 py-2 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 text-white rounded-xl text-xs font-semibold transition-all shadow-lg shadow-indigo-600/20 disabled:opacity-50"
          >
            {isSwapping ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Zap className="w-3.5 h-3.5" />}
            <span>Execute Spot Swap</span>
          </button>
        </div>

        {/* Swap Success Modal / Banner */}
        {lastSwapResult && (
          <div className="p-3.5 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-xs text-emerald-300 flex items-center justify-between animate-fade-in font-mono">
            <div className="flex items-center space-x-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-400 flex-shrink-0" />
              <span>
                Settled: Exchanged <strong>{lastSwapResult.sold}</strong> for <strong>{lastSwapResult.bought}</strong> ({lastSwapResult.rate})
              </span>
            </div>
            <span className="text-[10px] bg-emerald-500/20 px-2 py-0.5 rounded text-white ml-2 flex-shrink-0">
              {lastSwapResult.swapId}
            </span>
          </div>
        )}
      </div>
    </div>
  );
}
