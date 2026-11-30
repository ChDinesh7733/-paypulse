import React, { useState, useEffect } from 'react';
import { Search, BarChart3, Flame, GitBranch, Terminal, Send, ArrowDownToLine, QrCode, Sparkles, X, ShieldAlert, Scale, Activity, History, Network, Database, Landmark, FileCode, Globe, Building2, CreditCard, Binary, Lock, Coins, ArrowUpDown, Zap, Percent, Smartphone, TrendingUp, ShoppingBag, Compass, Fingerprint, Leaf } from 'lucide-react';
import { useWallet } from '../../context/WalletContext';
import { useRbac } from '../../context/RbacContext';

export default function CommandPalette({ isOpen, onClose, setActiveTab }) {
  const [query, setQuery] = useState('');
  const [selectedIndex, setSelectedIndex] = useState(0);
  const { loadRecruiterDemo, resetToStandard } = useWallet();
  const { setIsRbacModalOpen } = useRbac();

  const commands = [
    { id: 'nav-overview', title: 'Go to Overview & Treasury', category: 'Navigation', icon: BarChart3, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-rbac-login', title: 'Open Institutional RBAC Login & Session JWT Token Inspector (5 Personas)', category: 'Security', icon: Lock, action: () => { setIsRbacModalOpen(true); onClose(); } },
    { id: 'nav-idempotency-explorer', title: 'Open Idempotency Explorer Studio (Block Double-Spends, Redis SETNX & 20-Thread Race Attack)', category: 'Settlement', icon: ShieldAlert, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-agent-mandates', title: 'Open Verifiable Agent Mandates (VAM) & Biscuit Token Studio (AI Bot Spend Caps & Kill-Switch)', category: 'AI Agents', icon: ShieldAlert, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-proof-dropzone', title: 'Open Auditor Proof Bundle Verifier Dropzone (W3C WebCrypto Subtle Drag & Drop SHA-256)', category: 'Cryptography', icon: Lock, action: () => { setActiveTab('research'); onClose(); } },
    { id: 'nav-rail-health', title: 'Open Multi-Rail Health Matrix & Timeout Chaos Simulator (UPI, BBPS, Cards Auto-Failover)', category: 'Telemetry', icon: Activity, action: () => { setActiveTab('telemetry'); onClose(); } },
    { id: 'nav-webcrypto-verifier', title: 'Open Native WebCrypto Proof Verifier Studio (ECDSA P-256, HMAC-SHA256 & 1-Bit Tamper Test)', category: 'Cryptography', icon: Lock, action: () => { setActiveTab('research'); onClose(); } },
    { id: 'nav-chaos-engine', title: 'Open Chaos Engine Studio (Fault Injection, Blast Radius & MTTR Recovery Telemetry)', category: 'Chaos', icon: Flame, action: () => { setActiveTab('chaos'); onClose(); } },
    { id: 'nav-policy-wasm', title: 'Open Policy-as-Code (WASM) Hot-Reload Studio (OPA/Rego DSL Compile & <15µs Verification)', category: 'Governance', icon: Binary, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-pricing', title: 'Open Interchange++ (IC++) Dynamic Pricing & Marketplace Split Engine (Durbin Cap)', category: 'Pricing', icon: Percent, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-instant-rail', title: 'Open FedNow & UPI Direct Instant Rail & STIP Engine (Sub-500ms Gross Settlement)', category: 'Settlement', icon: Zap, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-cbdc', title: 'Open Programmable CBDC & Cryptographic Merkle Proof-of-Solvency Engine (PoS / DvP)', category: 'Settlement', icon: Coins, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-var', title: 'Open Value-at-Risk (VaR) & Basel III Monte Carlo Risk Engine (10,000-Path Tail Risk)', category: 'Risk', icon: Activity, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-fx', title: 'Open Multi-Currency & FX Spot Desk', category: 'Treasury', icon: BarChart3, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-sor', title: 'Open Cross-Border Smart Order Routing (SOR) & Venue Evaluator', category: 'Treasury', icon: Globe, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-nostro', title: 'View Global Nostro-Vostro Central Bank Liquidity Buffers', category: 'Treasury', icon: Building2, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-forecast', title: 'Open Intraday Liquidity Forecasting & Central Bank Repo Desk (BCBS 248)', category: 'Treasury', icon: Coins, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-repo', title: 'Open Institutional Tri-Party Repurchase Agreement (Repo) & Collateral Clearinghouse (SIFMA GMRA)', category: 'Treasury', icon: Landmark, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-carbon', title: 'Open Green FinTech Carbon Offset & Scope 1-3 ESG Clearinghouse (Verra / Merkle Proofs)', category: 'Sustainability', icon: Leaf, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-cls', title: 'Open FX Continuous Linked Settlement (CLS) & PVP Engine (Herstatt Risk Defense)', category: 'Settlement', icon: Landmark, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-seclending', title: 'Open Institutional Securities Lending & Collateral Optimizer (ISLA GMSLA)', category: 'Financing', icon: Building2, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-simm', title: 'Open Cross-Asset Prime Brokerage & ISDA SIMM Margin Engine (BCBS-IOSCO)', category: 'Trading', icon: Scale, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-zkp', title: 'Open W3C Decentralized Identity & Zero-Knowledge Proof (ZKP) KYC Selective Disclosure Engine (zk-SNARK / Merkle)', category: 'Compliance', icon: Fingerprint, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-hft', title: 'Open HFT Market Microstructure & Order Flow Toxicity Engine (VPIN / Kyle\'s Lambda & Predatory Sniffer)', category: 'Trading', icon: Zap, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-sovereign', title: 'Open Autonomous AI Liquidity Sovereign & Central Bank Macro-Stabilization Engine (Taylor Rule / LOLR)', category: 'Treasury', icon: Landmark, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-clob', title: 'Open Central Limit Order Book (CLOB) & Microsecond Matching Engine', category: 'Trading', icon: ArrowUpDown, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-triangular-arb', title: 'Open Algorithmic Triangular FX Arbitrage & Bellman-Ford Engine', category: 'Trading', icon: TrendingUp, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-amm', title: 'Open Automated Market Maker (AMM) & Constant Product Liquidity Engine (x · y = k)', category: 'Trading', icon: Compass, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-margin', title: 'Open FX Margin Trading & Automated Liquidation Engine (CME / LCH Architecture)', category: 'Trading', icon: Scale, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-treasury-sweep', title: 'Open Autonomous AI Agentic Treasury Liquidity Sweeper & Overnight Cash Sweep (Fed ON RRP / T-Bills)', category: 'Treasury', icon: Landmark, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-bnpl', title: 'Open Buy Now, Pay Later (BNPL) Multi-Tranche Installment Engine & Automated Underwriting (Klarna / Affirm)', category: 'Financing', icon: ShoppingBag, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-recurring', title: 'View Scheduled & Recurring Settlements', category: 'Treasury', icon: BarChart3, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-expenses', title: 'View Automated Expense Categorization', category: 'Analytics', icon: BarChart3, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-bulk', title: 'Launch High-Volume Bulk Payout & Payroll Engine', category: 'Treasury', icon: BarChart3, action: () => { setActiveTab('overview'); onClose(); } },
    { id: 'nav-chaos', title: 'Go to Chaos Lab (Redlock Mutex)', category: 'Navigation', icon: Flame, action: () => { setActiveTab('chaos'); onClose(); } },
    { id: 'nav-tests', title: 'Run Automated 8-Suite Verification & Invariant Audit', category: 'Testing', icon: Flame, action: () => { setActiveTab('chaos'); onClose(); } },
    { id: 'nav-saga', title: 'Go to Saga Visualizer (Rollback)', category: 'Navigation', icon: GitBranch, action: () => { setActiveTab('saga'); onClose(); } },
    { id: 'nav-audit', title: 'Go to Ledger Audit & Disputes', category: 'Navigation', icon: Scale, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-netting', title: 'Open ISO 20022 Clearinghouse & Multilateral Netting Engine (DNS vs RTGS)', category: 'Settlement', icon: Landmark, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-ilp', title: 'Open Cross-Chain Atomic Settlement & Interledger (ILP) Connector (RFC 4204 / HTLC)', category: 'Settlement', icon: Network, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-swift-gpi-tracker', title: 'Open SWIFT gpi Real-Time Cross-Border Tracking Engine & Mandatory UETR (RFC 4122 / pacs.002)', category: 'Settlement', icon: Zap, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-ach-clearing', title: 'Open Multi-Rail Direct Debit & NACHA ACH Clearinghouse Engine (94-Char Fixed Width / R01-R29)', category: 'Settlement', icon: Landmark, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-iso20022', title: 'Generate ISO 20022 pacs.008 / pacs.009 Financial Message & SWIFT gpi', category: 'Settlement', icon: FileCode, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-timetravel', title: 'Open Time-Travel Ledger Replayer & Merkle Integrity Auditor', category: 'Auditing', icon: History, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-mule-graph', title: 'Open Graph-Based Money Mule Ring & Multi-Hop Smurfing Engine (BFS Cycle Traversal)', category: 'Security', icon: Network, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-fido', title: 'Open FIDO2 Passwordless & Behavioral Biometrics Studio (NIST AAL3 / PSD2 SCA)', category: 'Security', icon: Fingerprint, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-fraud', title: 'Open AI Anomaly & Fraud Rules Studio (Attack Simulation)', category: 'Security', icon: ShieldAlert, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-rbac', title: 'Open Dual-Control (Maker-Checker) & RBAC Studio', category: 'Security', icon: Scale, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-disputes-scheme', title: 'Open Visa VROL & Mastercard MasterCom Dispute Lifecycle (Compelling Evidence 3.0)', category: 'Disputes', icon: ShieldAlert, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-tax', title: 'Open Continuous Tax Clearing & IRS Form 1099-K Studio (IRC § 6050W & § 3406 / Sec 194-O)', category: 'Compliance', icon: Scale, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-bsa', title: 'Open FinCEN BSA Regulatory e-Filing Gateway (SAR Form 111 / CTR Form 112)', category: 'Compliance', icon: Scale, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-aml', title: 'Open Anti-Money Laundering (AML) & Sanctions Screening', category: 'Compliance', icon: Scale, action: () => { setActiveTab('audit'); onClose(); } },
    { id: 'nav-dev', title: 'Go to Kafka & Idempotency Sandbox', category: 'Navigation', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-openbanking', title: 'Open Banking Account Aggregator & PSD2 / FDX Biometric Consent Engine', category: 'Developer', icon: Building2, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-card', title: 'Open Card Scheme Gateway & ISO 8583 Bitmap Explorer (0100/0110)', category: 'Card Networks', icon: CreditCard, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-issuing-jit', title: 'Open Real-Time Card Issuing & Dynamic JIT Authorization Engine (Zero-Balance)', category: 'Card Networks', icon: CreditCard, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-b2b-fleet', title: 'Open Enterprise B2B Virtual Card Fleet & Granular Spend Rules Engine (Ramp / Brex)', category: 'Card Networks', icon: CreditCard, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-hsm', title: 'Open Hardware Security Module (HSM) & PCI PIN Security Studio (ISO 9564-1 / DUKPT)', category: 'Security', icon: Lock, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-token-tsp', title: 'Open EMVCo Network Tokenization & Apple Pay Decryption Engine', category: 'Security', icon: Smartphone, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-token', title: 'Open PCI-DSS L1 Zero-Knowledge Tokenization Vault (DPAN)', category: 'Security', icon: Lock, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-erd', title: 'Open FinTech Relational Schema & ERD Studio (PostgreSQL DDL)', category: 'Developer', icon: Database, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-sql', title: 'Open PostgreSQL Ledger Data Mart & SQL Console', category: 'Developer', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-docs', title: 'Open Interactive OpenAPI 3.0 Reference & SDK Generator', category: 'Developer', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-va', title: 'Manage Merchant Virtual Accounts & Smart VPAs', category: 'Developer', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-payouts', title: 'Open Merchant Multi-Rail Settlement & Instant Push-to-Card (OCT) Engine', category: 'Developer', icon: ArrowDownToLine, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-webhooks', title: 'Open Webhook & HMAC-SHA256 Sandbox', category: 'Developer', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-dlq', title: 'Open Webhook Dead Letter Queue (DLQ) & Re-drive Terminal', category: 'Developer', icon: Terminal, action: () => { setActiveTab('developer'); onClose(); } },
    { id: 'nav-telemetry', title: 'Go to APM & JVM Telemetry Hub', category: 'Observability', icon: Activity, action: () => { setActiveTab('telemetry'); onClose(); } },
    { id: 'nav-consensus', title: 'Open Multi-Region Active-Active DR Consensus & Raft Quorum Fencing', category: 'Infrastructure', icon: Globe, action: () => { setActiveTab('telemetry'); onClose(); } },
    { id: 'nav-tracer', title: 'Open Distributed OpenTelemetry Trace Waterfall & Span Explorer', category: 'Observability', icon: Network, action: () => { setActiveTab('telemetry'); onClose(); } },
    { id: 'nav-k8s', title: 'View Kubernetes Cluster Topology & HPA Autoscaling', category: 'Infrastructure', icon: Activity, action: () => { setActiveTab('telemetry'); onClose(); } },
    { id: 'act-demo', title: '1-Click Recruiter Demo Access (₹50,000 Loaded)', category: 'Recruiter', icon: Sparkles, action: () => { loadRecruiterDemo(); onClose(); } },
    { id: 'act-reset', title: 'Reset to Standard Treasury Account', category: 'Recruiter', icon: Sparkles, action: () => { resetToStandard(); onClose(); } },
  ];

  const filtered = commands.filter(c => 
    c.title.toLowerCase().includes(query.toLowerCase()) || 
    c.category.toLowerCase().includes(query.toLowerCase())
  );

  useEffect(() => {
    setSelectedIndex(0);
  }, [query]);

  useEffect(() => {
    const handleKeyDown = (e) => {
      if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
        e.preventDefault();
        if (isOpen) onClose();
        else onClose(false); // toggle trigger in parent
      }
      if (!isOpen) return;

      if (e.key === 'Escape') {
        onClose();
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSelectedIndex(prev => (prev + 1) % (filtered.length || 1));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSelectedIndex(prev => (prev - 1 + (filtered.length || 1)) % (filtered.length || 1));
      } else if (e.key === 'Enter' && filtered[selectedIndex]) {
        e.preventDefault();
        filtered[selectedIndex].action();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose, filtered, selectedIndex]);

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center pt-24 p-4">
      {/* Backdrop */}
      <div 
        className="fixed inset-0 bg-slate-950/80 backdrop-blur-sm transition-opacity"
        onClick={onClose}
      />

      {/* Palette Modal */}
      <div className="relative w-full max-w-xl bg-slate-900 border border-slate-700/80 rounded-2xl shadow-2xl overflow-hidden z-10 animate-fade-in">
        {/* Top Glow Accent */}
        <div className="h-1 bg-gradient-to-r from-indigo-500 via-emerald-500 to-indigo-500" />

        {/* Search Input Box */}
        <div className="flex items-center px-4 py-3.5 border-b border-slate-800">
          <Search className="w-5 h-5 text-slate-400 mr-3 flex-shrink-0" />
          <input
            type="text"
            autoFocus
            placeholder="Type a command or search platform (e.g. Chaos, Saga, Demo)..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className="w-full bg-transparent text-sm text-white placeholder-slate-500 focus:outline-none font-sans"
          />
          <kbd className="hidden sm:inline-block px-2 py-0.5 text-[10px] font-mono text-slate-400 bg-slate-800 rounded border border-slate-700">
            ESC
          </kbd>
        </div>

        {/* Command List */}
        <div className="max-h-80 overflow-y-auto p-2 space-y-1">
          {filtered.length === 0 ? (
            <div className="py-8 text-center text-xs text-slate-400 font-mono">
              No matching commands found.
            </div>
          ) : (
            filtered.map((cmd, idx) => {
              const Icon = cmd.icon;
              const isSelected = idx === selectedIndex;
              return (
                <button
                  key={cmd.id}
                  onClick={cmd.action}
                  onMouseEnter={() => setSelectedIndex(idx)}
                  className={`w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl text-left text-xs transition-colors ${
                    isSelected 
                      ? 'bg-indigo-600 text-white font-medium shadow' 
                      : 'text-slate-300 hover:bg-slate-800/60'
                  }`}
                >
                  <div className="flex items-center space-x-3">
                    <Icon className={`w-4 h-4 ${isSelected ? 'text-white' : 'text-slate-400'}`} />
                    <span>{cmd.title}</span>
                  </div>
                  <span className={`text-[10px] font-mono px-2 py-0.5 rounded ${
                    isSelected ? 'bg-indigo-700/80 text-indigo-200' : 'bg-slate-800 text-slate-400'
                  }`}>
                    {cmd.category}
                  </span>
                </button>
              );
            })
          )}
        </div>

        {/* Footer shortcuts info */}
        <div className="px-4 py-2 border-t border-slate-800/80 bg-slate-950/60 flex items-center justify-between text-[11px] font-mono text-slate-400">
          <div className="flex items-center space-x-3">
            <span>↑↓ Navigate</span>
            <span>↵ Select</span>
            <span>ESC Close</span>
          </div>
          <span className="text-indigo-400">PayPulse QuickNav</span>
        </div>
      </div>
    </div>
  );
}
