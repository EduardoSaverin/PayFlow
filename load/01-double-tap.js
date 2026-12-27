// A customer's phone sends the same payment request 10 times at once, with the same idempotency key.
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { prepare, paymentRequest, get, unique } from './lib.js';

const extraPayments = new Counter('extra_payments_created');
const serverErrors = new Counter('server_errors');

export const options = {
  batch: 10,
  batchPerHost: 10,
  scenarios: { taps: { executor: 'per-vu-iterations', vus: 2, iterations: 20, maxDuration: '50s' } },
  thresholds: { extra_payments_created: ['count==0'], server_errors: ['count==0'], checks: ['rate==1'] },
};

export const setup = () => prepare();

export default function ({ token }) {
  const id = unique();
  const request = paymentRequest(token, { key: id, userId: `user-${id}`, rupees: 500 });
  const replies = http.batch(Array(10).fill(request));
  serverErrors.add(replies.filter((r) => r.status >= 500 || r.status === 0).length);

  const saved = get(token, `payments?idempotencyKey=${id}`, 'find by key').json();
  extraPayments.add(Math.max(0, saved.length - 1));
  check(saved, { 'exactly one payment exists': (s) => s.length === 1 });
}
