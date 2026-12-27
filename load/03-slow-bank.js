// The bank slows down to 1.5 seconds per payment. Other people only want to look up a finished payment,
// which never involves the bank.
import { check } from 'k6';
import { prepare, healBank, pay, get, unique } from './lib.js';
import http from 'k6/http';

export const options = {
  scenarios: {
    payments: { executor: 'constant-arrival-rate', exec: 'payments', rate: 50, timeUnit: '1s', duration: '30s', preAllocatedVUs: 400 },
    lookups: { executor: 'constant-arrival-rate', exec: 'lookups', rate: 20, timeUnit: '1s', duration: '25s', startTime: '5s', preAllocatedVUs: 100 },
  },
  thresholds: {
    'http_req_duration{name:look up payment}': ['p(95)<300'],
    'checks{kind:lookup}': ['rate>0.99'],
    'checks{kind:payment}': ['rate>0.99'],
  },
};

export function setup() {
  const { token } = prepare();
  const id = unique();
  const paymentId = pay(token, { key: id, userId: `user-${id}`, rupees: 100 }).json('id');
  http.post('http://gateway-simulator:8080/lab/faults', JSON.stringify({ latencyMs: 1500, slowReplyPercent: 0 }),
    { headers: { 'Content-Type': 'application/json' } });
  return { token, paymentId };
}

export function payments({ token }) {
  const id = unique();
  const res = pay(token, { key: id, userId: `user-${id}`, rupees: 100 });
  check(res, { 'payment accepted': (r) => r.status === 201 }, { kind: 'payment' });
}

export function lookups({ token, paymentId }) {
  const res = get(token, `payments/${paymentId}`, 'look up payment');
  check(res, { 'lookup worked': (r) => r.status === 200 }, { kind: 'lookup' });
}

export const teardown = healBank;
