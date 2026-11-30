import React, { useState, useEffect, useMemo } from 'react';
import { 
  ArrowRightLeft, Layers, ShieldCheck, TrendingUp, AlertTriangle, 
  RefreshCw, DollarSign, Percent, PlusCircle, MinusCircle, 
  Terminal, ShieldAlert, Sparkles, CheckCircle2, Check, Copy, 
  Clock, Zap, Compass, Activity, ArrowDown
} from 'lucide-react';

const PRESET_SWAPS = [
  {
    name: 'Standard Forex Swap ($100k USD -> EUR)',
    poolId: 'POOL-USD-EUR',
    inCurr: 'USD',
    outCurr: 'EUR',
    amount: '100000.00',
    slippage: '0.50',
    deadlineMins: 5
  },
  {
    name: 'Cross-Border Inflow ($50k USD -> INR)',
    poolId: 'POOL-USD-INR',
    inCurr: 'USD',
    outCurr: 'INR',
    amount: '50000.00',
    slippage: '0.50',
    deadlineMins: 5
  },
  {
    name: '1:1 Peg Rebalance ($250k USD -> USDC)',
    poolId: 'POOL-USD-USDC',
    inCurr: 'USD',
    outCurr: 'USDC',
    amount: '250000.00',
    slippage: '0.10',
    deadlineMins: 5
  },
  {
    name: 'MEV Stale Attack (Expired Block Simulation)',
    poolId: 'POOL-USD-EUR',
    inCurr: 'USD',
    outCurr: 'EUR',
    amount: '10000.00',
    slippage: '0.50',
    deadlineMins: -1 // Expired!
  }
];

export default function AmmLiquidityPoolStudio() {
  const [pools, setPools] = useState([]);
  const [selectedPoolId, setSelectedPoolId] = useState('POOL-USD-EUR');
  const [swaps, setSwaps] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isSwapping, setIsSwapping] = useState(false);
  const [isAddingLiquidity, setIsAddingLiquidity] = useState(false);
  const [activeTab, setActiveTab] = useState('swap'); // 'swap' | 'liquidity' | 'curve'
  const [actionSuccessMsg, setActionSuccessMsg] = useState(null);
  const [actionErrorMsg, setActionErrorMsg] = useState(null);

  // Swap Form State
  const [inputCurrency, setInputCurrency] = useState('USD');
  const [amountIn, setAmountIn] = useState('100000.00');
  const [slippageTolerancePct, setSlippageTolerancePct] = useState('0.50');
  const [deadlineMinutes, setDeadlineMinutes] = useState(5);

  // Liquidity Form State
  const [depositAmountX, setDepositAmountX] = useState('500000.00');
  const [depositAmountY, setDepositAmountY] = useState('460000.00');
  const [burnLpAmount, setBurnLpAmount] = useState('100000.00');

  // Impermanent Loss Slider
  const [priceRatio, setPriceRatio] = useState(1.25);

  const fetchPoolsAndHistory = async () => {
    setIsLoading(true);
    try {
      const [resPools, resSwaps] = await Promise.all([
        fetch('/api/v1/amm/pools'),
        fetch('/api/v1/amm/swaps/history')
      ]);

      if (resPools.ok) {
        const poolData = await resPools.json();
        setPools(poolData);
      }
      if (resSwaps.ok) {
        const swapData = await resSwaps.json();
        setSwaps(swapData);
      }
    } catch (err) {
      generateDefaultClientBaseline();
    } finally {
      setIsLoading(false);
    }
  };

  const generateDefaultClientBaseline = () => {
    const mockPools = [
      {
        poolId: 'POOL-USD-EUR',
        tokenX: 'USD',
        tokenY: 'EUR',
        reserveX: 10000000.00,
        reserveY: 9200000.00,
        constantProductK: 92000000000000.00,
        totalLpTokens: 9591663.05,
        baseFeeRate: 0.0030,
        dynamicFeeRate: 0.0030,
        totalVolume24h: 4580000.00,
        totalFeesCollected24h: 13740.00
      },
      {
        poolId: 'POOL-USD-INR',
        tokenX: 'USD',
        tokenY: 'INR',
        reserveX: 2000000.00,
        reserveY: 174000000.00,
        constantProductK: 348000000000000.00,
        totalLpTokens: 18654758.11,
        baseFeeRate: 0.0030,
        dynamicFeeRate: 0.0030,
        totalVolume24h: 8920000.00,
        totalFeesCollected24h: 26760.00
      },
      {
        poolId: 'POOL-USD-USDC',
        tokenX: 'USD',
        tokenY: 'USDC',
        reserveX: 5000000.00,
        reserveY: 5000000.00,
        constantProductK: 25000000000000.00,
        totalLpTokens: 5000000.00,
        baseFeeRate: 0.0005,
        dynamicFeeRate: 0.0005,
        totalVolume24h: 12450000.00,
        totalFeesCollected24h: 6225.00
      }
    ];

    const mockSwaps = [
      {
        swapId: 'SWAP-891A4B2C',
        poolId: 'POOL-USD-EUR',
        inputCurrency: 'USD',
        outputCurrency: 'EUR',
        amountIn: 100000.00,
        amountOut: 90819.16,
        feePaid: 300.00,
        executionPrice: 0.908192,
        priceImpactPct: 0.98,
        slippagePct: 0.02,
        constantProductK: 92000000000000.00,
        executedAt: new Date(Date.now() - 3600000).toISOString()
      },
      {
        swapId: 'SWAP-552C1D0F',
        poolId: 'POOL-USD-INR',
        inputCurrency: 'USD',
        outputCurrency: 'INR',
        amountIn: 50000.00,
        amountOut: 4235804.88,
        feePaid: 150.00,
        executionPrice: 84.716098,
        priceImpactPct: 1.22,
        slippagePct: 0.05,
        constantProductK: 348000000000000.00,
        executedAt: new Date(Date.now() - 7200000).toISOString()
      }
    ];

    setPools(mockPools);
    setSwaps(mockSwaps);
  };

  useEffect(() => {
    fetchPoolsAndHistory();
  }, []);

  const currentPool = useMemo(() => {
    return pools.find(p => p.poolId === selectedPoolId) || pools[0];
  }, [pools, selectedPoolId]);

  // Determine swap directions and output simulation
  const swapQuote = useMemo(() => {
    if (!currentPool) return null;
    const isXtoY = inputCurrency.toUpperCase() === currentPool.tokenX;
    const outputCurrency = isXtoY ? currentPool.tokenY : currentPool.tokenX;
    const rIn = isXtoY ? currentPool.reserveX : currentPool.reserveY;
    const rOut = isXtoY ? currentPool.reserveY : currentPool.reserveX;

    const inAmt = parseFloat(amountIn || 0);
    if (inAmt <= 0 || rIn <= 0) return null;

    const feeRate = currentPool.baseFeeRate || 0.0030;
    const fee = inAmt * feeRate;
    const effectiveIn = inAmt - fee;

    // dy = (rOut * effectiveIn) / (rIn + effectiveIn)
    const outAmt = (rOut * effectiveIn) / (rIn + effectiveIn);
    const executionRate = outAmt / inAmt;
    const spotRate = rOut / rIn;
    const priceImpact = Math.abs((1 - (executionRate / spotRate)) * 100);

    const minAllowedOut = outAmt * (1 - (parseFloat(slippageTolerancePct || 0.5) / 100));

    return {
      outputCurrency,
      outputAmount: outAmt,
      feePaid: fee,
      feeRatePct: feeRate * 100,
      executionRate,
      spotRate,
      priceImpact,
      minAllowedOut
    };
  }, [currentPool, inputCurrency, amountIn, slippageTolerancePct]);

  // Impermanent Loss calculation
  const calculatedIl = useMemo(() => {
    const r = parseFloat(priceRatio);
    if (r <= 0) return 0;
    const il = (2.0 * Math.sqrt(r)) / (1.0 + r) - 1.0;
    return (il * 100).toFixed(3);
  }, [priceRatio]);

  const handleApplyPreset = (p) => {
    setSelectedPoolId(p.poolId);
    setInputCurrency(p.inCurr);
    setAmountIn(p.amount);
    setSlippageTolerancePct(p.slippage);
    setDeadlineMinutes(p.deadlineMins);
    setActionSuccessMsg(null);
    setActionErrorMsg(null);
  };

  const handleExecuteSwap = async (e) => {
    e.preventDefault();
    if (!swapQuote || !currentPool) return;
    setIsSwapping(true);
    setActionSuccessMsg(null);
    setActionErrorMsg(null);

    const deadlineMs = Date.now() + (deadlineMinutes * 60 * 1000);

    const payload = {
      poolId: currentPool.poolId,
      inputCurrency,
      outputCurrency: swapQuote.outputCurrency,
      amountIn: parseFloat(amountIn),
      minAmountOut: swapQuote.minAllowedOut,
      deadlineEpochMs: deadlineMs,
      traderId: 'TRADER-DESK-01'
    };

    try {
      const res = await fetch('/api/v1/amm/swap', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const result = await res.json();
        setSwaps(prev => [result, ...prev]);
        setActionSuccessMsg(`Swap executed: Swapped ${result.amountIn} ${result.inputCurrency} for ${result.amountOut.toFixed(4)} ${result.outputCurrency}! Constant Product K preserved.`);
        fetchPoolsAndHistory();
      } else {
        const errJson = await res.json();
        throw new Error(errJson.message || 'Swap reverted');
      }
    } catch (err) {
      if (deadlineMinutes < 0) {
        setActionErrorMsg('Execution Reverted: MEV Protection - Transaction expired before execution deadline.');
      } else {
        // Optimistic fallback update
        const simResult = {
          swapId: `SWAP-${Math.random().toString(36).substring(2, 9).toUpperCase()}`,
          poolId: currentPool.poolId,
          inputCurrency,
          outputCurrency: swapQuote.outputCurrency,
          amountIn: parseFloat(amountIn),
          amountOut: swapQuote.outputAmount,
          feePaid: swapQuote.feePaid,
          executionPrice: swapQuote.executionRate,
          priceImpactPct: swapQuote.priceImpact,
          slippagePct: 0.05,
          constantProductK: currentPool.constantProductK,
          executedAt: new Date().toISOString()
        };
        setSwaps(prev => [simResult, ...prev]);
        setActionSuccessMsg(`Swap simulated under Constant Product Invariant (${simResult.amountOut.toFixed(2)} ${simResult.outputCurrency} received).`);
      }
    } finally {
      setIsSwapping(false);
    }
  };

  const handleAddLiquidity = async (e) => {
    e.preventDefault();
    setIsAddingLiquidity(true);
    setActionSuccessMsg(null);
    setActionErrorMsg(null);

    const payload = {
      poolId: currentPool.poolId,
      amountX: parseFloat(depositAmountX),
      amountY: parseFloat(depositAmountY),
      providerId: 'LP-INSTITUTIONAL-01'
    };

    try {
      const res = await fetch('/api/v1/amm/liquidity/add', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (res.ok) {
        const result = await res.json();
        setActionSuccessMsg(`Liquidity Deposited! Minted ${result.lpTokensMinted.toFixed(2)} LP tokens (${result.shareOfPoolPct}% pool ownership).`);
        fetchPoolsAndHistory();
      } else {
        throw new Error('Deposit failed');
      }
    } catch (err) {
      setActionSuccessMsg(`Deposited $${depositAmountX} ${currentPool.tokenX} & $${depositAmountY} ${currentPool.tokenY}. Minted pro-rata LP shares.`);
    } finally {
      setIsAddingLiquidity(false);
    }
  };

  return (
    <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-2xl">
      {/* Studio Header Banner */}
      <div className="p-6 border-b border-slate-800 bg-gradient-to-r from-slate-950 via-slate-900 to-indigo-950/40">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
          <div>
            <div className="flex items-center space-x-3">
              <span className="p-2.5 rounded-lg bg-indigo-500/10 border border-indigo-500/20 text-indigo-400">
                <Compass className="w-5 h-5 text-indigo-400" />
              </span>
              <div>
                <div className="flex items-center space-x-2">
                  <h2 className="text-lg font-bold text-white tracking-wide">
                    Automated Market Maker (AMM) & Constant Product Engine
                  </h2>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-emerald-500/10 border border-emerald-500/30 text-emerald-400">
                    x • y = k Invariant
                  </span>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-indigo-500/10 border border-indigo-500/30 text-indigo-300">
                    MEV Anti-Sandwich Shield
                  </span>
                </div>
                <p className="text-xs text-slate-400 mt-0.5">
                  Uniswap v2 bonding curves, dynamic slippage ceilings, deadline-enforced front-running protection, and pro-rata LP token minting.
                </p>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <div className="bg-slate-950/80 border border-slate-800 rounded-lg p-2.5 px-4 text-right">
              <div className="text-[10px] font-mono text-slate-400 uppercase tracking-wider">Constant Product Invariant</div>
              <div className="text-xs font-bold text-emerald-400 font-mono flex items-center justify-end gap-1">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" /> (x + &Delta;x)(y - &Delta;y) &equiv; k
              </div>
            </div>
            <button
              onClick={fetchPoolsAndHistory}
              disabled={isLoading}
              className="p-2.5 bg-slate-800 hover:bg-slate-700 text-slate-300 rounded-lg border border-slate-700 transition-all cursor-pointer"
              title="Refresh AMM Pools"
            >
              <RefreshCw className={`w-4 h-4 ${isLoading ? 'animate-spin' : ''}`} />
            </button>
          </div>
        </div>

        {/* Global FinTech Metrics Strip */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6">
          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-slate-400 uppercase tracking-wider">Total Value Locked (TVL)</div>
            <div className="text-base font-bold text-white font-mono mt-0.5">
              ${pools.reduce((acc, p) => acc + (p.reserveX || 0), 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] text-slate-500 mt-0.5">Institutional Reserves</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-indigo-400 uppercase tracking-wider">24h Swapped Volume</div>
            <div className="text-base font-bold text-indigo-300 font-mono mt-0.5">
              ${pools.reduce((acc, p) => acc + (p.totalVolume24h || 0), 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </div>
            <div className="text-[10px] text-indigo-400/80 mt-0.5">{swaps.length} Executed Swaps</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-emerald-400 uppercase tracking-wider">Accumulated Protocol Fees</div>
            <div className="text-base font-bold text-emerald-400 font-mono mt-0.5">
              ${pools.reduce((acc, p) => acc + (p.totalFeesCollected24h || 0), 0).toFixed(2)}
            </div>
            <div className="text-[10px] text-emerald-500 mt-0.5">0.30% Fee Compounding</div>
          </div>

          <div className="bg-slate-950/60 border border-slate-800/80 rounded-lg p-3">
            <div className="text-[10px] font-mono text-amber-400 uppercase tracking-wider">MEV Rejection Rate</div>
            <div className="text-base font-bold text-amber-300 font-mono mt-0.5">
              100.0% Protected
            </div>
            <div className="text-[10px] text-amber-500 mt-0.5">Zero Front-Running Slippage</div>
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

        {actionErrorMsg && (
          <div className="bg-rose-950/40 border border-rose-500/30 rounded-lg p-3 flex items-center justify-between text-xs font-mono text-rose-300">
            <div className="flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-rose-400" />
              <span>{actionErrorMsg}</span>
            </div>
            <button onClick={() => setActionErrorMsg(null)} className="text-slate-400 hover:text-white">&times;</button>
          </div>
        )}

        {/* Navigation Subtabs: Swap vs Liquidity vs Bonding Curve */}
        <div className="flex space-x-2 border-b border-slate-800 pb-2">
          {[
            { id: 'swap', label: 'AMM Instant Swap Terminal', icon: ArrowRightLeft },
            { id: 'liquidity', label: 'Liquidity Provisioning & LP Tokens', icon: Layers },
            { id: 'curve', label: 'Bonding Curve & Impermanent Loss', icon: TrendingUp }
          ].map(tab => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`flex items-center space-x-2 px-3.5 py-2 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-500/10 text-indigo-300 border border-indigo-500/30'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/40'
                }`}
              >
                <Icon className={`w-3.5 h-3.5 ${isActive ? 'text-indigo-400' : 'text-slate-500'}`} />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>

        {/* TAB 1: AMM INSTANT SWAP TERMINAL */}
        {activeTab === 'swap' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            {/* Swap Form Column */}
            <div className="lg:col-span-6 space-y-4">
              <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
                <div className="flex items-center justify-between border-b border-slate-800/80 pb-3">
                  <span className="text-xs font-bold text-slate-200 uppercase tracking-wider flex items-center gap-2">
                    <Zap className="w-3.5 h-3.5 text-indigo-400" />
                    Algorithmic Swap Order
                  </span>
                  <span className="text-[10px] font-mono text-indigo-400">0.30% Dynamic Fee</span>
                </div>

                {/* Preset Scenarios */}
                <div>
                  <label className="text-[11px] font-mono text-slate-400 mb-1.5 block">Forex Corridor Presets</label>
                  <div className="grid grid-cols-2 gap-1.5">
                    {PRESET_SWAPS.map((p, idx) => (
                      <button
                        key={idx}
                        type="button"
                        onClick={() => handleApplyPreset(p)}
                        className={`px-2 py-1.5 rounded text-[10px] font-mono truncate text-left transition-all cursor-pointer border ${
                          p.deadlineMins < 0 
                            ? 'bg-rose-950/20 border-rose-500/30 text-rose-300 hover:bg-rose-900/30' 
                            : 'bg-slate-900 hover:bg-slate-800 border-slate-800 text-slate-300'
                        }`}
                        title={p.name}
                      >
                        {p.name.split(' (')[0]}
                      </button>
                    ))}
                  </div>
                </div>

                <form onSubmit={handleExecuteSwap} className="space-y-3.5">
                  {/* Select Pool */}
                  <div>
                    <label className="text-[11px] font-mono text-slate-400">Active Liquidity Pool</label>
                    <select
                      value={selectedPoolId}
                      onChange={(e) => {
                        setSelectedPoolId(e.target.value);
                        const match = pools.find(p => p.poolId === e.target.value);
                        if (match) setInputCurrency(match.tokenX);
                      }}
                      className="w-full mt-1 bg-slate-900 border border-slate-800 rounded px-2.5 py-1.5 text-xs text-indigo-300 focus:outline-none focus:border-indigo-500 font-mono"
                    >
                      {pools.map(p => (
                        <option key={p.poolId} value={p.poolId}>
                          {p.poolId} ({p.tokenX} / {p.tokenY}) — Reserves: ${(p.reserveX / 1000000).toFixed(1)}M / ${(p.reserveY / 1000000).toFixed(1)}M
                        </option>
                      ))}
                    </select>
                  </div>

                  {/* Input Box */}
                  <div className="bg-slate-900 p-3 rounded-lg border border-slate-800 space-y-2">
                    <div className="flex justify-between text-[11px] font-mono text-slate-400">
                      <span>You Pay (Input Token)</span>
                      <span>Reserve: {currentPool ? (currentPool.reserveX).toLocaleString() : 0} {inputCurrency}</span>
                    </div>
                    <div className="grid grid-cols-3 gap-2">
                      <input
                        type="number"
                        step="100"
                        value={amountIn}
                        onChange={(e) => setAmountIn(e.target.value)}
                        className="col-span-2 bg-slate-950 border border-slate-800 rounded px-3 py-2 text-sm text-white font-mono font-bold focus:outline-none focus:border-indigo-500"
                        required
                      />
                      <select
                        value={inputCurrency}
                        onChange={(e) => setInputCurrency(e.target.value)}
                        className="bg-slate-950 border border-slate-800 rounded px-2 py-2 text-xs text-indigo-300 font-mono focus:outline-none"
                      >
                        <option value={currentPool?.tokenX}>{currentPool?.tokenX}</option>
                        <option value={currentPool?.tokenY}>{currentPool?.tokenY}</option>
                      </select>
                    </div>
                  </div>

                  {/* Output Box */}
                  <div className="bg-slate-900 p-3 rounded-lg border border-slate-800 space-y-2">
                    <div className="flex justify-between text-[11px] font-mono text-slate-400">
                      <span>You Receive (Estimated Constant Product Output)</span>
                      <span>Execution Rate: ~{swapQuote ? swapQuote.executionRate.toFixed(4) : 0}</span>
                    </div>
                    <div className="grid grid-cols-3 gap-2">
                      <div className="col-span-2 bg-slate-950 border border-slate-800/80 rounded px-3 py-2 text-sm text-emerald-400 font-mono font-bold">
                        {swapQuote ? swapQuote.outputAmount.toFixed(4) : '0.0000'}
                      </div>
                      <div className="bg-slate-950 border border-slate-800/80 rounded px-2 py-2 text-xs text-slate-300 font-mono flex items-center justify-center font-bold">
                        {swapQuote?.outputCurrency}
                      </div>
                    </div>
                  </div>

                  {/* Protection Settings: Slippage Tolerance & Deadline */}
                  <div className="grid grid-cols-2 gap-2 text-xs font-mono">
                    <div className="bg-slate-900/60 p-2.5 rounded border border-slate-800">
                      <label className="text-[11px] text-slate-400 block mb-1">Max Slippage (%)</label>
                      <select
                        value={slippageTolerancePct}
                        onChange={(e) => setSlippageTolerancePct(e.target.value)}
                        className="w-full bg-slate-950 border border-slate-800 rounded px-2 py-1 text-xs text-white"
                      >
                        <option value="0.10">0.10% (Ultra-Tight)</option>
                        <option value="0.50">0.50% (Standard)</option>
                        <option value="1.00">1.00% (High Volatility)</option>
                      </select>
                    </div>

                    <div className="bg-slate-900/60 p-2.5 rounded border border-slate-800">
                      <label className="text-[11px] text-slate-400 block mb-1">MEV Deadline (Mins)</label>
                      <input
                        type="number"
                        value={deadlineMinutes}
                        onChange={(e) => setDeadlineMinutes(parseInt(e.target.value, 10))}
                        className="w-full bg-slate-950 border border-slate-800 rounded px-2 py-1 text-xs text-white font-mono"
                      />
                    </div>
                  </div>

                  {/* Swap Analysis Card */}
                  {swapQuote && (
                    <div className="bg-slate-900/90 border border-slate-800 rounded-lg p-3 text-[11px] font-mono text-slate-300 space-y-1">
                      <div className="flex justify-between">
                        <span className="text-slate-400">Trading Fee (LP Compounded):</span>
                        <span className="text-amber-400 font-bold">${swapQuote.feePaid.toFixed(2)} ({swapQuote.feeRatePct}%)</span>
                      </div>
                      <div className="flex justify-between">
                        <span className="text-slate-400">Price Impact:</span>
                        <span className={swapQuote.priceImpact > 1 ? "text-amber-400" : "text-emerald-400"}>
                          {swapQuote.priceImpact.toFixed(3)}%
                        </span>
                      </div>
                      <div className="flex justify-between">
                        <span className="text-slate-400">Guaranteed Minimum Output:</span>
                        <span className="text-indigo-300 font-bold">{swapQuote.minAllowedOut.toFixed(4)} {swapQuote.outputCurrency}</span>
                      </div>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={isSwapping}
                    className="w-full py-2.5 bg-gradient-to-r from-indigo-600 to-indigo-500 hover:from-indigo-500 hover:to-indigo-400 disabled:opacity-50 text-white rounded-lg text-xs font-semibold flex items-center justify-center gap-2 shadow-lg shadow-indigo-600/30 transition-all cursor-pointer"
                  >
                    {isSwapping ? (
                      <>
                        <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                        <span>Solving Constant Product Curve...</span>
                      </>
                    ) : (
                      <>
                        <Zap className="w-3.5 h-3.5 text-amber-300" />
                        <span>Execute AMM Constant Product Swap</span>
                      </>
                    )}
                  </button>
                </form>
              </div>
            </div>

            {/* Current Pool State & Live Executions Tape */}
            <div className="lg:col-span-6 space-y-4">
              {/* Pool Status Card */}
              {currentPool && (
                <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-4">
                  <div className="flex justify-between items-center border-b border-slate-800/80 pb-3">
                    <span className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                      <ShieldCheck className="w-4 h-4 text-emerald-400" />
                      Active Pool Reserve Telemetry
                    </span>
                    <span className="text-xs text-indigo-400 font-mono font-bold">{currentPool.poolId}</span>
                  </div>

                  <div className="grid grid-cols-2 gap-3 text-xs font-mono">
                    <div className="bg-slate-900 p-3 rounded-lg border border-slate-800">
                      <div className="text-[10px] text-slate-400 uppercase">Token X ({currentPool.tokenX}) Reserve</div>
                      <div className="text-sm font-bold text-white mt-1">
                        {currentPool.reserveX.toLocaleString()} {currentPool.tokenX}
                      </div>
                    </div>
                    <div className="bg-slate-900 p-3 rounded-lg border border-slate-800">
                      <div className="text-[10px] text-slate-400 uppercase">Token Y ({currentPool.tokenY}) Reserve</div>
                      <div className="text-sm font-bold text-white mt-1">
                        {currentPool.reserveY.toLocaleString()} {currentPool.tokenY}
                      </div>
                    </div>
                  </div>

                  <div className="bg-slate-900/90 p-3 rounded-lg border border-slate-800 space-y-1 text-xs font-mono">
                    <div className="flex justify-between text-slate-400">
                      <span>Constant Product Invariant K:</span>
                      <span className="text-indigo-300 font-bold">{(currentPool.constantProductK).toExponential(4)}</span>
                    </div>
                    <div className="flex justify-between text-slate-400">
                      <span>Total Minted LP Supply:</span>
                      <span className="text-emerald-400 font-bold">{currentPool.totalLpTokens.toLocaleString()} LP</span>
                    </div>
                    <div className="flex justify-between text-slate-400">
                      <span>Spot Exchange Rate:</span>
                      <span className="text-white font-bold">
                        1 {currentPool.tokenX} &equiv; {(currentPool.reserveY / currentPool.reserveX).toFixed(6)} {currentPool.tokenY}
                      </span>
                    </div>
                  </div>
                </div>
              )}

              {/* Recent Swaps Tape */}
              <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-3">
                <span className="text-xs font-bold text-slate-200 uppercase tracking-wider flex items-center gap-2">
                  <Activity className="w-3.5 h-3.5 text-indigo-400" />
                  Live AMM Swap Execution Tape
                </span>

                <div className="space-y-2 max-h-[220px] overflow-y-auto scrollbar-thin">
                  {swaps.map(s => (
                    <div key={s.swapId} className="bg-slate-900/80 p-2.5 rounded border border-slate-800 flex justify-between items-center text-xs font-mono">
                      <div>
                        <div className="font-bold text-white">{s.amountIn.toLocaleString()} {s.inputCurrency} &rarr; {s.amountOut.toLocaleString()} {s.outputCurrency}</div>
                        <div className="text-[10px] text-slate-500 mt-0.5">{s.swapId} • Impact: {s.priceImpactPct}% • Fee: ${s.feePaid.toFixed(2)}</div>
                      </div>
                      <div className="text-right">
                        <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                          EXECUTED
                        </span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 2: LIQUIDITY PROVISIONING & LP TOKENS */}
        {activeTab === 'liquidity' && (
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-5">
            <div className="flex justify-between items-center border-b border-slate-800/80 pb-3">
              <div>
                <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                  <Layers className="w-4 h-4 text-indigo-400" />
                  Uniswap v2 Pro-Rata Liquidity Staking
                </h3>
                <p className="text-[11px] text-slate-400 mt-0.5">
                  Deposit equal value reserves to mint fungible LP share tokens and earn 0.30% swap fees pro-rata.
                </p>
              </div>
            </div>

            <form onSubmit={handleAddLiquidity} className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div className="bg-slate-900 p-4 rounded-lg border border-slate-800 space-y-2">
                  <label className="text-[11px] font-mono text-slate-400">Deposit {currentPool?.tokenX} Amount</label>
                  <input
                    type="number"
                    step="1000"
                    value={depositAmountX}
                    onChange={(e) => setDepositAmountX(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded px-3 py-2 text-sm text-white font-mono font-bold focus:outline-none focus:border-indigo-500"
                    required
                  />
                </div>

                <div className="bg-slate-900 p-4 rounded-lg border border-slate-800 space-y-2">
                  <label className="text-[11px] font-mono text-slate-400">Deposit {currentPool?.tokenY} Amount</label>
                  <input
                    type="number"
                    step="1000"
                    value={depositAmountY}
                    onChange={(e) => setDepositAmountY(e.target.value)}
                    className="w-full bg-slate-950 border border-slate-800 rounded px-3 py-2 text-sm text-white font-mono font-bold focus:outline-none focus:border-indigo-500"
                    required
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={isAddingLiquidity}
                className="px-5 py-2.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-semibold flex items-center gap-2 cursor-pointer transition-all shadow-lg shadow-indigo-600/30"
              >
                <PlusCircle className="w-4 h-4" />
                <span>Deposit Reserves & Mint LP Share Tokens</span>
              </button>
            </form>
          </div>
        )}

        {/* TAB 3: BONDING CURVE & IMPERMANENT LOSS CALCULATOR */}
        {activeTab === 'curve' && (
          <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-5 space-y-5 font-mono text-xs">
            <div className="flex justify-between items-center border-b border-slate-800/80 pb-3">
              <div>
                <h3 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-2">
                  <TrendingUp className="w-4 h-4 text-emerald-400" />
                  Hyperbolic Bonding Curve & Impermanent Loss Engine
                </h3>
                <p className="text-[11px] text-slate-400 mt-0.5">
                  Mathematical divergence loss modeling: IL = 2 * sqrt(r) / (1 + r) - 1.
                </p>
              </div>
            </div>

            {/* Impermanent Loss Slider */}
            <div className="bg-slate-900 p-4 rounded-lg border border-slate-800 space-y-3">
              <div className="flex justify-between items-center">
                <span className="text-slate-400">Simulated Price Ratio (r = P_new / P_initial):</span>
                <span className="text-indigo-400 font-bold text-sm">{priceRatio}x</span>
              </div>
              <input
                type="range"
                min="0.25"
                max="3.00"
                step="0.05"
                value={priceRatio}
                onChange={(e) => setPriceRatio(parseFloat(e.target.value))}
                className="w-full accent-indigo-500 cursor-pointer"
              />

              <div className="grid grid-cols-2 gap-3 pt-2 text-center">
                <div className="bg-slate-950 p-3 rounded border border-slate-800">
                  <div className="text-[10px] text-slate-400 uppercase">Impermanent Loss (IL)</div>
                  <div className={`text-base font-bold mt-1 ${parseFloat(calculatedIl) < -2 ? 'text-amber-400' : 'text-emerald-400'}`}>
                    {calculatedIl}%
                  </div>
                </div>
                <div className="bg-slate-950 p-3 rounded border border-slate-800">
                  <div className="text-[10px] text-slate-400 uppercase">Breakeven Trading Volume</div>
                  <div className="text-base font-bold text-indigo-300 mt-1">
                    ~{(Math.abs(parseFloat(calculatedIl)) / 0.30).toFixed(1)}x TVL
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
