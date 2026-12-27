CREATE TABLE merchant (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL,
    secret_hash TEXT NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE
);

-- Local demo merchant only. The matching secret is in load/lib.js.
INSERT INTO merchant (id, name, secret_hash)
VALUES ('demo-merchant', 'Demo Merchant', encode(sha256('local-demo-secret'::bytea), 'hex'));
