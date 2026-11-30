import React, { useState, useEffect } from 'react';
import { useWallet } from '../../context/WalletContext';
import { useRbac } from '../../context/RbacContext';
import { Eye, EyeOff, Activity, ShieldCheck, Database, CheckCircle2, Copy, Check, Network, Award, Zap, Play, Pause, Maximize2, Minimize2, UserCheck, Lock, LogOut, Globe, Key } from 'lucide-react';
import PqcReadinessModal from '../common/PqcReadinessModal';
import MultiRegionCrdtModal from '../common/MultiRegionCrdtModal';
import Zk402AgentMandateModal from '../common/Zk402AgentMandateModal';
import PoliAttestationModal from '../common/PoliAttestationModal';

export default function Header({ onOpenCommandPalette, onOpenArchitectureBlueprint, onOpenAttestation, onLockSession }) {
  const { 
    wallet, showBalance, toggleBalance, currency, switchCurrency, 
    systemStatus, formatAmount, isLiveTrafficActive, toggleLiveTraffic, 
    totalIngestedCount, lastIngestedTx 
  } = useWallet();
  const { activeRole, setIsRbacModalOpen } = useRbac();
  const [copied, setCopied] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(typeof document !== 'undefined' ? !!document.fullscreenElement : false);
  const [isPqcModalOpen, setIsPqcModalOpen] = useState(false);
  const [isCrdtModalOpen, setIsCrdtModalOpen] = useState(false);
  const [isZk402ModalOpen, setIsZk402ModalOpen] = useState(false);
  const [isPoliModalOpen, setIsPoliModalOpen] = useState(false);

  useEffect(() => {
    const handleFullscreenChange = () => {
      setIsFullscreen(!!document.fullscreenElement);
    };
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    return () => document.removeEventListener('fullscreenchange', handleFullscreenChange);
  }, []);

  const toggleFullscreen = () => {
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen().catch(() => {});
    } else {
      document.exitFullscreen().catch(() => {});
    }
  };

  const handleCopyWalletId = () => {
    navigator.clipboard?.writeText(wallet.walletId);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <header id="top-header" className="border-b border-slate-800/80 bg-slate-950/95 backdrop-blur-xl sticky top-0 z-40">
      <div className="w-full max-w-[1920px] 2xl:max-w-none mx-auto px-4 sm:px-6 lg:px-8 xl:px-10 2xl:px-12">
        <div className="flex items-center justify-between h-20">
          
          {/* Left: Brand & Status */}
          <div className="flex items-center space-x-6">
            <div className="flex items-center space-x-3">
              <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-indigo-600 via-indigo-500 to-emerald-400 p-[1px] shadow-lg shadow-indigo-500/20">
                <div className="w-full h-full bg-slate-950 rounded-[11px] flex items-center justify-center">
                  <Activity className="w-5 h-5 text-indigo-400 animate-pulse" />
                </div>
              </div>
              <div>
                <div className="flex items-center space-x-2">
                  <span className="text-xl font-bold bg-gradient-to-r from-white via-slate-200 to-slate-400 bg-clip-text text-transparent tracking-tight">
                    PayPulse
                  </span>
                  <span className="text-[10px] font-mono tracking-wider uppercase px-2 py-0.5 rounded-full bg-indigo-500/10 text-indigo-400 border border-indigo-500/20">
                    Engine v1.0
                  </span>
                </div>
                <p className="text-[11px] text-slate-400 font-mono tracking-tight">Distributed FinTech Settlement Platform</p>
              </div>
            </div>

            {/* Health Pills - Desktop */}
            <div className="hidden lg:flex items-center space-x-2 pl-4 border-l border-slate-800">
              <div className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-emerald-500/10 border border-emerald-500/20 text-emerald-400 text-xs font-mono">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-ping" />
                <span>Gateway: {systemStatus.gateway} ({systemStatus.gatewayLatency}ms)</span>
              </div>
              <div className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-indigo-500/10 border border-indigo-500/20 text-indigo-400 text-xs font-mono">
                <Database className="w-3 h-3" />
                <span>Kafka: {systemStatus.kafka}</span>
              </div>
              <div className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-amber-500/10 border border-amber-500/20 text-amber-400 text-xs font-mono">
                <ShieldCheck className="w-3 h-3" />
                <span>Redis: {systemStatus.redis}</span>
              </div>
              <button
                onClick={() => setIsPqcModalOpen(true)}
                className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-purple-500/10 border border-purple-500/30 text-purple-300 text-xs font-mono hover:bg-purple-500/20 transition-all cursor-pointer shadow-sm hover:shadow-purple-500/20"
                title="Inspect Hybrid Post-Quantum Signatures (Ed25519 + ML-DSA-65 & ML-KEM-768)"
              >
                <Lock className="w-3 h-3 text-purple-400" />
                <span className="font-semibold">PQC: ML-DSA-65</span>
                <span className="w-1.5 h-1.5 rounded-full bg-purple-400 animate-pulse" />
              </button>
              <button
                onClick={() => setIsCrdtModalOpen(true)}
                className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-cyan-500/10 border border-cyan-500/30 text-cyan-300 text-xs font-mono hover:bg-cyan-500/20 transition-all cursor-pointer shadow-sm hover:shadow-cyan-500/20"
                title="Inspect Multi-Region CRDT Ledger & Overdraft Mitigation (Mumbai & Singapore)"
              >
                <Globe className="w-3 h-3 text-cyan-400" />
                <span className="font-semibold">CRDT: Multi-Region</span>
                <span className="w-1.5 h-1.5 rounded-full bg-cyan-400 animate-pulse" />
              </button>
              <button
                onClick={() => setIsZk402ModalOpen(true)}
                className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 text-xs font-mono hover:bg-emerald-500/20 transition-all cursor-pointer shadow-sm hover:shadow-emerald-500/20"
                title="Inspect zk402 Agentic Payment Proofs (Groth16 BN128 & Nullifier Replay Defense)"
              >
                <Key className="w-3 h-3 text-emerald-400" />
                <span className="font-semibold">zk402: Agentic</span>
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
              </button>
              <button
                onClick={() => setIsPoliModalOpen(true)}
                className="flex items-center space-x-1.5 px-2.5 py-1 rounded-full bg-amber-500/10 border border-amber-500/30 text-amber-300 text-xs font-mono hover:bg-amber-500/20 transition-all cursor-pointer shadow-sm hover:shadow-amber-500/20"
                title="Inspect Proof-of-Latency Integrity (PoLI) & Telemetry Attestations"
              >
                <Activity className="w-3 h-3 text-amber-400" />
                <span className="font-semibold">PoLI: Latency</span>
                <span className="w-1.5 h-1.5 rounded-full bg-amber-400 animate-pulse" />
              </button>
            </div>
          </div>

          {/* Right: Balance & User Profile */}
          <div className="flex items-center space-x-3 sm:space-x-4">
            
            {/* Live Synthetic Traffic Toggle */}
            <button
              onClick={toggleLiveTraffic}
              className={`hidden xl:flex items-center space-x-1.5 px-3 py-1.5 rounded-lg border text-xs font-mono transition-all ${
                isLiveTrafficActive
                  ? 'bg-emerald-950/70 border-emerald-500/60 text-emerald-300 shadow-md shadow-emerald-500/20'
                  : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-white hover:border-slate-700'
              }`}
              title="Toggle Live Continuous Synthetic Traffic Ingestion"
            >
              <span className={`w-2 h-2 rounded-full ${isLiveTrafficActive ? 'bg-emerald-400 animate-ping' : 'bg-slate-500'}`} />
              <span>{isLiveTrafficActive ? `Ingestion: 3.2 TPS (${totalIngestedCount})` : 'Simulate Traffic'}</span>
            </button>

            {/* Quick Command Palette Button (Ctrl + K) */}
            <button
              onClick={onOpenCommandPalette}
              className="hidden sm:flex items-center space-x-2 px-3 py-1.5 rounded-lg bg-slate-900 border border-slate-800 hover:border-slate-700 text-xs text-slate-400 hover:text-white transition-colors"
              title="Open FinTech Command Palette (Ctrl + K)"
            >
              <span>QuickNav</span>
              <kbd className="px-1.5 py-0.5 text-[10px] font-mono bg-slate-950 text-indigo-300 rounded border border-slate-800">
                ⌘K
              </kbd>
            </button>

            {/* Architecture Blueprint Button */}
            <button
              onClick={onOpenArchitectureBlueprint}
              className="hidden md:flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-indigo-600/10 border border-indigo-500/30 hover:bg-indigo-600/20 text-xs text-indigo-300 hover:text-white transition-colors"
              title="Inspect Distributed Architecture Blueprint"
            >
              <Network className="w-3.5 h-3.5 text-indigo-400" />
              <span>Blueprint</span>
            </button>

            {/* Architectural Attestation Certificate Button */}
            <button
              onClick={onOpenAttestation}
              className="hidden md:flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-amber-600/10 border border-amber-500/30 hover:bg-amber-600/20 text-xs text-amber-300 hover:text-white transition-colors"
              title="View & Export Architectural Attestation Certificate"
            >
              <Award className="w-3.5 h-3.5 text-amber-400" />
              <span>Attestation</span>
            </button>

            {/* Fullscreen Desktop View Toggle */}
            <button
              onClick={toggleFullscreen}
              className="flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-indigo-600/10 border border-indigo-500/30 hover:bg-indigo-600/20 text-xs text-indigo-300 hover:text-white transition-colors"
              title={isFullscreen ? "Exit Fullscreen (F11)" : "Enter Fullscreen Desktop View (F11)"}
            >
              {isFullscreen ? <Minimize2 className="w-3.5 h-3.5 text-emerald-400" /> : <Maximize2 className="w-3.5 h-3.5 text-indigo-400" />}
              <span className="hidden lg:inline font-mono">{isFullscreen ? 'Exit Full' : 'Full Screen'}</span>
            </button>
            
            {/* Currency Switcher */}
            <div className="hidden sm:flex bg-slate-900 border border-slate-800 rounded-lg p-0.5 text-xs font-mono">
              <button
                onClick={() => switchCurrency('INR')}
                className={`px-2.5 py-1 rounded-md transition-all ${currency === 'INR' ? 'bg-indigo-600 text-white font-semibold shadow' : 'text-slate-400 hover:text-white'}`}
              >
                ₹ INR
              </button>
              <button
                onClick={() => switchCurrency('USD')}
                className={`px-2.5 py-1 rounded-md transition-all ${currency === 'USD' ? 'bg-indigo-600 text-white font-semibold shadow' : 'text-slate-400 hover:text-white'}`}
              >
                $ USD
              </button>
            </div>

            {/* FastAPI Interactive Swagger Docs Button */}
            <a
              href="/docs"
              target="_blank"
              rel="noopener noreferrer"
              className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-slate-900 border border-slate-700/80 hover:border-emerald-500/80 text-xs font-mono text-emerald-400 hover:text-emerald-300 transition-all shadow-sm hover:shadow-emerald-500/20"
              title="Open Interactive FastAPI Swagger Documentation (/docs) on the same unified link"
            >
              <Database className="w-3.5 h-3.5 text-emerald-400" />
              <span className="hidden sm:inline">FastAPI /docs</span>
            </a>

            {/* RBAC Institutional Login / Persona Button */}
            <button
              onClick={() => setIsRbacModalOpen(true)}
              className="flex items-center space-x-2 px-3 py-1.5 rounded-xl bg-slate-900 border border-slate-700/80 hover:border-indigo-500/80 text-xs font-mono transition-all group shadow-sm hover:shadow-indigo-500/20"
              title="Open Institutional RBAC Login & Session JWT Inspector"
            >
              <div className="w-5 h-5 rounded-lg bg-indigo-600/30 border border-indigo-400/40 flex items-center justify-center text-[10px] font-bold text-indigo-300">
                {activeRole ? activeRole.avatar : 'RB'}
              </div>
              <div className="text-left hidden sm:block">
                <div className="text-[10px] text-slate-400 leading-none">RBAC Role</div>
                <div className="text-[11px] font-bold text-white group-hover:text-indigo-300 transition-colors leading-tight">
                  {activeRole ? activeRole.badge : 'Auth'}
                </div>
              </div>
            </button>

            {/* Log Out Button */}
            {onLockSession && (
              <button
                onClick={onLockSession}
                className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-rose-500/10 hover:bg-rose-500/20 border border-rose-500/30 text-xs font-mono text-rose-400 hover:text-rose-300 transition-all shadow-sm cursor-pointer"
                title="Log Out & Return to Login Screen"
              >
                <LogOut className="w-3.5 h-3.5" />
                <span className="hidden sm:inline font-bold">Log Out</span>
              </button>
            )}

            {/* Balance Card Header Preview */}
            <div className="flex items-center bg-slate-900/90 border border-slate-800/80 rounded-xl px-4 py-2 shadow-inner">
              <div className="text-right mr-3">
                <div className="text-[10px] uppercase font-mono tracking-wider text-slate-400">Total Available Balance</div>
                <div className="text-base font-bold text-white font-mono tracking-tight">
                  {formatAmount(wallet.balanceInr, wallet.balanceUsd)}
                </div>
              </div>
              <button
                onClick={toggleBalance}
                title={showBalance ? "Hide Balance" : "Show Balance"}
                className="p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition-colors"
              >
                {showBalance ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
            </div>

            {/* Wallet Info Badge */}
            <div className="hidden md:flex items-center space-x-2 pl-2">
              <button
                onClick={handleCopyWalletId}
                title="Copy Wallet ID"
                className="flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-slate-900 border border-slate-800 text-slate-400 hover:text-white hover:border-slate-700 text-xs font-mono transition-all"
              >
                <span>{wallet.walletId.slice(0, 8)}...</span>
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
              </button>
            </div>

          </div>

        </div>
      </div>

      {/* Floating Real-Time Ingestion Toast Alert */}
      {isLiveTrafficActive && lastIngestedTx && (
        <div className="fixed bottom-5 right-5 z-50 bg-slate-900/95 border border-emerald-500/50 shadow-2xl rounded-xl p-3 flex items-center space-x-3 text-xs font-mono animate-fade-in backdrop-blur-md">
          <div className="w-2.5 h-2.5 rounded-full bg-emerald-400 animate-ping shrink-0" />
          <div>
            <div className="flex items-center space-x-1.5 font-bold text-white">
              <span className={lastIngestedTx.type === 'CREDIT' ? 'text-emerald-400' : 'text-slate-200'}>
                {lastIngestedTx.type === 'CREDIT' ? '+' : '-'}₹{lastIngestedTx.amountInr.toLocaleString()}
              </span>
              <span className="text-slate-400 font-normal">→ {lastIngestedTx.recipient}</span>
            </div>
            <div className="text-[10px] text-slate-400 mt-0.5">
              Ref: {lastIngestedTx.referenceId} • Latency: {lastIngestedTx.latencyMs}ms • Redlock Armed
            </div>
          </div>
        </div>
      )}

      {/* Post-Quantum Cryptography & Quantum Readiness Studio Modal */}
      <PqcReadinessModal 
        isOpen={isPqcModalOpen} 
        onClose={() => setIsPqcModalOpen(false)} 
      />

      {/* Multi-Region CRDT Ledger & Overdraft Mitigation Studio Modal */}
      <MultiRegionCrdtModal 
        isOpen={isCrdtModalOpen} 
        onClose={() => setIsCrdtModalOpen(false)} 
      />

      {/* zk402 Agentic Payment Proof Studio Modal */}
      <Zk402AgentMandateModal 
        isOpen={isZk402ModalOpen} 
        onClose={() => setIsZk402ModalOpen(false)} 
      />

      {/* Proof-of-Latency Integrity (PoLI) Attestation Studio Modal */}
      <PoliAttestationModal 
        isOpen={isPoliModalOpen} 
        onClose={() => setIsPoliModalOpen(false)} 
      />
    </header>
  );
}
