# Database (PostgreSQL)

## Rules
- Every user-owned table has `user_id`. Composite foreign keys stop a row from pointing at another user's data.
- Prices and money: `NUMERIC(18,5)`. Lot: `NUMERIC(10,4)`. Timestamps: `timestamptz` (UTC).
- Trades are soft-deleted (`deleted_at`); accounts are archived (`archived_at`).
- Flyway only. Migrations live in `backend/src/main/resources/db/migration`.

## Relations
```
users 1─* accounts 1─* trades *─* tags (through trade_tags)
users 1─* refresh_tokens
accounts 1─* daily_summaries
```

## V1__init.sql
```sql
CREATE TABLE users (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email              VARCHAR(255) NOT NULL,
    password_hash      VARCHAR(255) NOT NULL,
    display_name       VARCHAR(100) NOT NULL,
    role               VARCHAR(20)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    plan               VARCHAR(20)  NOT NULL DEFAULT 'FREE' CHECK (plan IN ('FREE', 'PRO')),
    timezone           VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    day_cutoff         TIME         NOT NULL DEFAULT '00:00',
    daily_loss_limit   NUMERIC(18,5) CHECK (daily_loss_limit > 0),
    max_trades_per_day INTEGER       CHECK (max_trades_per_day > 0),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

CREATE TABLE refresh_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id  UUID NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);

CREATE TABLE accounts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name          VARCHAR(100) NOT NULL,
    broker        VARCHAR(100),
    type          VARCHAR(10)  NOT NULL DEFAULT 'LIVE' CHECK (type IN ('LIVE', 'DEMO')),
    currency      CHAR(3)      NOT NULL DEFAULT 'USD' CHECK (currency = 'USD'),
    start_balance NUMERIC(18,5) NOT NULL CHECK (start_balance >= 0),
    archived_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, user_id)
);
CREATE INDEX ix_accounts_user ON accounts (user_id);

CREATE TABLE trades (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL,
    account_id     UUID NOT NULL,
    symbol         VARCHAR(20) NOT NULL DEFAULT 'XAUUSD',
    side           VARCHAR(4)  NOT NULL CHECK (side IN ('BUY', 'SELL')),
    lot            NUMERIC(10,4) NOT NULL CHECK (lot > 0),
    entry_price    NUMERIC(18,5) NOT NULL CHECK (entry_price > 0),
    exit_price     NUMERIC(18,5) CHECK (exit_price > 0),
    stop_loss      NUMERIC(18,5) CHECK (stop_loss > 0),
    take_profit    NUMERIC(18,5) CHECK (take_profit > 0),
    fees           NUMERIC(18,5) NOT NULL DEFAULT 0,
    pnl            NUMERIC(18,5),
    opened_at      TIMESTAMPTZ NOT NULL,
    closed_at      TIMESTAMPTZ,
    trading_date   DATE,
    notes          TEXT,
    emotion        VARCHAR(100),
    rating         SMALLINT CHECK (rating BETWEEN 1 AND 5),
    screenshot_key VARCHAR(255),
    version        BIGINT NOT NULL DEFAULT 0,
    deleted_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, user_id),
    FOREIGN KEY (account_id, user_id) REFERENCES accounts (id, user_id) ON DELETE CASCADE,
    -- a trade is either fully open or fully closed
    CHECK (num_nonnulls(exit_price, closed_at, pnl, trading_date) IN (0, 4)),
    CHECK (closed_at >= opened_at)
);
CREATE INDEX ix_trades_user_closed ON trades (user_id, closed_at) WHERE deleted_at IS NULL;
CREATE INDEX ix_trades_user_opened ON trades (user_id, opened_at) WHERE deleted_at IS NULL;
CREATE INDEX ix_trades_account_date ON trades (account_id, trading_date) WHERE deleted_at IS NULL;

CREATE TABLE tags (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(10) NOT NULL CHECK (type IN ('SETUP', 'MISTAKE')),
    name       VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, user_id)
);
CREATE UNIQUE INDEX ux_tags_user_type_name ON tags (user_id, type, lower(name));

CREATE TABLE trade_tags (
    trade_id UUID NOT NULL,
    tag_id   UUID NOT NULL,
    user_id  UUID NOT NULL,
    PRIMARY KEY (trade_id, tag_id),
    FOREIGN KEY (trade_id, user_id) REFERENCES trades (id, user_id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id, user_id) REFERENCES tags (id, user_id) ON DELETE CASCADE
);
CREATE INDEX ix_trade_tags_tag ON trade_tags (tag_id);

CREATE TABLE daily_summaries (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL,
    account_id  UUID NOT NULL,
    date        DATE NOT NULL,
    pnl         NUMERIC(18,5) NOT NULL DEFAULT 0,
    trade_count INTEGER NOT NULL DEFAULT 0,
    wins        INTEGER NOT NULL DEFAULT 0,
    losses      INTEGER NOT NULL DEFAULT 0,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, account_id, date),
    FOREIGN KEY (account_id, user_id) REFERENCES accounts (id, user_id) ON DELETE CASCADE
);
```

## V2__account_kinds.sql
- `accounts.type`: LIVE and DEMO (both typed by hand in V1) become PERSONAL; the types are now PERSONAL and DEMO
- `accounts.currency`: USD, or USC for US cents. Amounts of an account are always in its own currency
- `accounts.leverage`: 100-2000 for DEMO, null for PERSONAL
- `ux_accounts_active_demo`: one active DEMO account per user and currency
- Demo balance limits are rules of the application, not of the database

## V3__trades_created_index.sql
- `ix_trades_user_created`: counts the trades a user added this month, including deleted ones

## V4__backfill_daily_summaries.sql
- Fills `daily_summaries` for trades closed before task 4.1. A day without closed trades has no row

## Later migrations
- `alerts` (user_id, type, threshold, triggered_at, active)
- `subscriptions` (user_id, Stripe ids, status, period end)
- Import fields on trades: `external_id`, unique per account, so importing the same CSV twice creates no duplicates
