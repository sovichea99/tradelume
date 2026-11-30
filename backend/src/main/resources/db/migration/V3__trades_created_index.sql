-- Counts the trades a user added this month, including deleted ones.
CREATE INDEX ix_trades_user_created ON trades (user_id, created_at);
