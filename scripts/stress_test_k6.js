import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate, Trend } from 'k6/metrics';

// Custom Prometheus/K6 Metrics
const transactionSuccessRate = new Rate('paypulse_tx_success_rate');
const duplicateRejectionRate = new Rate('paypulse_duplicate_rejection_rate');
const settlementLatencyTrend = new Trend('paypulse_settlement_duration_ms');
const totalDisbursedCounter = new Counter('paypulse_total_disbursed_inr');

export const options = {
  scenarios: {
    // Ramp up to 5,000 concurrent Virtual Users (VUs)
    concurrency_surge: {
      executor: 'ramping-vus',
      startVUs: 100,
      stages: [
        { duration: '30s', target: 1000 },
        { duration: '1m', target: 5000 },
        { duration: '2m', target: 5000 },
        { duration: '30s', target: 0 },
      ],
      gracefulRampDown: '15s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'], // <1% network failures allowed
    http_req_duration: ['p(95)<100', 'p(99)<200'], // 95% under 100ms, 99% under 200ms
    paypulse_tx_success_rate: ['rate>0.99'],
  },
};

const BASE_URL = __ENV.GATEWAY_URL || 'http://localhost:8080';

export default function () {
  const userId = `usr_load_${Math.floor(Math.random() * 500)}`;
  const idempotencyKey = `idem_${userId}_${Math.floor(Date.now() / 1000)}_${Math.random().toString(36).substring(2, 7)}`;
  const amount = (Math.random() * 2000 + 100).toFixed(2);

  const payload = JSON.stringify({
    sourceWalletId: 'wlt_recruiter_demo_50k',
    targetWalletId: 'wlt_target_merchant_01',
    amount: parseFloat(amount),
    currency: 'INR',
    description: 'K6 High-Concurrency Settlement Load Test'
  });

  const params = {
    headers: {
      'Content-Type': 'application/json',
      'X-Idempotency-Key': idempotencyKey,
      'X-Trace-Id': `trc_k6_${__VU}_${__ITER}`,
      'Authorization': 'Bearer test_mock_jwt_token'
    },
    timeout: '5s'
  };

  const startTime = Date.now();
  const res = http.post(`${BASE_URL}/api/v1/payments`, payload, params);
  const duration = Date.now() - startTime;

  settlementLatencyTrend.add(duration);

  const isSuccess = check(res, {
    'status is 200 or 201': (r) => r.status === 200 || r.status === 201,
    'response has transactionId': (r) => r.body && r.body.includes('tx_'),
  });

  transactionSuccessRate.add(isSuccess);

  if (isSuccess) {
    totalDisbursedCounter.add(parseFloat(amount));
  }

  // Idempotency verification: replay the exact same idempotency key
  if (__ITER % 10 === 0) {
    const replayRes = http.post(`${BASE_URL}/api/v1/payments`, payload, params);
    const isCachedReplay = check(replayRes, {
      'replay returns cached 200': (r) => r.status === 200,
    });
    duplicateRejectionRate.add(isCachedReplay);
  }

  sleep(0.1);
}
