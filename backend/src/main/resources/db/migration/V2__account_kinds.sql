-- Accounts are PERSONAL (trades typed by hand) or DEMO (virtual money, traded on the live chart),
-- in dollars (USD) or US cents (USC).
ALTER TABLE accounts DROP CONSTRAINT accounts_type_check;
ALTER TABLE accounts DROP CONSTRAINT accounts_currency_check;

-- Both V1 types were typed by hand.
UPDATE accounts SET type = 'PERSONAL';

ALTER TABLE accounts ALTER COLUMN type SET DEFAULT 'PERSONAL';
ALTER TABLE accounts ADD COLUMN leverage INTEGER;
ALTER TABLE accounts ADD CONSTRAINT accounts_type_check CHECK (type IN ('PERSONAL', 'DEMO'));
ALTER TABLE accounts ADD CONSTRAINT accounts_currency_check CHECK (currency IN ('USD', 'USC'));
ALTER TABLE accounts ADD CONSTRAINT accounts_leverage_check
    CHECK ((type = 'PERSONAL' AND leverage IS NULL)
        OR (type = 'DEMO' AND leverage IS NOT NULL AND leverage BETWEEN 100 AND 2000));

CREATE UNIQUE INDEX ux_accounts_active_demo ON accounts (user_id, currency)
    WHERE type = 'DEMO' AND archived_at IS NULL;
