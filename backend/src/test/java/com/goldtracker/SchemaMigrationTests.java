package com.goldtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SchemaMigrationTests extends IntegrationTest {

	@Autowired
	private JdbcClient jdbc;

	@Test
	void appliesV1AndCreatesEveryTable() {
		assertThat(jdbc.sql("SELECT success FROM flyway_schema_history WHERE version = '1'")
			.query(Boolean.class)
			.single()).isTrue();
		assertThat(jdbc.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'")
			.query(String.class)
			.list()).contains("users", "refresh_tokens", "accounts", "trades", "tags", "trade_tags",
					"daily_summaries");
	}

	@Test
	void rejectsEmailThatDiffersOnlyByCase() {
		insertUser("Trader@Example.com");

		assertThatThrownBy(() -> insertUser("trader@example.com")).isInstanceOf(DuplicateKeyException.class)
			.hasMessageContaining("ux_users_email");
	}

	@Test
	void acceptsOpenAndFullyClosedTrades() {
		UUID user = insertUser("owner@example.com");
		UUID account = insertAccount(user);

		insertOpenTrade(user, account);
		insertTrade(user, account, "2655.50", "'2026-01-05T11:00:00Z'", "54.30", "'2026-01-05'");

		assertThat(jdbc.sql("SELECT count(*) FROM trades WHERE user_id = ?").param(user).query(Long.class).single())
			.isEqualTo(2);
	}

	@Test
	void rejectsTradeOnAnotherUsersAccount() {
		UUID owner = insertUser("owner@example.com");
		UUID other = insertUser("other@example.com");
		UUID ownersAccount = insertAccount(owner);

		assertThatThrownBy(() -> insertOpenTrade(other, ownersAccount))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("foreign key constraint");
	}

	@Test
	void rejectsTagOnAnotherUsersTrade() {
		UUID owner = insertUser("owner@example.com");
		UUID other = insertUser("other@example.com");
		UUID trade = insertOpenTrade(owner, insertAccount(owner));
		UUID tag = jdbc.sql("INSERT INTO tags (user_id, type, name) VALUES (?, 'SETUP', 'Breakout') RETURNING id")
			.param(other)
			.query(UUID.class)
			.single();

		assertThatThrownBy(() -> jdbc.sql("INSERT INTO trade_tags (trade_id, tag_id, user_id) VALUES (?, ?, ?)")
			.params(trade, tag, other)
			.update()).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("foreign key constraint");
	}

	@Test
	void rejectsSummaryOnAnotherUsersAccount() {
		UUID owner = insertUser("owner@example.com");
		UUID other = insertUser("other@example.com");
		UUID ownersAccount = insertAccount(owner);

		assertThatThrownBy(
				() -> jdbc.sql("INSERT INTO daily_summaries (user_id, account_id, date) VALUES (?, ?, '2026-01-05')")
					.params(other, ownersAccount)
					.update())
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("foreign key constraint");
	}

	@Test
	void rejectsHalfClosedTrade() {
		UUID user = insertUser("owner@example.com");
		UUID account = insertAccount(user);

		assertThatThrownBy(() -> insertTrade(user, account, "2655.50", "NULL", "NULL", "NULL"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("check constraint");
	}

	@Test
	void rejectsTradeClosedBeforeItOpened() {
		UUID user = insertUser("owner@example.com");
		UUID account = insertAccount(user);

		assertThatThrownBy(
				() -> insertTrade(user, account, "2655.50", "'2026-01-05T09:00:00Z'", "54.30", "'2026-01-05'"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("check constraint");
	}

	private UUID insertUser(String email) {
		return jdbc.sql("INSERT INTO users (email, password_hash, display_name) VALUES (?, 'x', 'Test') RETURNING id")
			.param(email)
			.query(UUID.class)
			.single();
	}

	private UUID insertAccount(UUID userId) {
		return jdbc.sql("INSERT INTO accounts (user_id, name, start_balance) VALUES (?, 'Main', 10000) RETURNING id")
			.param(userId)
			.query(UUID.class)
			.single();
	}

	private UUID insertOpenTrade(UUID userId, UUID accountId) {
		return insertTrade(userId, accountId, "NULL", "NULL", "NULL", "NULL");
	}

	/** The last four arguments are SQL literals; the trade opens at 2026-01-05T10:00Z. */
	private UUID insertTrade(UUID userId, UUID accountId, String exitPrice, String closedAt, String pnl,
			String tradingDate) {
		return jdbc.sql("""
				INSERT INTO trades (user_id, account_id, side, lot, entry_price, opened_at,
				                    exit_price, closed_at, pnl, trading_date)
				VALUES (?, ?, 'BUY', 0.10, 2650.00, '2026-01-05T10:00:00Z', %s, %s, %s, %s)
				RETURNING id
				""".formatted(exitPrice, closedAt, pnl, tradingDate)).params(userId, accountId).query(UUID.class).single();
	}

}
