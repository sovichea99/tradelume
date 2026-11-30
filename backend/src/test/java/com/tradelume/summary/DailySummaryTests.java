package com.tradelume.summary;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
class DailySummaryTests extends ApiTest {

	private static final String DAY = "2026-01-05";

	private static final String NEXT_DAY = "2026-01-06";

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		// Unlimited trades
		this.jdbc.sql("UPDATE users SET plan = 'PRO' WHERE id = ?").param(this.user).update();
		this.account = account("USD");
	}

	@Test
	void addsUpTheClosedTradesOfADay() {
		create(closed(DAY, "2655.50", "0.70"));
		create(closed(DAY, "2648.00", "0"));
		create(closed(DAY, "2650.00", "0"));
		create(closed(NEXT_DAY, "2651.00", "0"));
		create("\"openedAt\":\"" + DAY + "T08:00:00Z\"");

		// date, pnl, trades, wins, losses
		assertThat(summaries()).containsExactly(DAY + " 34.30000 3 1 1", NEXT_DAY + " 10.00000 1 1 0");
	}

	@Test
	void followsEveryChangeOfATrade() {
		String id = create("\"openedAt\":\"" + DAY + "T08:00:00Z\"");
		assertThat(summaries()).isEmpty();

		update(id, 0, closed(DAY, "2655.00", "0"));
		assertThat(summaries()).containsExactly(DAY + " 50.00000 1 1 0");

		update(id, 1, closed(DAY, "2645.00", "0"));
		assertThat(summaries()).containsExactly(DAY + " -50.00000 1 0 1");

		update(id, 2, closed(NEXT_DAY, "2645.00", "0"));
		assertThat(summaries()).containsExactly(NEXT_DAY + " -50.00000 1 0 1");

		update(id, 3, "\"openedAt\":\"" + DAY + "T08:00:00Z\"");
		assertThat(summaries()).isEmpty();

		update(id, 4, closed(DAY, "2655.00", "0"));
		delete(this.user, "/trades/" + id).expect(204);
		assertThat(summaries()).isEmpty();
	}

	@Test
	void deletingOneTradeKeepsTheOthers() {
		create(closed(DAY, "2655.00", "0"));
		String id = create(closed(DAY, "2652.00", "0"));
		delete(this.user, "/trades/" + id).expect(204);
		assertThat(summaries()).containsExactly(DAY + " 50.00000 1 1 0");
	}

	@Test
	void usesTheTradingDateOfTheUser() {
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"Asia/Phnom_Penh\",\"dayCutoff\":\"16:00\"}").expect(200);
		// 09:00Z is 16:00 in Phnom Penh
		create(closed(DAY, "2655.00", "0"));
		assertThat(summaries()).containsExactly(NEXT_DAY + " 50.00000 1 1 0");
	}

	@Test
	void accountsAndUsersAreSeparate() {
		create(closed(DAY, "2655.00", "0"));
		String first = this.account;
		this.account = account("USC");
		create(closed(DAY, "2651.00", "0"));
		assertThat(summaries()).containsExactly(DAY + " 10.00000 1 1 0");
		this.account = first;
		assertThat(summaries()).containsExactly(DAY + " 50.00000 1 1 0");

		UUID owner = this.user;
		createUser();
		create(closed(DAY, "2640.00", "0"));
		this.user = owner;
		this.account = first;
		assertThat(summaries()).containsExactly(DAY + " 50.00000 1 1 0");
	}

	@Test
	void aRefusedChangeLeavesTheTotalsAlone() {
		String id = create(closed(DAY, "2655.00", "0"));
		put(this.user, "/trades/" + id, trade("\"version\":9," + closed(DAY, "2600.00", "0"))).expect(409);
		post(this.user, "/trades", trade(closed(DAY, "-1", "0"))).expect(400);
		assertThat(summaries()).containsExactly(DAY + " 50.00000 1 1 0");
	}

	@Test
	void totalsAreExact() {
		for (int i = 0; i < 10; i++) {
			create(closed(DAY, "2650.00", "-0.00001"));
		}
		assertThat(summaries()).containsExactly(DAY + " 0.00010 10 10 0");
	}

	@RepeatedTest(3)
	void concurrentChangesNeverLoseATrade() throws Exception {
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			ids.add(create(closed(i % 2 == 0 ? DAY : NEXT_DAY, "2651.00", "0")));
		}
		int threads = 10;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		try (var executor = Executors.newFixedThreadPool(threads)) {
			List<Future<Integer>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				int number = i;
				results.add(executor.submit(() -> {
					Random random = new Random(number);
					barrier.await();
					int worst = 0;
					for (int j = 0; j < 8; j++) {
						String day = random.nextBoolean() ? DAY : NEXT_DAY;
						String exit = "26" + (40 + random.nextInt(20)) + ".00";
						String id = ids.get(random.nextInt(ids.size()));
						int status = switch (random.nextInt(4)) {
							case 0, 1 -> post(this.user, "/trades", trade(closed(day, exit, "0.10"))).status();
							case 2 -> put(this.user, "/trades/" + id,
									trade("\"version\":" + random.nextInt(3) + "," + closed(day, exit, "0")))
								.status();
							default -> (random.nextInt(4) == 0) ? delete(this.user, "/trades/" + id).status() : 200;
						};
						worst = Math.max(worst, status);
					}
					return worst;
				}));
			}
			for (var result : results) {
				assertThat(result.get()).isLessThan(500);
			}
		}
		assertThat(summaries()).isEqualTo(this.jdbc.sql("""
				SELECT trading_date || ' ' || sum(pnl) || ' ' || count(*) || ' ' || count(*) FILTER (WHERE pnl > 0)
					|| ' ' || count(*) FILTER (WHERE pnl < 0)
				FROM trades WHERE account_id = ? AND deleted_at IS NULL AND trading_date IS NOT NULL
				GROUP BY trading_date ORDER BY trading_date
				""").param(UUID.fromString(this.account)).query(String.class).list());
	}

	/** Every trade of one day is edited at the same moment, round after round, so the edits do collide. */
	@Test
	void editsOfDifferentTradesAtTheSameMomentAllCount() throws Exception {
		int threads = 8;
		List<String> ids = new ArrayList<>();
		for (int i = 0; i < threads; i++) {
			ids.add(create(closed(DAY, "2650.00", "0")));
		}
		CyclicBarrier barrier = new CyclicBarrier(threads);
		try (var executor = Executors.newFixedThreadPool(threads)) {
			for (int round = 0; round < 10; round++) {
				int version = round;
				String exit = "26" + (51 + round) + ".00";
				List<Future<Integer>> results = new ArrayList<>();
				for (String id : ids) {
					results.add(executor.submit(() -> {
						barrier.await();
						return put(this.user, "/trades/" + id, trade("\"version\":" + version + "," + closed(DAY, exit, "0")))
							.status();
					}));
				}
				for (var result : results) {
					assertThat(result.get()).isEqualTo(200);
				}
				// 0.10 lot: 10.00 for every dollar
				assertThat(summaries()).containsExactly("%s %d.00000 8 8 0".formatted(DAY, threads * 10 * (round + 1)));
			}
		}
	}

	@Test
	void theBackfillMatches() throws Exception {
		create(closed(DAY, "2655.50", "0.70"));
		create(closed(DAY, "2648.00", "0"));
		create("\"openedAt\":\"" + DAY + "T08:00:00Z\"");
		delete(this.user, "/trades/" + create(closed(NEXT_DAY, "2651.00", "0"))).expect(204);
		List<String> kept = summaries();
		this.jdbc.sql("DELETE FROM daily_summaries WHERE account_id = ?").param(UUID.fromString(this.account)).update();

		try (var file = getClass().getResourceAsStream("/db/migration/V4__backfill_daily_summaries.sql")) {
			this.jdbc.sql(new String(file.readAllBytes())).update();
		}
		assertThat(summaries()).isEqualTo(kept).containsExactly(DAY + " 34.30000 2 1 1");
	}

	private List<String> summaries() {
		return this.jdbc.sql("""
				SELECT date || ' ' || pnl || ' ' || trade_count || ' ' || wins || ' ' || losses
				FROM daily_summaries WHERE user_id = ? AND account_id = ? ORDER BY date
				""").params(this.user, UUID.fromString(this.account)).query(String.class).list();
	}

	private String create(String fields) {
		return post(this.user, "/trades", trade(fields)).expect(201).json("$.id");
	}

	private void update(String id, int version, String fields) {
		put(this.user, "/trades/" + id, trade("\"version\":" + version + "," + fields)).expect(200);
	}

	private static String closed(String day, String exit, String fees) {
		return "\"openedAt\":\"%s\",\"closedAt\":\"%sT09:00:00Z\",\"exitPrice\":\"%s\",\"fees\":\"%s\""
			.formatted("2026-01-01T08:00:00Z", day, exit, fees);
	}

	private String trade(String fields) {
		return "{\"accountId\":\"%s\",\"side\":\"BUY\",\"lot\":\"0.10\",\"entryPrice\":\"2650\",%s}"
			.formatted(this.account, fields);
	}

	private String account(String currency) {
		return post(this.user, "/accounts",
				"{\"type\":\"PERSONAL\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\"}".formatted(currency))
			.expect(201)
			.json("$.id");
	}

}
