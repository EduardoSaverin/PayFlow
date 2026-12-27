import http from 'k6/http';

const API = 'http://nginx';
const BANK = 'http://gateway-simulator:8080';
const json = { 'Content-Type': 'application/json' };

export function login() {
  const res = http.post(`${API}/auth/token`,
    JSON.stringify({ merchantId: 'demo-merchant', secret: 'local-demo-secret' }), { headers: json });
  if (res.status !== 200) throw new Error(`Login failed: ${res.status} ${res.body}`);
  return res.json('accessToken');
}

// Puts the bank into a known state, then logs in.
export function prepare(faults) {
  http.post(`${BANK}/lab/reset`);
  if (faults) http.post(`${BANK}/lab/faults`, JSON.stringify(faults), { headers: json });
  return { token: login() };
}

// Makes the bank healthy again but keeps its records, so you can inspect them after a lab.
export function healBank() {
  http.post(`${BANK}/lab/faults`, JSON.stringify({ latencyMs: 50, slowReplyPercent: 0 }), { headers: json });
}

export function paymentRequest(token, { key, userId, rupees }) {
  return {
    method: 'POST',
    url: `${API}/api/payments`,
    body: JSON.stringify({ userId, amountPaise: rupees * 100, method: 'UPI' }),
    params: {
      headers: { ...json, Authorization: `Bearer ${token}`, 'Idempotency-Key': key },
      tags: { name: 'create payment' },
      timeout: '20s',
    },
  };
}

export function pay(token, payment) {
  const r = paymentRequest(token, payment);
  return http.post(r.url, r.body, r.params);
}

export function get(token, path, name) {
  return http.get(`${API}/api/${path}`, {
    headers: { Authorization: `Bearer ${token}` }, tags: { name }, timeout: '20s',
  });
}

export function bankCharges(paymentId) {
  return http.get(`${BANK}/lab/charges?paymentId=${paymentId}`, { tags: { name: 'bank records' } }).json();
}

export const unique = () => `${Date.now()}-${Math.floor(Math.random() * 1e12)}`;
