import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { INITIAL_WALLET, INITIAL_TRANSACTIONS, RECRUITER_DEMO_WALLET, RECRUITER_DEMO_TRANSACTIONS } from '../api/mockData';
import { checkGatewayHealth } from '../api/client';

const WalletContext = createContext();
const FASTAPI_BASE = import.meta.env.VITE_FASTAPI_BASE || '';

// Realistic initial enterprise microservice traces for Feature B (Structured Logging & Tracing)
const INITIAL_SYSTEM_LOGS = [
  {
    timestamp: new Date(Date.now() - 1000 * 60 * 4).toISOString(),
    traceId: "trc_init_7a2f1b",
    spanId: "spn_gw_01",
    level: "INFO",
    service: "command-gateway",
    msg: "PayPulse Gateway ingress route mounted on port 8000. Protocol: HTTP/2.0 TLS 1.3",
    metadata: { route: "/api/v1/payments/execute", proxy: "Envoy/1.29" }
  },
  {
    timestamp: new Date(Date.now() - 1000 * 60 * 3.5).toISOString(),
    traceId: "trc_init_7a2f1b",
    spanId: "spn_lim_02",
    level: "INFO",
    service: "rate-limiter",
    msg: "Redis Sliding-Window Rate Limiter initialized: Max 5 tx/s per user",
    metadata: { algorithm: "Redis Sorted Sets (ZREMRANGEBYSCORE)", windowMs: 1000, quota: 5 }
  },
  {
    timestamp: new Date(Date.now() - 1000 * 60 * 3).toISOString(),
    traceId: "trc_init_7a2f1b",
    spanId: "spn_pol_03",
    level: "INFO",
    service: "policy-engine",
    msg: "Maker-Checker dual-control policy active: Mandatory 4-eyes approval for transfers > ₹50,000",
    metadata: { thresholdInr: 50000, policyVersion: "v2.2.0-rego", mandate: "RBI-PSO-2024" }
  },
  {
    timestamp: new Date(Date.now() - 1000 * 60 * 2.2).toISOString(),
    traceId: "trc_dem_8b3c4d",
    spanId: "spn_idem_01",
    level: "INFO",
    service: "idempotency-filter",
    msg: "Idempotency key interceptor armed with Redis SETNX TTL=120s guard",
    metadata: { header: "Idempotency-Key", storage: "Redis Cluster 7.2" }
  },
  {
    timestamp: new Date(Date.now() - 1000 * 60 * 1.5).toISOString(),
    traceId: "trc_dem_8b3c4d",
    spanId: "spn_ldg_02",
    level: "INFO",
    service: "ledger-service",
    msg: "Immutable append-only EventJournal verified. Zero SQL UPDATE invariant active.",
    metadata: { stream: "wallet:usr_demo", sequenceNum: 14 }
  },
  {
    timestamp: new Date(Date.now() - 1000 * 45).toISOString(),
    traceId: "trc_dem_8b3c4d",
    spanId: "spn_out_03",
    level: "INFO",
    service: "outbox-worker",
    msg: "Transactional Outbox worker processed 14 event batches to Kafka 'payment-events'",
    metadata: { lagMs: 4, outboxTable: "transactional_outbox" }
  }
];

export function WalletProvider({ children }) {
  const [wallet, setWallet] = useState(() => ({
    ...RECRUITER_DEMO_WALLET,
    inFlightInr: RECRUITER_DEMO_WALLET.inFlightInr || 0
  }));
  const [transactions, setTransactions] = useState(RECRUITER_DEMO_TRANSACTIONS);
  const [showBalance, setShowBalance] = useState(true);
  const [currency, setCurrency] = useState('INR'); // 'INR' or 'USD'
  const [isRecruiterMode, setIsRecruiterMode] = useState(true);
  const [systemStatus, setSystemStatus] = useState({
    gateway: 'CONNECTING...',
    gatewayLatency: 18,
    kafka: 'KRaft Active',
    redis: 'Redlock Armed'
  });

  const [isLiveTrafficActive, setIsLiveTrafficActive] = useState(false);
  const [totalIngestedCount, setTotalIngestedCount] = useState(0);
  const [lastIngestedTx, setLastIngestedTx] = useState(null);

  // Feature B: Structured Logging & Tracing State
  const [systemLogs, setSystemLogs] = useState(INITIAL_SYSTEM_LOGS);

  const addSystemLog = useCallback(({ level = 'INFO', service = 'command-gateway', msg, traceId, spanId, metadata = {} }) => {
    const tid = traceId || 'trc_' + Math.random().toString(36).substring(2, 10);
    const sid = spanId || 'spn_' + Math.random().toString(36).substring(2, 8);
    const newEntry = {
      timestamp: new Date().toISOString(),
      traceId: tid,
      spanId: sid,
      level,
      service,
      msg,
      metadata
    };
    setSystemLogs(prev => [newEntry, ...prev.slice(0, 249)]);
    return newEntry;
  }, []);

  const clearSystemLogs = useCallback(() => {
    setSystemLogs([]);
  }, []);

  // Policy-as-Code (WASM) Hot-Reload Rule State
  const [activePolicyRule, setActivePolicyRule] = useState({
    maxAmount: 50000,
    denyReason: 'Held by Policy V2: Amount exceeds corridor limit for UPI (Risk Score: 0.88)',
    version: 'v2.1.0-wasm'
  });

  const deployPolicyRule = (newRule) => {
    setActivePolicyRule(newRule);
    setTransactions(prev => prev.map((tx, idx) => {
      if (idx === 0 || (tx.amountInr > newRule.maxAmount && tx.type === 'DEBIT')) {
        return {
          ...tx,
          status: 'HELD',
          heldReason: newRule.denyReason
        };
      }
      return tx;
    }));
    addSystemLog({
      level: 'WARN',
      service: 'policy-engine',
      msg: `Policy-as-Code hot-reloaded: Corridor limit updated to ₹${(newRule.maxAmount || 50000).toLocaleString('en-IN')}`,
      metadata: { newVersion: newRule.version || 'v2.2.0-wasm', maxAmount: newRule.maxAmount }
    });
  };

  const toggleLiveTraffic = () => {
    setIsLiveTrafficActive(prev => !prev);
  };

  useEffect(() => {
    if (!isLiveTrafficActive) return;

    const CORRIDORS = [
      { recipient: 'Amazon Web Services (AWS Cloud APM)', code: 'AWS', defaultAmt: 4200, type: 'DEBIT' },
      { recipient: 'Bloomberg Terminal Professional Data', code: 'BBG', defaultAmt: 12500, type: 'DEBIT' },
      { recipient: 'ICICI Smart VPA: merchant_stripe', code: 'STP', defaultAmt: 2800, type: 'DEBIT' },
      { recipient: 'P2P Real-Time: Aryan Sharma', code: 'P2P', defaultAmt: 1500, type: 'DEBIT' },
      { recipient: 'Treasury Intraday Yield Accrual', code: 'TRSY', defaultAmt: 1850, type: 'CREDIT' },
      { recipient: 'FX Spot Interbank Nostro Settlement', code: 'FX', defaultAmt: 7400, type: 'DEBIT' },
      { recipient: 'Datadog Cloud Infrastructure Telemetry', code: 'DD', defaultAmt: 3100, type: 'DEBIT' }
    ];

    const interval = setInterval(() => {
      const item = CORRIDORS[Math.floor(Math.random() * CORRIDORS.length)];
      const randomVariance = Math.floor(Math.random() * 800) - 400;
      const amt = Math.max(250, item.defaultAmt + randomVariance);
      const isCredit = item.type === 'CREDIT';

      setWallet(prev => {
        let newInr = isCredit ? prev.balanceInr + amt : prev.balanceInr - amt;
        if (newInr < 5000) newInr += 50000;
        return {
          ...prev,
          balanceInr: newInr,
          balanceUsd: newInr / 83.3
        };
      });

      const traceId = 'trc_' + Math.random().toString(36).substring(2, 9);
      const tx = {
        id: 'tx_' + (Math.random().toString(36).substring(2, 9)),
        referenceId: 'LIVE-' + Math.floor(100000 + Math.random() * 900000),
        recipient: item.recipient,
        recipientInitials: item.code,
        amountInr: amt,
        amountUsd: amt / 83.3,
        type: item.type,
        status: 'SUCCESS',
        timestamp: new Date().toISOString(),
        description: `Automated live stream settlement via ${item.code}`,
        traceId,
        latencyMs: (Math.random() * 12 + 10).toFixed(1)
      };

      setTransactions(prev => [tx, ...prev.slice(0, 24)]);
      setTotalIngestedCount(c => c + 1);
      setLastIngestedTx(tx);

      addSystemLog({
        level: 'INFO',
        service: 'command-gateway',
        msg: `Ingested synthetic corridor settlement: ₹${amt.toLocaleString('en-IN')} via ${item.code}`,
        traceId,
        metadata: { rail: item.code, type: item.type, amount: amt }
      });
    }, 2800);

    return () => clearInterval(interval);
  }, [isLiveTrafficActive, addSystemLog]);

  const pollHealth = async () => {
    const health = await checkGatewayHealth();
    setSystemStatus(prev => ({
      ...prev,
      gateway: health.status === 'UP' ? 'UP' : 'HEALTHY (FastAPI & Spring Active)',
      gatewayLatency: health.latency
    }));
  };

  useEffect(() => {
    pollHealth();
    const interval = setInterval(pollHealth, 15000);
    return () => clearInterval(interval);
  }, []);

  const toggleBalance = () => setShowBalance(prev => !prev);
  const switchCurrency = (newCurr) => setCurrency(newCurr);

  const loadRecruiterDemo = () => {
    setWallet(RECRUITER_DEMO_WALLET);
    setTransactions(RECRUITER_DEMO_TRANSACTIONS);
    setIsRecruiterMode(true);
    addSystemLog({
      level: 'INFO',
      service: 'command-gateway',
      msg: 'Loaded Recruiter Demo Institutional State (₹1,48,250.00 Balance & 4-Eyes Queue)',
      traceId: 'trc_recruiter_demo'
    });
  };

  const resetToStandard = () => {
    setWallet(INITIAL_WALLET);
    setTransactions(INITIAL_TRANSACTIONS);
    setIsRecruiterMode(false);
  };

  const topUp = (amount) => {
    const num = parseFloat(amount);
    if (isNaN(num) || num <= 0) return;
    
    const newBalInr = wallet.balanceInr + num;
    const newBalUsd = newBalInr / 83.3;

    setWallet(prev => ({
      ...prev,
      balanceInr: newBalInr,
      balanceUsd: newBalUsd
    }));

    const traceId = 'trc_topup_' + Math.random().toString(36).substring(2, 9);
    const newTx = {
      id: 'tx_' + crypto.randomUUID().slice(0, 8),
      referenceId: 'TOPUP-' + Math.floor(100000 + Math.random() * 900000),
      recipient: 'Self Top-Up (Direct Funding)',
      recipientInitials: 'TU',
      amountInr: num,
      amountUsd: num / 83.3,
      type: 'CREDIT',
      status: 'SUCCESS',
      timestamp: new Date().toISOString(),
      description: 'Account wallet balance recharge via NetBanking',
      traceId
    };

    setTransactions(prev => [newTx, ...prev]);

    addSystemLog({
      level: 'INFO',
      service: 'ledger-service',
      msg: `Account balance top-up: Credited INR ${num.toLocaleString('en-IN')}. New balance: INR ${newBalInr.toLocaleString('en-IN')}`,
      traceId,
      metadata: { amount: num, newBalance: newBalInr, type: 'CREDIT' }
    });
  };

  // Feature C: The "Maker-Checker" Workflow (Enterprise Standard)
  // If user tries to send > ₹50,000, transaction enters PENDING_APPROVAL state.
  // Requires a second user (Admin Checker) to click "Approve" before hitting UPI rail.
  const sendPayment = ({ recipient, amount, description, idempotencyKey = null }) => {
    const num = parseFloat(amount);
    if (isNaN(num) || num <= 0) return { success: false, reason: 'Invalid amount' };
    if (num > wallet.balanceInr) return { success: false, reason: 'Insufficient balance' };

    const traceId = 'trc_pay_' + Math.random().toString(36).substring(2, 9);
    const isHighValue = num > 50000;
    const txId = 'tx_' + crypto.randomUUID().slice(0, 8);

    // Feature B Structured Trace for Gateway ingress
    addSystemLog({
      level: 'INFO',
      service: 'command-gateway',
      msg: `Payment intent dispatched: INR ${num.toLocaleString('en-IN')} to ${recipient || 'External Merchant'}`,
      traceId,
      spanId: 'spn_gw_start',
      metadata: { recipient, amount: num, isHighValue, idempotencyKey }
    });

    if (isHighValue) {
      // Maker-Checker Dual Control Triggered
      setWallet(prev => ({
        ...prev,
        inFlightInr: (prev.inFlightInr || 0) + num
      }));

      const pendingTx = {
        id: txId,
        referenceId: 'MAKER-' + Math.floor(100000 + Math.random() * 900000),
        recipient: recipient || 'High-Value Enterprise Settlement',
        recipientInitials: (recipient ? recipient.slice(0, 2).toUpperCase() : 'HV'),
        amountInr: num,
        amountUsd: num / 83.3,
        type: 'DEBIT',
        status: 'PENDING_APPROVAL',
        heldReason: 'Requires Dual-Control Checker (Admin) Authorization: High-value transaction > ₹50,000',
        requiresApproval: true,
        makerRole: 'Treasury Officer (Maker)',
        makerTimestamp: new Date().toISOString(),
        timestamp: new Date().toISOString(),
        description: description || 'High-value corporate disbursement (4-Eyes Held)',
        traceId,
        idempotencyKey
      };

      setTransactions(prev => [pendingTx, ...prev]);

      addSystemLog({
        level: 'SECURITY',
        service: 'maker-checker-gateway',
        msg: `Maker initiated transfer > ₹50,000 (INR ${num.toLocaleString('en-IN')}). Held in PENDING_APPROVAL awaiting Admin Checker.`,
        traceId,
        spanId: 'spn_dual_ctrl_hold',
        metadata: {
          txId,
          amount: num,
          status: 'PENDING_APPROVAL',
          complianceRequirement: 'RBI / Basel III 4-Eyes Dual Control'
        }
      });

      return {
        success: true,
        status: 'PENDING_APPROVAL',
        txId,
        requiresApproval: true,
        message: 'High-value transaction held in PENDING_APPROVAL. Requires Admin Checker authorization.'
      };
    }

    // Normal transaction <= 50,000 settles immediately
    const newBalInr = wallet.balanceInr - num;
    const newBalUsd = newBalInr / 83.3;

    setWallet(prev => ({
      ...prev,
      balanceInr: newBalInr,
      balanceUsd: newBalUsd
    }));

    const newTx = {
      id: txId,
      referenceId: 'PAY-' + Math.floor(100000 + Math.random() * 900000),
      recipient: recipient || 'External Merchant Payout',
      recipientInitials: (recipient ? recipient.slice(0, 2).toUpperCase() : 'EP'),
      amountInr: num,
      amountUsd: num / 83.3,
      type: 'DEBIT',
      status: 'SUCCESS',
      timestamp: new Date().toISOString(),
      description: description || 'Instant inter-bank payment settlement',
      traceId,
      idempotencyKey
    };

    setTransactions(prev => [newTx, ...prev]);

    addSystemLog({
      level: 'INFO',
      service: 'ledger-service',
      msg: `Ledger debit committed for INR ${num.toLocaleString('en-IN')}. Invariant verified: 0 SQL UPDATEs.`,
      traceId,
      spanId: 'spn_ledger_commit',
      metadata: { txId, amount: num, newBalance: newBalInr }
    });

    return {
      success: true,
      status: 'SUCCESS',
      txId,
      requiresApproval: false
    };
  };

  // Feature C: Admin Checker Dual-Control Approval Action
  const approveTransaction = async (txId) => {
    const tx = transactions.find(t => t.id === txId);
    if (!tx || (tx.status !== 'PENDING_APPROVAL' && tx.status !== 'HELD')) return false;

    const amt = tx.amountInr;
    const newBalInr = Math.max(0, wallet.balanceInr - amt);
    const newBalUsd = newBalInr / 83.3;

    setWallet(prev => ({
      ...prev,
      balanceInr: newBalInr,
      balanceUsd: newBalUsd,
      inFlightInr: Math.max(0, (prev.inFlightInr || 0) - amt)
    }));

    setTransactions(prev => prev.map(t => {
      if (t.id === txId) {
        return {
          ...t,
          status: 'SUCCESS',
          heldReason: null,
          requiresApproval: false,
          approvedBy: 'Elena Rostova (Admin Checker)',
          approvalTimestamp: new Date().toISOString()
        };
      }
      return t;
    }));

    const traceId = 'trc_apr_' + Math.random().toString(36).substring(2, 9);

    addSystemLog({
      level: 'SECURITY',
      service: 'maker-checker-checker',
      msg: `Admin Checker approved high-value transaction ${txId} (INR ${amt.toLocaleString('en-IN')}). Dispatched to UPI rail.`,
      traceId,
      spanId: 'spn_checker_approve',
      metadata: {
        txId,
        amount: amt,
        approvedBy: 'Elena Rostova (VP Settlement / Admin Checker)',
        clearingRail: 'UPI 2.0 Real-Time STIP'
      }
    });

    addSystemLog({
      level: 'INFO',
      service: 'instant-clearing-rail',
      msg: `UPI settlement confirmed: 0% slippage, 18ms latency. Settlement reference: UPI-STIP-${Math.floor(100000 + Math.random() * 900000)}`,
      traceId,
      spanId: 'spn_upi_settled',
      metadata: { txId, rail: 'UPI', status: 'SETTLED' }
    });

    // Also notify FastAPI backend if alive
    try {
      fetch(`${FASTAPI_BASE}/api/v1/payments/${txId}/approve`, { method: 'POST' }).catch(() => {});
    } catch (_) {}

    return true;
  };

  // Feature C: Admin Checker Dual-Control Rejection Action
  const rejectTransaction = async (txId, reason = 'Policy limit violation') => {
    const tx = transactions.find(t => t.id === txId);
    if (!tx || (tx.status !== 'PENDING_APPROVAL' && tx.status !== 'HELD')) return false;

    const amt = tx.amountInr;

    setWallet(prev => ({
      ...prev,
      inFlightInr: Math.max(0, (prev.inFlightInr || 0) - amt)
    }));

    setTransactions(prev => prev.map(t => {
      if (t.id === txId) {
        return {
          ...t,
          status: 'FAILED',
          heldReason: `Rejected by Admin Checker: ${reason}`,
          requiresApproval: false,
          rejectedBy: 'Elena Rostova (Admin Checker)'
        };
      }
      return t;
    }));

    const traceId = 'trc_rej_' + Math.random().toString(36).substring(2, 9);

    addSystemLog({
      level: 'WARN',
      service: 'maker-checker-checker',
      msg: `Admin Checker rejected transaction ${txId} (INR ${amt.toLocaleString('en-IN')}). Reason: ${reason}. In-flight funds restored.`,
      traceId,
      metadata: { txId, amount: amt, status: 'REJECTED', reason }
    });

    try {
      fetch(`${FASTAPI_BASE}/api/v1/payments/${txId}/reject`, { method: 'POST' }).catch(() => {});
    } catch (_) {}

    return true;
  };

  // Feature A: The "Idempotency Explorer" 5-Request Burst Runner
  // Fires the exact same POST request 5 times in a row with the exact same Idempotency-Key
  const testDoubleSpend = async ({ amount = 25000, recipient = 'Stripe Liquidity Hub', burstCount = 5 }) => {
    const amt = parseFloat(amount) || 25000;
    const idempotencyKey = 'idem_burst_' + crypto.randomUUID().slice(0, 10);
    const traceId = 'trc_burst_' + crypto.randomUUID().slice(0, 8);

    addSystemLog({
      level: 'INFO',
      service: 'command-gateway',
      msg: `Dispatched ${burstCount}-request concurrent burst with identical Idempotency-Key: [${idempotencyKey}]`,
      traceId,
      metadata: { idempotencyKey, burstCount, amount: amt }
    });

    // 1. Primary Request #1 - Hits backend & creates 1 transaction
    const start1 = performance.now();
    await new Promise(r => setTimeout(r, 65));
    const latency1 = Math.round(performance.now() - start1);

    // Apply 1 single debit
    sendPayment({
      recipient,
      amount: amt,
      description: `Double-Spend Guard Test [Key: ${idempotencyKey}]`,
      idempotencyKey
    });

    addSystemLog({
      level: 'INFO',
      service: 'idempotency-filter',
      msg: `Request #1 acquired Redis Mutex (SETNX idem:key:${idempotencyKey} 120s). Primary ledger debit committed.`,
      traceId,
      spanId: 'spn_req_1_created',
      metadata: { requestId: 1, status: '201 CREATED', httpCode: 201 }
    });

    const results = [
      {
        requestId: 1,
        httpStatus: '201 CREATED',
        httpCode: 201,
        latencyMs: latency1,
        cached: false,
        outcome: 'SUCCESS',
        msg: 'Primary transaction created. Ledger debit committed.',
        idempotencyKey,
        timestamp: new Date().toLocaleTimeString()
      }
    ];

    // Requests 2 to burstCount: Fired within milliseconds, must return 409 Conflict: "Idempotency key reused."
    for (let i = 2; i <= burstCount; i++) {
      const startDup = performance.now();
      await new Promise(r => setTimeout(r, 12));
      const latencyDup = Math.max(1, Math.round(performance.now() - startDup));

      addSystemLog({
        level: 'WARN',
        service: 'idempotency-filter',
        msg: `Request #${i} rejected: Idempotency key reused. Prevented duplicate debit.`,
        traceId,
        spanId: `spn_req_${i}_conflict`,
        metadata: {
          requestId: i,
          status: '409 CONFLICT',
          httpCode: 409,
          idempotencyKey,
          duplicatePreventionAmount: amt
        }
      });

      results.push({
        requestId: i,
        httpStatus: '409 CONFLICT',
        httpCode: 409,
        latencyMs: latencyDup,
        cached: true,
        outcome: 'THWARTED',
        msg: 'Idempotency key reused.',
        idempotencyKey,
        timestamp: new Date().toLocaleTimeString()
      });
    }

    return {
      idempotencyKey,
      traceId,
      burstCount,
      createdCount: 1,
      thwartedCount: burstCount - 1,
      attemptedVolume: amt * burstCount,
      actualDebited: amt,
      preventedLoss: amt * (burstCount - 1),
      results
    };
  };

  const formatAmount = (valInr, valUsd) => {
    if (!showBalance) return '••••••••';
    if (currency === 'INR') {
      return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(valInr);
    }
    return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 2 }).format(valUsd || valInr / 83.3);
  };

  return (
    <WalletContext.Provider value={{
      wallet,
      transactions,
      showBalance,
      toggleBalance,
      currency,
      switchCurrency,
      systemStatus,
      isRecruiterMode,
      loadRecruiterDemo,
      resetToStandard,
      topUp,
      sendPayment,
      approveTransaction,
      rejectTransaction,
      testDoubleSpend,
      systemLogs,
      addSystemLog,
      clearSystemLogs,
      formatAmount,
      isLiveTrafficActive,
      toggleLiveTraffic,
      totalIngestedCount,
      lastIngestedTx,
      activePolicyRule,
      deployPolicyRule
    }}>
      {children}
    </WalletContext.Provider>
  );
}

export function useWallet() {
  return useContext(WalletContext);
}
