# PayFlow

A payments platform for learning. It works in normal use, but it has real weaknesses.
Each lab makes one of them show up under load. Your job is to find the cause and fix it.

## Start

```bash
./payflow up
```

| What | Address |
|---|---|
| API | http://localhost:18000 |
| Grafana (no login) | http://localhost:18030 |
| Prometheus | http://localhost:18091 |
| Postgres | `localhost:18432`, user and password `payflow`, databases `payments` and `auth` |
| payment-service 1 and 2, directly | 18102 and 18103 |
| auth-service, gateway-simulator | 18101 and 18104 |

Ports are open only on your own machine. To reach them from another computer, copy the settings file,
set `BIND=0.0.0.0` in it, and run `./payflow up` again. Then use that machine's IP instead of `localhost`.

```bash
cp .env.example .env
```

Only do this on a network you trust: Grafana has no login and the database password is simple.

## How a payment travels

![PayFlow architecture: a client reaches Nginx, which routes to auth-service and two copies of payment-service. Those use Postgres and the gateway-simulator, and send data to the monitoring tools.](docs/images/architecture.svg)

auth-service gives out tokens. payment-service checks them itself, without calling auth-service for each payment.

## Working on a lab

1. Run it and watch it fail: `./payflow lab 01`
2. Read the guide in `docs/labs/`. Write down your guess before opening a hint.
3. Look for evidence in Grafana, the logs and the database (`./payflow sql`).
4. Change the code in `payment-service`, then apply it: `./payflow rebuild`
5. Run the lab again until it says PASS. Then run the others, because fixes can break each other.
6. Copy `docs/decisions/TEMPLATE.md` and write down what you chose and why.

| Lab | What the customer sees |
|---|---|
| 00 baseline | Nothing wrong. This one passes, and must keep passing |
| [01 double tap](docs/labs/01-double-tap.md) | One order, several payments |
| [02 daily limit](docs/labs/02-daily-limit.md) | People spend far more than their limit |
| [03 slow bank](docs/labs/03-slow-bank.md) | A slow bank breaks pages that never use the bank |
| [04 lost reply](docs/labs/04-lost-reply.md) | "Payment failed", but the money is gone, sometimes more than once |

Rules: change only `payment-service`. The gateway-simulator is an outside company, so you can read its
contract at the top of `GatewayController.java` but not change it. Do not make a lab pass by editing `load/`.

Database changes go in a new file such as `payment-service/src/main/resources/db/migration/V2__something.sql`.
Never edit a migration that has already run. `./payflow clean` deletes all payments if old test data gets in the way.

## Coming next

Phase 2: Kafka, outbox, ledger, notifications. Phase 3: sharding and reports. Phase 4: gateway choice and risk.
Phase 5: refunds and settlement. Phase 6: locking compared under load. Phase 7: high TPS.

## License

[MIT](LICENSE). This project is for learning. It has deliberate weaknesses, so don't use it to handle real money.
