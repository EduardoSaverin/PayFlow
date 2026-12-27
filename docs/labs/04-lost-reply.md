# Lab 04: lost reply

**Report from support:** "The app said the payment failed, but the bank took the money. One customer was charged three times."

**What the lab does:** for half of the payments the bank takes the money, but replies too late.

**Pass when:** the bank has exactly one charge per payment, and your record says `SUCCESS` within 20 seconds.
Answering "still processing" straight away is allowed.

**Investigate**
- Look at one payment in the bank's own records: `curl 'localhost:18104/lab/charges?paymentId=<id>'`.
  Do this before running another lab, because each lab clears the bank's records.
- Read the bank's contract at the top of `GatewayController.java`. Which promise is the code not using?
- Search the logs in Grafana (Explore, then Loki) for `Bank call failed`.

<details><summary>Hint 1</summary>What do you actually know after a timeout? List every possibility.</details>
<details><summary>Hint 2</summary>Two things need fixing: what you send when you try again, and what you record when you still don't know.</details>
<details><summary>Hint 3</summary>If a payment is left unfinished, something has to come back to it later. You run two copies of the service, so make that safe.</details>

**Interview questions**
- After which errors is it safe to try a *different* bank?
- The bank says "unknown reference". Does that prove the money didn't move?
- How long do you keep asking before a person gets involved?
