-- Trades closed before daily summaries were kept.
INSERT INTO daily_summaries (user_id, account_id, date, pnl, trade_count, wins, losses)
SELECT user_id, account_id, trading_date, sum(pnl), count(*), count(*) FILTER (WHERE pnl > 0), count(*) FILTER (WHERE pnl < 0)
FROM trades
WHERE trading_date IS NOT NULL AND deleted_at IS NULL
GROUP BY user_id, account_id, trading_date
ON CONFLICT (user_id, account_id, date) DO NOTHING;
