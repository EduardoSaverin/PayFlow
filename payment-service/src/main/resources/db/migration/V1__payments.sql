CREATE TABLE payment (
    id                UUID PRIMARY KEY,
    merchant_id       TEXT        NOT NULL,
    user_id           TEXT        NOT NULL,
    idempotency_key   TEXT        NOT NULL,
    amount_paise      BIGINT      NOT NULL CHECK (amount_paise > 0),
    method            TEXT        NOT NULL,
    status            TEXT        NOT NULL,
    gateway_reference TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX payment_merchant_key_idx ON payment (merchant_id, idempotency_key);

CREATE TABLE daily_usage (
    merchant_id TEXT   NOT NULL,
    user_id     TEXT   NOT NULL,
    day         DATE   NOT NULL,
    used_paise  BIGINT NOT NULL,
    PRIMARY KEY (merchant_id, user_id, day)
);
