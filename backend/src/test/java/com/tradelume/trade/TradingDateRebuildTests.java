package com.tradelume.trade;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
class TradingDateRebuildTests extends ApiTest {

	@Autowired
	private PlatformTransactionManager transactions;

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		this.jdbc.sql("UPDATE users SET plan = 'PRO' WHERE id = ?").param(this.user).update();
		this.account = account();
	}

	@Test
	void movesTradesAndTotals() {
		String early = close("2026-01-05T09:59:59Z");
		String late = close("2026-01-05T10:00:00Z");
		assertThat(summaries()).containsExactly("2026-01-05 20.00000 2");

		settings("Asia/Phnom_Penh", "17:00").expect(200);
		assertThat(date(early)).isEqualTo("2026-01-05");
		assertThat(date(late)).isEqualTo("2026-01-06");
		assertThat(summaries()).containsExactly("2026-01-05 10.00000 1", "2026-01-06 10.00000 1");

		settings("UTC", "00:00").expect(200);
		assertThat(date(late)).isEqualTo("2026-01-05");
		assertThat(summaries()).containsExactly("2026-01-05 20.00000 2");
	}

	@Test
	void followsDaylightSavingTime() {
		String winter = close("2026-03-06T21:30:00Z");
		String summer = close("2026-03-09T21:30:00Z");
		settings("America/New_York", "17:00").expect(200);
		assertThat(date(winter)).isEqualTo("2026-03-06");
		assertThat(date(summer)).isEqualTo("2026-03-10");
	}

	@Test
	void doesNotCountAsAnEdit() {
		String id = close("2026-01-05T20:00:00Z");
		Object updated = this.jdbc.sql("SELECT updated_at FROM trades WHERE id = ?").param(UUID.fromString(id)).query(OffsetDateTime.class).single();
		settings("Asia/Phnom_Penh", "00:00").expect(200);
		var trade = get(this.user, "/trades/" + id);
		assertThat(trade.<Integer>json("$.version")).isZero();
		assertThat(trade.<String>json("$.pnl")).isEqualTo("10.00");
		assertThat(this.jdbc.sql("SELECT updated_at FROM trades WHERE id = ?").param(UUID.fromString(id)).query(OffsetDateTime.class).single()).isEqualTo(updated);
		put(this.user, "/trades/" + id, "{\"version\":0," + fields("2026-01-05T20:00:00Z")).expect(200);
		assertThat(date(id)).isEqualTo("2026-01-06");
	}

	@Test
	void includesArchivedAccountsButNotOpenOrDeletedTrades() {
		String archived = close("2026-01-05T20:00:00Z");
		delete(this.user, "/accounts/" + this.account).expect(204);
		this.account = account();
		String deleted = close("2026-01-05T20:00:00Z");
		delete(this.user, "/trades/" + deleted).expect(204);
		String open = post(this.user, "/trades", "{\"accountId\":\"" + this.account
				+ "\",\"side\":\"BUY\",\"lot\":\"0.10\",\"entryPrice\":\"2650\",\"openedAt\":\"2026-01-05T08:00:00Z\"}")
			.json("$.id");

		settings("Asia/Phnom_Penh", "00:00").expect(200);

		assertThat(date(archived)).isEqualTo("2026-01-06");
		assertThat(date(open)).isNull();
		assertThat(summaries()).containsExactly("2026-01-06 10.00000 1");
	}

	@Test
	void keepsAccountsAndUsersApart() {
		close("2026-01-05T20:00:00Z");
		this.account = account();
		close("2026-01-05T20:00:00Z");
		UUID first = this.user;
		createUser();
		String other = close("2026-01-05T20:00:00Z");
		UUID second = this.user;

		this.user = first;
		settings("Asia/Phnom_Penh", "00:00").expect(200);
		assertThat(summaries()).containsExactly("2026-01-06 10.00000 1", "2026-01-06 10.00000 1");

		this.user = second;
		assertThat(date(other)).isEqualTo("2026-01-05");
		assertThat(summaries()).containsExactly("2026-01-05 10.00000 1");
	}

	@Test
	void otherSettingsRebuildNothing() {
		close("2026-01-05T20:00:00Z");
		List<String> before = stamps();
		put(this.user, "/me", "{\"displayName\":\"New\",\"timezone\":\"UTC\",\"dayCutoff\":\"00:00\",\"maxTradesPerDay\":3}")
			.expect(200);
		assertThat(stamps()).isEqualTo(before);
	}

	@Test
	void aFailureChangesNothing() {
		String id = close("2026-01-05T20:00:00Z");
		// A total that cannot be stored makes the rebuild fail at its very end
		this.jdbc.sql("ALTER TABLE daily_summaries ADD CONSTRAINT test_failure CHECK (user_id <> '" + this.user
				+ "' OR date <> '2026-01-06') NOT VALID").update();
		try {
			assertThat(settings("Asia/Phnom_Penh", "00:00").status()).isGreaterThanOrEqualTo(400);
		}
		finally {
			this.jdbc.sql("ALTER TABLE daily_summaries DROP CONSTRAINT test_failure").update();
		}
		assertThat(get(this.user, "/me").<String>json("$.timezone")).isEqualTo("UTC");
		assertThat(date(id)).isEqualTo("2026-01-05");
		assertThat(summaries()).containsExactly("2026-01-05 10.00000 1");
	}

	@Test
	void manyTrades() {
		this.jdbc.sql("""
				INSERT INTO trades (user_id, account_id, side, lot, entry_price, exit_price, pnl, opened_at, closed_at, trading_date)
				SELECT ?, ?, 'BUY', 0.10, 2650, 2651, 10, t, t, (t AT TIME ZONE 'UTC')::date
				FROM (SELECT TIMESTAMPTZ '2024-01-01T00:30:00Z' + n * INTERVAL '53 minutes' AS t FROM generate_series(0, 19999) n) s
				""").params(this.user, UUID.fromString(this.account)).update();
		long started = System.nanoTime();
		settings("America/New_York", "17:00").expect(200);
		assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(20));
		assertConsistent();
		assertThat(this.jdbc.sql("SELECT sum(trade_count) FROM daily_summaries WHERE user_id = ?").param(this.user).query(Long.class).single()).isEqualTo(20_000);
	}

	@Test
	void waitsForAnEditThatIsStillRunning() throws Exception {
		String id = close("2026-01-05T09:00:00Z");
		try (var executor = Executors.newSingleThreadExecutor()) {
			// An edit that has locked the account and still works with the old setting
			Future<Integer> change = new TransactionTemplate(this.transactions).execute((status) -> {
				this.jdbc.sql("SELECT 1 FROM accounts WHERE id = ? FOR UPDATE").param(UUID.fromString(this.account)).query(Integer.class).single();
				Future<Integer> waiting = executor.submit(() -> settings("Asia/Phnom_Penh", "17:00").status());
				assertThatExceptionOfType(TimeoutException.class).isThrownBy(() -> waiting.get(700, TimeUnit.MILLISECONDS));
				this.jdbc.sql("UPDATE trades SET closed_at = '2026-01-05T20:00:00Z', trading_date = '2026-01-05' WHERE id = ?")
					.param(UUID.fromString(id))
					.update();
				return waiting;
			});
			assertThat(change.get()).isEqualTo(200);
		}
		assertThat(date(id)).isEqualTo("2026-01-06");
		assertConsistent();
	}

	@RepeatedTest(5)
	void changesAtTheSameMomentEndUpConsistent() throws Exception {
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			ids.add(close("2026-01-05T%02d:30:00Z".formatted(8 + 2 * i)));
		}
		String[] zones = { "Asia/Phnom_Penh", "America/New_York" };
		CyclicBarrier barrier = new CyclicBarrier(10);
		try (var executor = Executors.newFixedThreadPool(10)) {
			for (int round = 0; round < 6; round++) {
				int version = round;
				List<Future<Integer>> results = new ArrayList<>();
				for (String zone : zones) {
					results.add(executor.submit(() -> {
						barrier.await();
						return settings(zone, (version % 2 == 0) ? "17:00" : "09:00").status();
					}));
				}
				for (int i = 0; i < 6; i++) {
					String id = ids.get(i);
					String closed = "2026-01-05T%02d:45:00Z".formatted((8 + 2 * i + version) % 24);
					results.add(executor.submit(() -> {
						barrier.await();
						return put(this.user, "/trades/" + id, "{\"version\":" + version + "," + fields(closed)).status();
					}));
				}
				for (int i = 0; i < 2; i++) {
					results.add(executor.submit(() -> {
						barrier.await();
						return post(this.user, "/trades", "{\"accountId\":\"" + this.account + "\"," + fields("2026-01-05T18:00:00Z"))
							.status();
					}));
				}
				for (var result : results) {
					assertThat(result.get()).isIn(200, 201);
				}
				assertConsistent();
			}
		}
	}

	/** Every date matches the setting that won, and every total matches the trades. */
	private void assertConsistent() {
		var me = get(this.user, "/me");
		ZoneId zone = ZoneId.of(me.json("$.timezone"));
		LocalTime cutoff = LocalTime.parse(me.json("$.dayCutoff"));
		this.jdbc.sql("SELECT closed_at, trading_date FROM trades WHERE user_id = ? AND closed_at IS NOT NULL AND deleted_at IS NULL")
			.param(this.user)
			.query((row) -> {
				assertThat(row.getObject(2, LocalDate.class)).isEqualTo(TradingDateCalculator
					.tradingDate(row.getObject(1, OffsetDateTime.class).toInstant(), zone, cutoff));
			});
		assertThat(summaries()).isEqualTo(this.jdbc.sql("""
				SELECT trading_date || ' ' || sum(pnl) || ' ' || count(*) FROM trades
				WHERE user_id = ? AND trading_date IS NOT NULL AND deleted_at IS NULL
				GROUP BY account_id, trading_date ORDER BY trading_date, account_id
				""").param(this.user).query(String.class).list());
	}

	private List<String> summaries() {
		return this.jdbc.sql("SELECT date || ' ' || pnl || ' ' || trade_count FROM daily_summaries WHERE user_id = ? ORDER BY date, account_id")
			.param(this.user)
			.query(String.class)
			.list();
	}

	private List<String> stamps() {
		return this.jdbc.sql("SELECT id || ' ' || updated_at FROM daily_summaries WHERE user_id = ?").param(this.user).query(String.class).list();
	}

	private String date(String id) {
		return get(this.user, "/trades/" + id).json("$.tradingDate");
	}

	private Response settings(String timezone, String cutoff) {
		return put(this.user, "/me",
				"{\"displayName\":\"A\",\"timezone\":\"%s\",\"dayCutoff\":\"%s\"}".formatted(timezone, cutoff));
	}

	private String close(String closedAt) {
		return post(this.user, "/trades", "{\"accountId\":\"" + this.account + "\"," + fields(closedAt)).expect(201).json("$.id");
	}

	private static String fields(String closedAt) {
		return """
				"side":"BUY","lot":"0.10","entryPrice":"2650","exitPrice":"2651",
				"openedAt":"2026-01-01T00:00:00Z","closedAt":"%s"}""".formatted(closedAt);
	}

	private String account() {
		return post(this.user, "/accounts", "{\"type\":\"PERSONAL\",\"currency\":\"USD\",\"name\":\"A\",\"startBalance\":\"1000\"}")
			.expect(201)
			.json("$.id");
	}

}
