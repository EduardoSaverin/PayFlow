// For half of the payments the bank takes the money, but its reply arrives far too late.
// Your payment record must end up agreeing with the bank, and nobody may be charged twice.
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';
import { prepare, healBank, pay, get, bankCharges, unique } from './lib.js';

const chargedTwice = new Counter('customers_charged_more_than_once');
const wrongStatus = new Counter('charged_but_not_marked_success');

export const options = {
  scenarios: { customers: { executor: 'per-vu-iterations', vus: 10, iterations: 4, maxDuration: '100s' } },
  thresholds: {
    customers_charged_more_than_once: ['count==0'],
    charged_but_not_marked_success: ['count==0'],
    checks: ['rate==1'],
  },
};

export const setup = () => prepare({ latencyMs: 50, slowReplyPercent: 50 });

export default function ({ token }) {
  const id = unique();
  const res = pay(token, { key: id, userId: `user-${id}`, rupees: 1000 });
  if (!check(res, { 'request answered': (r) => r.status === 200 || r.status === 201 || r.status === 202 })) return;
  const payment = res.json();

  // "Not finished yet" is an honest answer, so allow up to 20 seconds to settle.
  let status = payment.status;
  for (let i = 0; i < 20 && status !== 'SUCCESS' && status !== 'FAILED'; i++) {
    sleep(1);
    status = get(token, `payments/${payment.id}`, 'look up payment').json('status');
  }

  const charges = bankCharges(payment.id).length;
  if (charges > 1) chargedTwice.add(1);
  if (charges > 0 && status !== 'SUCCESS') wrongStatus.add(1);
  check(null, { 'charged exactly once and marked success': () => charges === 1 && status === 'SUCCESS' });
}

export const teardown = healBank;
