// Normal traffic with a healthy bank: 100 payments per second.
import { check } from 'k6';
import { prepare, pay, unique } from './lib.js';

export const options = {
  scenarios: { steady: { executor: 'constant-arrival-rate', rate: 100, timeUnit: '1s', duration: '30s', preAllocatedVUs: 100 } },
  thresholds: {
    checks: ['rate>0.999'],
    'http_req_duration{name:create payment}': ['p(95)<500'],
    dropped_iterations: ['count<10'],
  },
};

export const setup = () => prepare();

export default function ({ token }) {
  const id = unique();
  const res = pay(token, { key: id, userId: `user-${id}`, rupees: 100 });
  check(res, { 'payment succeeded': (r) => r.status === 201 && r.json('status') === 'SUCCESS' });
}
