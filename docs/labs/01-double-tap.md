# Lab 01: double tap

**Report from support:** "A customer's app froze, so it sent the request again. They paid several times for one order."

**What the lab does:** sends the same payment 10 times at the same moment, with the same `Idempotency-Key`.

**Pass when:** exactly one payment exists per key, and none of the 10 requests gets a server error.

**Investigate**
- `PaymentService.create` already looks for an existing payment. Why isn't that enough?
- In `./payflow sql`: `SELECT idempotency_key, count(*) FROM payment GROUP BY 1 HAVING count(*) > 1 LIMIT 5;`

<details><summary>Hint 1</summary>Write out what two requests do, step by step, if they arrive one millisecond apart on two servers.</details>
<details><summary>Hint 2</summary>Only one part of this system is shared by both servers. Which rule could it enforce?</details>
<details><summary>Hint 3</summary>Your fix may be refused by data this lab already created. In production you couldn't just delete it. What would you do?</details>

**Interview questions**
- Would a lock inside the Java code work? Why not?
- What should the 2nd to 10th request receive while the first is still in progress?
- What if the same key arrives with a different amount?
