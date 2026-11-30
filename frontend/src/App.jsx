import React, { useState, useEffect } from 'react';
import { WalletProvider, useWallet } from './context/WalletContext';
import Header from './components/layout/Header';
import Navigation from './components/layout/Navigation';

// Overview Components
import HeroLedgerProofSpotlight from './components/overview/HeroLedgerProofSpotlight';
import GlobalSettlementMesh3D from './components/overview/GlobalSettlementMesh3D';
import StatCards from './components/overview/StatCards';
import BalanceChart from './components/overview/BalanceChart';
import QuickActions from './components/overview/QuickActions';
import TransactionsTable from './components/overview/TransactionsTable';
import FxConverter from './components/overview/FxConverter';
import RecurringPayments from './components/overview/RecurringPayments';
import ExpenseAnalytics from './components/overview/ExpenseAnalytics';
import BulkDisbursementEngine from './components/overview/BulkDisbursementEngine';
import NostroTreasuryDesk from './components/overview/NostroTreasuryDesk';
import LiquidityForecastDesk from './components/overview/LiquidityForecastDesk';
import LimitOrderBookStudio from './components/overview/LimitOrderBookStudio';
import TriangularArbitrageStudio from './components/overview/TriangularArbitrageStudio';
import InstantPaymentsRailStudio from './components/overview/InstantPaymentsRailStudio';
import InterchangePricingStudio from './components/overview/InterchangePricingStudio';
import CbdcSolvencyStudio from './components/overview/CbdcSolvencyStudio';
import ValueAtRiskStudio from './components/overview/ValueAtRiskStudio';
import TreasurySweepStudio from './components/overview/TreasurySweepStudio';
import BnplInstallmentStudio from './components/overview/BnplInstallmentStudio';
import AmmLiquidityPoolStudio from './components/overview/AmmLiquidityPoolStudio';
import MarginTradingStudio from './components/overview/MarginTradingStudio';
import TriPartyRepoStudio from './components/overview/TriPartyRepoStudio';
import CarbonOffsetStudio from './components/overview/CarbonOffsetStudio';
import ClsSettlementStudio from './components/overview/ClsSettlementStudio';
import SecuritiesLendingStudio from './components/overview/SecuritiesLendingStudio';
import IsdaSimmPrimeStudio from './components/overview/IsdaSimmPrimeStudio';
import ZkIdentityStudio from './components/overview/ZkIdentityStudio';
import HftMicrostructureStudio from './components/overview/HftMicrostructureStudio';
import SovereignMacroStudio from './components/overview/SovereignMacroStudio';

// Chaos Lab & Automation Suite
import LiveChaosTimeTravelConsole from './components/chaos/LiveChaosTimeTravelConsole';
import ChaosLab from './components/chaos/ChaosLab';
import AutomationSuite from './components/chaos/AutomationSuite';

// Saga Visualizer
import SagaVisualizer from './components/saga/SagaVisualizer';
import ChaosSagaStudio from './components/developer/ChaosSagaStudio';

// Developer & Kafka Sandbox
import KafkaStream from './components/developer/KafkaStream';
import IdempotencySandbox from './components/developer/IdempotencySandbox';
import WebhookSandbox from './components/developer/WebhookSandbox';
import WebhookDlqInspector from './components/developer/WebhookDlqInspector';
import MerchantVirtualAccounts from './components/developer/MerchantVirtualAccounts';
import MerchantPayoutStudio from './components/developer/MerchantPayoutStudio';
import ApiDocStudio from './components/developer/ApiDocStudio';
import DataMartConsole from './components/developer/DataMartConsole';
import DatabaseSchemaStudio from './components/developer/DatabaseSchemaStudio';
import CardSchemeStudio from './components/developer/CardSchemeStudio';
import NetworkTokenizationStudio from './components/developer/NetworkTokenizationStudio';
import CardIssuingStudio from './components/developer/CardIssuingStudio';
import B2bCardFleetStudio from './components/developer/B2bCardFleetStudio';
import OpenBankingStudio from './components/developer/OpenBankingStudio';
import HsmPinSecurityStudio from './components/developer/HsmPinSecurityStudio';

// Ledger & Dispute Components
import LedgerAuditExplorer from './components/audit/LedgerAuditExplorer';
import DisputeCenter from './components/audit/DisputeCenter';
import AmlComplianceCenter from './components/audit/AmlComplianceCenter';
import SecurityRbacStudio from './components/audit/SecurityRbacStudio';
import FraudRulesStudio from './components/audit/FraudRulesStudio';
import TimeTravelLedger from './components/audit/TimeTravelLedger';
import Iso20022Clearinghouse from './components/audit/Iso20022Clearinghouse';
import BsaEfilingStudio from './components/audit/BsaEfilingStudio';
import SchemeDisputeStudio from './components/audit/SchemeDisputeStudio';
import MuleRingDetectionStudio from './components/audit/MuleRingDetectionStudio';
import TaxComplianceStudio from './components/audit/TaxComplianceStudio';
import SwiftGpiTrackerStudio from './components/audit/SwiftGpiTrackerStudio';
import AchClearinghouseStudio from './components/audit/AchClearinghouseStudio';
import InterledgerConnectorStudio from './components/audit/InterledgerConnectorStudio';
import FidoBiometricSecurityStudio from './components/audit/FidoBiometricSecurityStudio';
import ThreeWayReconciliationStudio from './components/audit/ThreeWayReconciliationStudio';
import SystemLogsStudio from './components/audit/SystemLogsStudio';

// Telemetry & APM Component
import TelemetryHub from './components/telemetry/TelemetryHub';
import ClusterTopology from './components/telemetry/ClusterTopology';
import DistributedTracer from './components/telemetry/DistributedTracer';
import MultiRegionConsensusSimulator from './components/telemetry/MultiRegionConsensusSimulator';

import CommandPalette from './components/common/CommandPalette';
import ArchitectureBlueprintModal from './components/common/ArchitectureBlueprintModal';
import RecruiterWalkthroughTour from './components/common/RecruiterWalkthroughTour';
import AuditAttestationModal from './components/common/AuditAttestationModal';
import ResearchHub from './components/research/ResearchHub';

// RBAC & Institutional Breakthrough Studios
import { RbacProvider, useRbac } from './context/RbacContext';
import RbacLoginModal from './components/common/RbacLoginModal';
import IdempotencyExplorerStudio from './components/developer/IdempotencyExplorerStudio';
import WebCryptoProofVerifierStudio from './components/research/WebCryptoProofVerifierStudio';
import ChaosEngineStudio from './components/chaos/ChaosEngineStudio';
import PolicyAsCodeWasmStudio from './components/developer/PolicyAsCodeWasmStudio';
import AgentMandatesStudio from './components/developer/AgentMandatesStudio';
import DelegatedAgentsStudio from './components/agentic/DelegatedAgentsStudio';
import AgentWalletStudio from './components/agentic/AgentWalletStudio';
import AgentHallucinationStudio from './components/agentic/AgentHallucinationStudio';
import KernelGraphFraudStudio from './components/security/KernelGraphFraudStudio';
import FastApiModernStackStudio from './components/developer/FastApiModernStackStudio';
import ProofBundleDropzoneStudio from './components/research/ProofBundleDropzoneStudio';
import FormalProofsMpcStudio from './components/research/FormalProofsMpcStudio';
import ZkmlFraudStudio from './components/research/ZkmlFraudStudio';
import RaftClusterStudio from './components/chaos/RaftClusterStudio';
import HomomorphicBalanceStudio from './components/research/HomomorphicBalanceStudio';
import AutoscalingKedaStudio from './components/telemetry/AutoscalingKedaStudio';
import RailHealthStudio from './components/telemetry/RailHealthStudio';
import ResidualTrustWidget from './components/common/ResidualTrustWidget';

import { Sparkles, CheckCircle2, Award, ArrowUp, ArrowDown, Maximize2, Minimize2, SlidersHorizontal } from 'lucide-react';

import EnterpriseIamLogin from './components/auth/EnterpriseIamLogin';
import IamStorybookGallery from './components/auth/IamStorybookGallery';

function DashboardContent({ onLockSession }) {
  const [activeTab, setActiveTab] = useState('overview');
  const [overviewCategory, setOverviewCategory] = useState('all');
  const [isCommandPaletteOpen, setIsCommandPaletteOpen] = useState(false);
  const [isBlueprintOpen, setIsBlueprintOpen] = useState(false);
  const [isTourOpen, setIsTourOpen] = useState(false);
  const [isAttestationOpen, setIsAttestationOpen] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(typeof document !== 'undefined' ? !!document.fullscreenElement : false);
  const { isRecruiterMode, loadRecruiterDemo, resetToStandard, wallet } = useWallet();
  const { isRbacModalOpen, setIsRbacModalOpen, authAlert } = useRbac();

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

  return (
    <div className="min-h-screen bg-[#020617] text-slate-100 flex flex-col">
      {/* Top Header with Telemetry & Command Palette trigger */}
      <Header 
        onOpenCommandPalette={() => setIsCommandPaletteOpen(true)}
        onOpenArchitectureBlueprint={() => setIsBlueprintOpen(true)}
        onOpenAttestation={() => setIsAttestationOpen(true)}
        onLockSession={onLockSession}
      />

      {/* Distributed Architecture Blueprint Modal */}
      <ArchitectureBlueprintModal 
        isOpen={isBlueprintOpen} 
        onClose={() => setIsBlueprintOpen(false)} 
      />

      {/* 2-Min Executive Recruiter Guided Tour Modal */}
      <RecruiterWalkthroughTour
        isOpen={isTourOpen}
        onClose={() => setIsTourOpen(false)}
        setActiveTab={setActiveTab}
      />

      {/* Architectural Attestation & Compliance Certificate Modal */}
      <AuditAttestationModal
        isOpen={isAttestationOpen}
        onClose={() => setIsAttestationOpen(false)}
      />

      {/* Global Command Palette (Ctrl + K) */}
      <CommandPalette 
        isOpen={isCommandPaletteOpen} 
        onClose={() => setIsCommandPaletteOpen(false)} 
        setActiveTab={setActiveTab} 
      />

      {/* Institutional RBAC Login & Identity Session Modal */}
      <RbacLoginModal
        isOpen={isRbacModalOpen}
        onClose={() => setIsRbacModalOpen(false)}
      />

      {/* RBAC Global Auth Alert Notification */}
      {authAlert && (
        <div className={`py-2 px-4 text-center font-mono text-xs font-bold transition-all ${
          authAlert.type === 'error' 
            ? 'bg-rose-900/90 text-rose-200 border-b border-rose-500' 
            : 'bg-emerald-900/90 text-emerald-200 border-b border-emerald-500'
        }`}>
          {authAlert.message}
        </div>
      )}

      {/* Primary Linear Navigation Tabs */}
      <Navigation activeTab={activeTab} setActiveTab={setActiveTab} />

      {/* 1-Click Recruiter Demo Showcase Banner */}
      <div className="bg-gradient-to-r from-indigo-950/70 via-purple-950/40 to-slate-950 border-b border-indigo-500/20 py-2.5 px-4 sm:px-6 lg:px-8 xl:px-10 2xl:px-12">
        <div className="w-full max-w-[1920px] 2xl:max-w-none mx-auto flex flex-col sm:flex-row items-center justify-between gap-2.5 text-xs">
          <div className="flex items-center space-x-2 text-slate-300">
            <span className="flex h-2 w-2 rounded-full bg-indigo-400 animate-ping" />
            <span className="font-semibold text-white">Target Panels:</span>
            <span className="font-mono text-indigo-300">JP Morgan • Stripe • Razorpay • Morgan Stanley • TCS Digital</span>
          </div>

          <div className="flex items-center space-x-3">
            <button
              onClick={() => setIsTourOpen(true)}
              className="flex items-center space-x-1.5 px-3 py-1 rounded-full bg-slate-900 border border-slate-700/80 hover:border-slate-600 text-slate-300 hover:text-white transition-all text-xs font-medium"
            >
              <Sparkles className="w-3.5 h-3.5 text-indigo-400" />
              <span>2-Min Executive Tour</span>
            </button>

            <button
              onClick={() => setIsAttestationOpen(true)}
              className="flex items-center space-x-1.5 px-3 py-1 rounded-full bg-slate-900 border border-slate-700/80 hover:border-slate-600 text-amber-300 hover:text-white transition-all text-xs font-medium"
            >
              <Award className="w-3.5 h-3.5 text-amber-400" />
              <span>Audit Attestation</span>
            </button>

            <button
              onClick={loadRecruiterDemo}
              className={`flex items-center space-x-1.5 px-3.5 py-1 rounded-full font-medium transition-all shadow-lg ${
                isRecruiterMode
                  ? 'bg-gradient-to-r from-emerald-600 to-teal-500 text-white shadow-emerald-500/20 border border-emerald-400/30'
                  : 'bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white glow-indigo'
              }`}
            >
              <Sparkles className="w-3.5 h-3.5 text-amber-300" />
              <span>1-Click Recruiter Demo Access (₹50,000 Loaded)</span>
            </button>

            {isRecruiterMode && (
              <button
                onClick={resetToStandard}
                className="text-[11px] text-slate-400 hover:text-white transition-colors"
              >
                Reset Account
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Main Tab Content */}
      <main className="flex-1 w-full max-w-[1920px] 2xl:max-w-none mx-auto px-4 sm:px-6 lg:px-8 xl:px-10 2xl:px-12 py-6 space-y-6">
        {activeTab === 'overview' && (
          <div className="space-y-6 animate-fade-in">
            {/* Overview Sub-Filter & Quick Jump Bar */}
            <div className="bg-slate-900/90 border border-slate-800/80 rounded-2xl p-3 flex flex-wrap items-center justify-between gap-3 backdrop-blur-md shadow-lg">
              <div className="flex items-center space-x-2">
                <SlidersHorizontal className="w-4 h-4 text-indigo-400" />
                <span className="text-xs font-semibold text-white uppercase tracking-wider font-mono">Overview Viewport:</span>
              </div>

              <div className="flex flex-wrap items-center gap-1.5 text-xs font-medium">
                {[
                  { id: 'all', label: 'All Engines (Full Continuous Stream)' },
                  { id: 'treasury', label: '🏛️ Core Treasury & Balances' },
                  { id: 'markets', label: '📈 Capital Markets & HFT' },
                  { id: 'liquidity', label: '🌐 Institutional Liquidity & Repo' },
                  { id: 'risk', label: '🛡️ Risk, ZK & WebCrypto' },
                  { id: 'chaos', label: '⚡ Chaos Engine, Idempotency & WASM' },
                  { id: 'retail', label: '💳 Retail, Payments & Ledger (Until Last)' },
                ].map((cat) => (
                  <button
                    key={cat.id}
                    onClick={() => setOverviewCategory(cat.id)}
                    className={`px-3 py-1.5 rounded-xl transition-all font-mono text-xs ${
                      overviewCategory === cat.id
                        ? 'bg-indigo-600 text-white shadow-md shadow-indigo-600/30 border border-indigo-400/30 font-semibold'
                        : 'bg-slate-950/80 text-slate-400 hover:text-white hover:bg-slate-800 border border-slate-800/80'
                    }`}
                  >
                    <span>{cat.label}</span>
                  </button>
                ))}
              </div>

              <button
                onClick={() => {
                  const el = document.getElementById('ledger-transactions-section');
                  if (el) el.scrollIntoView({ behavior: 'smooth' });
                  else window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
                }}
                className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-gradient-to-r from-amber-600 to-amber-500 hover:from-amber-500 hover:to-amber-400 text-white text-xs font-mono shadow-md shadow-amber-600/20 transition-all ml-auto"
                title="Jump directly to the Last Section (Transactions & Ledger)"
              >
                <ArrowDown className="w-3.5 h-3.5 text-white animate-bounce" />
                <span className="hidden sm:inline">Jump to Last Section</span>
                <span className="sm:hidden">Last Section</span>
                <span>↓</span>
              </button>
            </div>

            {/* Project Hero Architecture: Event-Sourced Ledger with Merkle Proofs */}
            <HeroLedgerProofSpotlight />

            {/* 3D Real-Time Global Settlement Mesh & Holographic Corridor Engine */}
            <GlobalSettlementMesh3D />

            {/* Quick Actions (Send, Top Up, Request) */}
            {(overviewCategory === 'all' || overviewCategory === 'treasury') && (
              <QuickActions />
            )}

            {/* Core Metrics */}
            {(overviewCategory === 'all' || overviewCategory === 'treasury') && (
              <StatCards />
            )}

            {/* Liquidity Chart */}
            {(overviewCategory === 'all' || overviewCategory === 'treasury') && (
              <BalanceChart />
            )}

            {/* Multi-Currency Treasury & FX Spot Desk */}
            {(overviewCategory === 'all' || overviewCategory === 'treasury') && (
              <FxConverter />
            )}

            {/* Cross-Border Algorithmic Smart Order Routing & Nostro Desk */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <NostroTreasuryDesk />
            )}

            {/* Intraday Liquidity Forecasting & Central Bank Repo Desk */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <LiquidityForecastDesk />
            )}

            {/* Central Limit Order Book (CLOB) & Microsecond Matching Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <LimitOrderBookStudio />
            )}

            {/* Algorithmic Triangular FX Arbitrage & Bellman-Ford Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <TriangularArbitrageStudio />
            )}

            {/* Algorithmic Automated Market Maker (AMM) & Constant Product Liquidity Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <AmmLiquidityPoolStudio />
            )}

            {/* Institutional FX Margin Trading & Automated Liquidation Engine (CME / LCH Architecture) */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <MarginTradingStudio />
            )}

            {/* Institutional Tri-Party Repurchase Agreement (Repo) & Collateral Clearinghouse (SIFMA GMRA) */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <TriPartyRepoStudio />
            )}

            {/* Green FinTech Carbon Offset Clearinghouse & Scope 1-3 Embedded ESG Settlement Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <CarbonOffsetStudio />
            )}

            {/* Institutional FX Continuous Linked Settlement (CLS) & PVP Settlement Engine (Herstatt Risk Defense) */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <ClsSettlementStudio />
            )}

            {/* Institutional Securities Lending & Collateral Optimizer (ISLA GMSLA) */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <SecuritiesLendingStudio />
            )}

            {/* Institutional Cross-Asset Prime Brokerage & ISDA SIMM Margin Engine (BCBS-IOSCO) */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <IsdaSimmPrimeStudio />
            )}

            {/* W3C Decentralized Identity (DID) & Zero-Knowledge Proof (ZKP) KYC Selective Disclosure Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <ZkIdentityStudio />
            )}

            {/* Native Browser WebCrypto Proof Verifier & Adversarial Tamper Detection */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <WebCryptoProofVerifierStudio />
            )}

            {/* Distributed Chaos Engine & Multi-Vector Fault Injection Console */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <ChaosEngineStudio />
            )}

            {/* Idempotency Explorer & RFC 7231 Zero-Double-Spend Defense Studio */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <IdempotencyExplorerStudio />
            )}

            {/* Auditor Proof Bundle Dropzone & WebCrypto Merkle Verifier */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <ProofBundleDropzoneStudio />
            )}

            {/* Verifiable Agent Mandates (VAM) & Biscuit Attenuation Studio */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <AgentMandatesStudio />
            )}

            {/* Multi-Rail Health Matrix & Timeout Chaos Simulator */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <RailHealthStudio />
            )}

            {/* Policy-as-Code (WASM) Hot-Reload Engine & Sub-15µs Rego Evaluator */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <PolicyAsCodeWasmStudio />
            )}

            {/* Unified Modern FinTech Stack (FastAPI + PostgreSQL + Redis Rate Limiter) */}
            {(overviewCategory === 'all' || overviewCategory === 'chaos') && (
              <FastApiModernStackStudio />
            )}

            {/* High-Frequency Trading (HFT) Market Microstructure & Order Flow Toxicity Engine (VPIN) */}
            {(overviewCategory === 'all' || overviewCategory === 'markets') && (
              <HftMicrostructureStudio />
            )}

            {/* Autonomous Multi-Agent AI Liquidity Sovereign & Algorithmic Central Bank Macro-Stabilization Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'liquidity') && (
              <SovereignMacroStudio />
            )}

            {/* Direct Instant Payments Clearing Rail & STIP Engine (FedNow / UPI) */}
            {(overviewCategory === 'all' || overviewCategory === 'retail') && (
              <InstantPaymentsRailStudio />
            )}

            {/* Interchange++ (IC++) Dynamic Pricing & Marketplace Split Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'retail') && (
              <InterchangePricingStudio />
            )}

            {/* Programmable CBDC & Merkle Proof-of-Solvency Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <CbdcSolvencyStudio />
            )}

            {/* Real-Time Value-at-Risk (VaR) & Basel III Liquidity Risk Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <ValueAtRiskStudio />
            )}

            {/* Autonomous AI Agentic Treasury Liquidity Sweeper & Dynamic Overnight Cash Sweep */}
            {(overviewCategory === 'all' || overviewCategory === 'risk') && (
              <TreasurySweepStudio />
            )}

            {/* Real-Time Buy Now, Pay Later (BNPL) Multi-Tranche Installment Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'retail') && (
              <BnplInstallmentStudio />
            )}

            {/* Scheduled & Recurring Settlements and Spend Intelligence (Desktop 2-Column Grid) */}
            {(overviewCategory === 'all' || overviewCategory === 'retail') && (
              <div className="grid grid-cols-1 xl:grid-cols-2 gap-6 items-start">
                <RecurringPayments />
                <ExpenseAnalytics />
              </div>
            )}

            {/* High-Volume Bulk Payout & Payroll Engine */}
            {(overviewCategory === 'all' || overviewCategory === 'retail') && (
              <BulkDisbursementEngine />
            )}

            {/* Ledger Transactions (The Final Settlement Leg - Until Last) */}
            {(overviewCategory === 'all' || overviewCategory === 'retail' || overviewCategory === 'treasury') && (
              <div id="ledger-transactions-section" className="space-y-4">
                <TransactionsTable />
                {/* Terminal Ledger Checkpoint */}
                <div className="p-4 rounded-2xl bg-gradient-to-r from-emerald-950/40 via-slate-900 to-indigo-950/40 border border-emerald-500/30 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs font-mono">
                  <div className="flex items-center space-x-2 text-emerald-400">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    <span className="font-semibold text-white">Terminal Ledger Checkpoint Reached</span>
                    <span className="text-slate-400">• Double-Entry Zero-Sum Invariant Active</span>
                  </div>
                  <div className="flex items-center space-x-2">
                    <span className="px-2.5 py-1 rounded-full bg-emerald-500/10 border border-emerald-500/20 text-emerald-300">
                      All 32 Settlement Engines & Frontier Studios Mounted
                    </span>
                  </div>
                </div>
              </div>
            )}
          </div>
        )}

        {activeTab === 'chaos-console' && (
          <div className="space-y-6 animate-fade-in">
            <LiveChaosTimeTravelConsole />
          </div>
        )}

        {activeTab === 'zkml' && (
          <div className="space-y-6 animate-fade-in">
            <ZkmlFraudStudio />
          </div>
        )}

        {activeTab === 'raft' && (
          <div className="space-y-6 animate-fade-in">
            <RaftClusterStudio />
          </div>
        )}

        {activeTab === 'homomorphic' && (
          <div className="space-y-6 animate-fade-in">
            <HomomorphicBalanceStudio />
          </div>
        )}

        {activeTab === 'keda' && (
          <div className="space-y-6 animate-fade-in">
            <AutoscalingKedaStudio />
          </div>
        )}

        {activeTab === 'agentic' && (
          <div className="space-y-6 animate-fade-in">
            <AgentHallucinationStudio />
            <DelegatedAgentsStudio />
            <AgentWalletStudio />
          </div>
        )}

        {activeTab === 'research' && (
          <div className="space-y-6 animate-fade-in">
            <HomomorphicBalanceStudio />
            <ZkmlFraudStudio />
            <FormalProofsMpcStudio />
            <ProofBundleDropzoneStudio />
            <WebCryptoProofVerifierStudio />
            <ResearchHub />
          </div>
        )}

        {activeTab === 'chaos' && (
          <div className="space-y-6 animate-fade-in">
            <RaftClusterStudio />
            <ChaosSagaStudio />
            <ChaosEngineStudio />
            <ChaosLab />
            <AutomationSuite />
          </div>
        )}

        {activeTab === 'saga' && (
          <div className="space-y-6 animate-fade-in">
            <ChaosSagaStudio />
            <SagaVisualizer />
          </div>
        )}

        {activeTab === 'audit' && (
          <div className="space-y-6 animate-fade-in">
            {/* Phase 5: Native ISO 20022 Messaging & Recon 3.0 Engine */}
            <Iso20022Clearinghouse />
            <ThreeWayReconciliationStudio />

            {/* Phase 3: Kernel Defense (eBPF/XDP) & In-Stream Graph Fraud Analytics */}
            <KernelGraphFraudStudio />

            {/* FIDO2 / WebAuthn Passwordless Cryptography & Continuous Behavioral Biometrics */}
            <FidoBiometricSecurityStudio />

            {/* W3C / RFC 4204 Cross-Chain Atomic Settlement & Interledger (ILP) Connector */}
            <InterledgerConnectorStudio />

            <SwiftGpiTrackerStudio />
            <AchClearinghouseStudio />
            <TaxComplianceStudio />
            <MuleRingDetectionStudio />
            <BsaEfilingStudio />
            <TimeTravelLedger />
            <FraudRulesStudio />
            <SecurityRbacStudio />
            <LedgerAuditExplorer />
            <SchemeDisputeStudio />
            <DisputeCenter />
            <AmlComplianceCenter />
          </div>
        )}

        {activeTab === 'developer' && (
          <div className="space-y-6 animate-fade-in">
            <AgentMandatesStudio />
            <IdempotencyExplorerStudio />
            <PolicyAsCodeWasmStudio />
            <HsmPinSecurityStudio />
            <OpenBankingStudio />
            <CardIssuingStudio />
            <B2bCardFleetStudio />
            <NetworkTokenizationStudio />
            <CardSchemeStudio />
            <DatabaseSchemaStudio />
            <ApiDocStudio />
            <DataMartConsole />
            <MerchantVirtualAccounts />
            <MerchantPayoutStudio />
            <WebhookSandbox />
            <WebhookDlqInspector />
            <IdempotencySandbox />
            <KafkaStream />
          </div>
        )}

        {activeTab === 'logs' && (
          <div className="space-y-6 animate-fade-in">
            <SystemLogsStudio />
          </div>
        )}

        {activeTab === 'telemetry' && (
          <div className="space-y-6 animate-fade-in">
            <AutoscalingKedaStudio />
            <RailHealthStudio />
            <MultiRegionConsensusSimulator />
            <DistributedTracer />
            <TelemetryHub />
            <ClusterTopology />
          </div>
        )}
      </main>

      {/* Enterprise Architecture Footer */}
      <footer className="border-t border-slate-800/80 bg-slate-950/80 py-6 text-xs text-slate-400">
        <div className="w-full max-w-[1920px] 2xl:max-w-none mx-auto px-4 sm:px-6 lg:px-8 xl:px-10 2xl:px-12 flex flex-col md:flex-row items-center justify-between gap-4">
          <div className="flex items-center space-x-4">
            <span className="font-semibold text-slate-300">PayPulse FinTech Core</span>
            <span>•</span>
            <span className="font-mono">Spring Boot 3.2.5</span>
            <span>•</span>
            <span className="font-mono">Redisson 3.28</span>
            <span>•</span>
            <span className="font-mono">Kafka 3.7 KRaft</span>
            <span>•</span>
            <span className="font-mono">OpenPDF 1.3.38</span>
          </div>

          <div className="flex items-center space-x-2 font-mono text-[11px] text-slate-400">
            <span className="w-2 h-2 rounded-full bg-emerald-400" />
            <span>Zero Double-Spend Protocol Active</span>
          </div>
        </div>
      </footer>

      {/* Floating Desktop Quick-Dock: Fullscreen Toggle & Jump to Last Section */}
      <div className="fixed bottom-5 right-5 z-50 flex items-center space-x-2 bg-slate-900/90 border border-slate-700/80 backdrop-blur-xl px-3 py-2 rounded-2xl shadow-2xl shadow-black/80">
        <button
          onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
          className="flex items-center space-x-1 px-2.5 py-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white text-xs font-mono transition-all"
          title="Scroll to Top"
        >
          <ArrowUp className="w-3.5 h-3.5 text-indigo-400" />
          <span>Top</span>
        </button>
        <button
          onClick={() => {
            const lastEl = document.getElementById('ledger-transactions-section');
            if (lastEl) lastEl.scrollIntoView({ behavior: 'smooth' });
            else window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
          }}
          className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-gradient-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white text-xs font-medium shadow-md shadow-indigo-600/30 transition-all"
          title="Jump directly to the Last Section (Transactions Ledger & Footer)"
        >
          <ArrowDown className="w-3.5 h-3.5 text-amber-300" />
          <span>Jump to Last Section ↓</span>
        </button>
        <button
          onClick={toggleFullscreen}
          className="p-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white transition-all"
          title={isFullscreen ? "Exit Fullscreen (F11)" : "Enter Fullscreen Desktop Mode (F11)"}
        >
          {isFullscreen ? <Minimize2 className="w-4 h-4 text-emerald-400" /> : <Maximize2 className="w-4 h-4 text-indigo-400" />}
        </button>
      </div>
      
      {/* Residual Trust Boundary Ledger & Matrix Widget */}
      <ResidualTrustWidget />
    </div>
  );
}

function MainAppContent() {
  const [isAuthenticated, setIsAuthenticated] = useState(() => {
    try {
      const saved = localStorage.getItem('paypulse_session');
      if (saved) {
        const parsed = JSON.parse(saved);
        return !!parsed.isAuthenticated;
      }
    } catch (_) {}
    return false;
  });

  const [authenticatedUser, setAuthenticatedUser] = useState(() => {
    try {
      const saved = localStorage.getItem('paypulse_session');
      if (saved) {
        const parsed = JSON.parse(saved);
        return parsed.user || null;
      }
    } catch (_) {}
    return null;
  });

  const [showStorybook, setShowStorybook] = useState(false);
  const { switchRole } = useRbac();

  // Restore RBAC role on page refresh
  useEffect(() => {
    if (authenticatedUser?.role) {
      if (authenticatedUser.role === 'AUDITOR') {
        switchRole('COMPLIANCE_AUDITOR');
      } else if (authenticatedUser.role === 'ADMIN' || authenticatedUser.role === 'MAKER_ADMIN') {
        switchRole('SETTLEMENT_CHECKER');
      } else if (authenticatedUser.role === 'AI_AGENT') {
        switchRole('DEVOPS_SRE');
      } else {
        switchRole('TREASURY_OFFICER');
      }
    }
  }, []);

  const handleAuthenticated = (user) => {
    setAuthenticatedUser(user);
    setIsAuthenticated(true);

    try {
      localStorage.setItem('paypulse_session', JSON.stringify({
        isAuthenticated: true,
        user,
        savedAt: new Date().toISOString()
      }));
    } catch (_) {}

    // Sync RBAC context with persona or authenticated role
    if (user.role === 'AUDITOR') {
      switchRole('COMPLIANCE_AUDITOR');
    } else if (user.role === 'ADMIN' || user.role === 'MAKER_ADMIN') {
      switchRole('SETTLEMENT_CHECKER');
    } else if (user.role === 'AI_AGENT') {
      switchRole('DEVOPS_SRE');
    } else {
      switchRole('TREASURY_OFFICER');
    }
  };

  const handleLogout = () => {
    setIsAuthenticated(false);
    setAuthenticatedUser(null);
    try {
      localStorage.removeItem('paypulse_session');
    } catch (_) {}
  };

  if (showStorybook) {
    return <IamStorybookGallery onBackToLogin={() => setShowStorybook(false)} />;
  }

  if (!isAuthenticated) {
    return (
      <div className="relative">
        <EnterpriseIamLogin onAuthenticated={handleAuthenticated} />
        {/* Floating Storybook Trigger for Reviewers */}
        <div className="fixed bottom-3 left-4 z-50">
          <button
            onClick={() => setShowStorybook(true)}
            className="flex items-center space-x-1.5 px-3 py-1.5 rounded-xl bg-slate-900/90 border border-slate-700/80 hover:border-cyan-500/80 text-[11px] font-mono text-cyan-400 hover:text-cyan-300 backdrop-blur-md shadow-lg transition-all"
          >
            <span>Storybook / State Gallery</span>
          </button>
        </div>
      </div>
    );
  }

  return <DashboardContent onLockSession={handleLogout} />;
}

export default function App() {
  return (
    <WalletProvider>
      <RbacProvider>
        <MainAppContent />
      </RbacProvider>
    </WalletProvider>
  );
}
