# Lab 03: slow bank

**Report from the on-call engineer:** "The bank got slow and our whole site went down. Even viewing an old payment failed."

This is the kind of failure described in accounts of Razorpay's IPL 2019 outages.

**What the lab does:** the bank takes 1.5 seconds per payment. 50 payments and 20 simple lookups arrive each second.

**Pass when:** 95% of lookups finish within 300 ms, and over 99% of lookups and payments work.

**Investigate**
- A lookup never calls the bank. What does it share with a payment?
- In Grafana, compare "Database connections in use", "Requests waiting for a connection" and
  "How long each connection is held".
- Open one slow `POST /api/payments` trace in Tempo (Explore, then Tempo).

<details><summary>Hint 1</summary>Work out the most payments per second you can finish with 20 connections if each is held for 1.5 seconds.</details>
<details><summary>Hint 2</summary>What decides when a connection is taken, and when it is given back?</details>
<details><summary>Hint 3</summary>After your fix, a crash can happen at a new point in the middle of a payment. What state is left behind?</details>

**Interview questions**
- Why is making the pool bigger not a real fix? What does it cost Postgres?
- Do virtual threads fix this?
- What would you do if the bank took 30 seconds?
