// A user has 50,000 rupees left of a 10,00,000 daily limit. Twenty different 40,000 payments arrive together.
// Exactly one of them fits.
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { prepare, pay, paymentRequest, get, unique } from './lib.js';

const overLimit = new Counter('rupees_over_limit');
const serverErrors = new Counter('server_errors');

export const options = {
  batch: 20,
  batchPerHost: 20,
  scenarios: { rush: { executor: 'per-vu-iterations', vus: 1, iterations: 15, maxDuration: '50s' } },
  thresholds: { rupees_over_limit: ['count==0'], server_errors: ['count==0'], checks: ['rate==1'] },
};

export const setup = () => prepare();

export default function ({ token }) {
  const userId = `user-${unique()}`;
  pay(token, { key: `${userId}-first`, userId, rupees: 950000 });

  const requests = Array.from({ length: 20 }, (_, i) =>
    paymentRequest(token, { key: `${userId}-${i}`, userId, rupees: 40000 }));
  const replies = http.batch(requests);
  serverErrors.add(replies.filter((r) => r.status >= 500 || r.status === 0).length);

  const accepted = replies.filter((r) => r.status === 201).length;
  overLimit.add(Math.max(0, 950000 + accepted * 40000 - 1000000));
  const recorded = get(token, `limits/${userId}`, 'read limit').json('usedPaise') / 100;
  check(null, {
    'exactly one payment accepted': () => accepted === 1,
    'recorded usage matches accepted payments': () => recorded === 950000 + accepted * 40000,
  });
}
