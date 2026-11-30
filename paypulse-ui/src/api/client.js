import { INITIAL_WALLET, INITIAL_TRANSACTIONS } from './mockData';

const BASE_URL = import.meta.env.VITE_API_BASE || 'http://localhost:8080';

export async function checkGatewayHealth() {
  try {
    const start = performance.now();
    const res = await fetch(`${BASE_URL}/actuator/health`, { method: 'GET', signal: AbortSignal.timeout(2000) });
    const latency = Math.round(performance.now() - start);
    if (res.ok) {
      return { status: 'UP', latency };
    }
    return { status: 'DEGRADED', latency };
  } catch (e) {
    return { status: 'SIMULATED', latency: 18 };
  }
}

export async function createWallet(userId, currency = 'INR', initialBalance = 100000) {
  try {
    const res = await fetch(`${BASE_URL}/api/v1/wallets`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ userId, currency, initialBalance }),
      signal: AbortSignal.timeout(3000)
    });
    if (res.ok) {
      return await res.json();
    }
  } catch (e) {
    // Fallback simulation
  }
  return {
    success: true,
    data: {
      walletId: 'wlt_' + crypto.randomUUID().slice(0, 8),
      userId,
      balance: initialBalance,
      currency,
      status: 'ACTIVE',
      createdAt: new Date().toISOString()
    }
  };
}

export async function executeTransfer(transferPayload) {
  try {
    const res = await fetch(`${BASE_URL}/api/v1/wallets/transfer`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(transferPayload),
      signal: AbortSignal.timeout(4000)
    });
    const data = await res.json();
    return { ok: res.ok, status: res.status, data };
  } catch (e) {
    // Simulated realistic transfer
    await new Promise(r => setTimeout(r, 60));
    return {
      ok: true,
      status: 200,
      data: {
        success: true,
        data: {
          transferId: 'tx_' + crypto.randomUUID().slice(0, 8),
          amount: transferPayload.amount,
          sourceBalanceAfter: 1248500.50 - transferPayload.amount,
          status: 'COMPLETED',
          timestamp: new Date().toISOString()
        }
      }
    };
  }
}

export async function initiatePaymentSaga(paymentPayload, idempotencyKey) {
  try {
    const start = performance.now();
    const res = await fetch(`${BASE_URL}/api/v1/payments`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': idempotencyKey
      },
      body: JSON.stringify(paymentPayload),
      signal: AbortSignal.timeout(5000)
    });
    const latency = Math.round(performance.now() - start);
    const data = await res.json();
    return { ok: res.ok, status: res.status, data, latency };
  } catch (e) {
    await new Promise(r => setTimeout(r, 120));
    return {
      ok: true,
      status: 200,
      latency: 124,
      data: {
        success: true,
        data: {
          paymentId: 'pay_' + crypto.randomUUID().slice(0, 8),
          idempotencyKey,
          amount: paymentPayload.amount,
          status: 'COMPLETED',
          message: 'Payment processed successfully through distributed Saga',
          createdAt: new Date().toISOString()
        }
      }
    };
  }
}

export function downloadReceipt(transactionId) {
  const url = `${BASE_URL}/api/v1/notifications/receipts/${transactionId}`;
  window.open(url, '_blank');
}
