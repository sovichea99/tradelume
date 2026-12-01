package com.tradelume.summary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tradelume.common.Decimals;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SummaryService {

	private static final int BATCH = 500;

	private final JdbcClient jdbc;

	private final JdbcOperations batch;

	private final Clock clock;

	SummaryService(JdbcClient jdbc, JdbcOperations batch, Clock clock) {
		this.jdbc = jdbc;
		this.batch = batch;
		this.clock = clock;
	}

	/** The days of a month that have closed trades, in order. The caller has checked whose account it is. */
	@Transactional(readOnly = true)
	public List<DaySummary> days(UUID userId, UUID accountId, YearMonth month) {
		return this.jdbc.sql("""
				SELECT date, pnl, trade_count, wins, losses FROM daily_summaries
				WHERE user_id = ? AND account_id = ? AND date BETWEEN ? AND ? ORDER BY date
				""")
			.params(userId, accountId, month.atDay(1), month.atEndOfMonth())
			.query((row, index) -> new DaySummary(row.getObject("date", LocalDate.class),
					Decimals.trim(row.getBigDecimal("pnl")), row.getLong("trade_count"), row.getLong("wins"),
					row.getLong("losses")))
			.list();
	}

	/** The P/L of a day, for every account of the user that has closed trades on it. */
	@Transactional(readOnly = true)
	public Map<UUID, BigDecimal> pnlByAccount(UUID userId, LocalDate date) {
		Map<UUID, BigDecimal> result = new HashMap<>();
		this.jdbc.sql("SELECT account_id, pnl FROM daily_summaries WHERE user_id = ? AND date = ?")
			.params(userId, date)
			.query((row) -> {
				result.put(row.getObject("account_id", UUID.class), row.getBigDecimal("pnl"));
			});
		return result;
	}

	/** Replaces all totals of a user. The caller holds the locks of all their accounts. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void replaceAll(UUID userId, List<AccountDay> days) {
		this.jdbc.sql("DELETE FROM daily_summaries WHERE user_id = ?").param(userId).update();
		OffsetDateTime now = OffsetDateTime.ofInstant(this.clock.instant(), ZoneOffset.UTC);
		this.batch.batchUpdate("""
				INSERT INTO daily_summaries (user_id, account_id, date, pnl, trade_count, wins, losses, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""", days, BATCH, (statement, day) -> {
			statement.setObject(1, userId);
			statement.setObject(2, day.accountId());
			statement.setObject(3, day.date());
			statement.setBigDecimal(4, day.pnl());
			statement.setLong(5, day.tradeCount());
			statement.setLong(6, day.wins());
			statement.setLong(7, day.losses());
			statement.setObject(8, now);
		});
	}

	/** Replaces the totals of a day. The caller holds the lock of the account. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void store(UUID userId, UUID accountId, LocalDate date, DayTotals totals) {
		if (totals.tradeCount() == 0) {
			this.jdbc.sql("DELETE FROM daily_summaries WHERE user_id = ? AND account_id = ? AND date = ?")
				.params(userId, accountId, date)
				.update();
			return;
		}
		this.jdbc.sql("""
				INSERT INTO daily_summaries (user_id, account_id, date, pnl, trade_count, wins, losses, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (user_id, account_id, date) DO UPDATE SET pnl = EXCLUDED.pnl,
					trade_count = EXCLUDED.trade_count, wins = EXCLUDED.wins, losses = EXCLUDED.losses,
					updated_at = EXCLUDED.updated_at
				""")
			.params(userId, accountId, date, totals.pnl(), totals.tradeCount(), totals.wins(), totals.losses(),
					OffsetDateTime.ofInstant(this.clock.instant(), ZoneOffset.UTC))
			.update();
	}

}
