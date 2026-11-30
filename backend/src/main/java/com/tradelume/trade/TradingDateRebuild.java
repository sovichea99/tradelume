package com.tradelume.trade;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.AccountService;
import com.tradelume.summary.SummaryService;
import com.tradelume.user.TradingDayChanged;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves all closed trades of a user to their new trading date. Does not change the version of a trade,
 * because nothing the user typed changes.
 */
@Component
class TradingDateRebuild {

	private static final int BATCH = 500;

	private final AccountService accounts;

	private final TradeRepository trades;

	private final SummaryService summaries;

	private final JdbcClient jdbc;

	private final JdbcOperations batch;

	TradingDateRebuild(AccountService accounts, TradeRepository trades, SummaryService summaries, JdbcClient jdbc,
			JdbcOperations batch) {
		this.accounts = accounts;
		this.trades = trades;
		this.summaries = summaries;
		this.jdbc = jdbc;
		this.batch = batch;
	}

	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	void on(TradingDayChanged event) {
		// Whoever changes a trade at this moment either finished before, or continues with the new setting.
		this.accounts.lockAll(event.userId());
		List<Move> moves = new ArrayList<>();
		this.jdbc.sql("""
				SELECT id, closed_at, trading_date FROM trades
				WHERE user_id = ? AND closed_at IS NOT NULL AND deleted_at IS NULL
				""").param(event.userId()).query((row) -> {
			Instant closedAt = row.getObject("closed_at", OffsetDateTime.class).toInstant();
			LocalDate date = TradingDateCalculator.tradingDate(closedAt, event.timezone(), event.cutoff());
			if (!date.equals(row.getObject("trading_date", LocalDate.class))) {
				moves.add(new Move(row.getObject("id", UUID.class), date));
			}
		});
		if (moves.isEmpty()) {
			return;
		}
		this.batch.batchUpdate("UPDATE trades SET trading_date = ? WHERE id = ?", moves, BATCH, (statement, move) -> {
			statement.setObject(1, move.date());
			statement.setObject(2, move.id());
		});
		this.summaries.replaceAll(event.userId(), this.trades.totals(event.userId()));
	}

	private record Move(UUID id, LocalDate date) {
	}

}
