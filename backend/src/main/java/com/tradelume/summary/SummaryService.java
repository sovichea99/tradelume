package com.tradelume.summary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SummaryService {

	private final JdbcClient jdbc;

	private final Clock clock;

	SummaryService(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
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
