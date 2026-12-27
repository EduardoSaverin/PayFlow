# Lab 02: daily limit

**Report from risk:** "The limit is 10,00,000 rupees a day. Some users went several lakh over it."

**What the lab does:** a user has 50,000 left. Twenty different 40,000 payments arrive together, so only one fits.

**Pass when:** exactly one is accepted, the recorded total matches, and there are no server errors.

**Investigate**
- Read `DailyLimitService`. How long can pass between reading the total and saving the new one?
- Compare the recorded `usedPaise` with what was really accepted. Why is it so low?

<details><summary>Hint 1</summary>There are two separate problems: too many payments pass the check, and some additions disappear.</details>
<details><summary>Hint 2</summary>There are at least three correct fixes: lock the row first, detect that it changed and retry, or check and add in one statement.</details>
<details><summary>Hint 3</summary>If you lock a row, what happens for a user who has no row yet today?</details>

**Try more than one fix.** Write down the response times for each. This is your optimistic vs pessimistic comparison.

**Interview questions**
- Which approach is best when one account sends 1,000 payments per second? Which is worst?
- You could do this with a Redis Lua script. What happens if Redis accepts and the database then fails?
- When should a failed payment give its amount back?
