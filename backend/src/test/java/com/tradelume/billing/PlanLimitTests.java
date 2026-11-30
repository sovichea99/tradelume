package com.tradelume.billing;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlanLimitTests extends ApiTest {

	private static final int FREE_TRADES = 50;

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		this.account = account("PERSONAL", "USD").expect(201).json("$.id");
	}

	@Test
	void usageStartsEmpty() {
		var usage = get(newUser(), "/me/usage").expect(200);
		assertThat(usage.<String>json("$.plan")).isEqualTo("FREE");
		assertThat(usage.<Integer>json("$.tradesThisMonth.used")).isZero();
		assertThat(usage.<Integer>json("$.tradesThisMonth.limit")).isEqualTo(FREE_TRADES);
		assertThat(usage.<Integer>json("$.personalAccounts.used")).isZero();
		assertThat(usage.<Integer>json("$.personalAccounts.limit")).isEqualTo(3);
	}

	@Test
	void freePlanStopsAtItsTrades() {
		insertTrades(FREE_TRADES - 1, this.account, Instant.now());
		String last = trade().expect(201).json("$.id");

		var refused = trade();
		refused.expectProblem(403, "PLAN_LIMIT_REACHED");
		assertThat(refused.<String>json("$.detail")).isEqualTo("The Free plan allows 50 trades per month.");
		assertThat(used()).isEqualTo(FREE_TRADES);

		// Editing is always allowed, and deleting frees nothing
		put(this.user, "/trades/" + last, tradeJson("\"version\":0")).expect(200);
		delete(this.user, "/trades/" + last).expect(204);
		trade().expectProblem(403, "PLAN_LIMIT_REACHED");
		assertThat(used()).isEqualTo(FREE_TRADES);
	}

	@Test
	void archivingAnAccountFreesNoTrades() {
		insertTrades(FREE_TRADES, this.account, Instant.now());
		delete(this.user, "/accounts/" + this.account).expect(204);
		this.account = account("PERSONAL", "USD").expect(201).json("$.id");
		trade().expectProblem(403, "PLAN_LIMIT_REACHED");
	}

	@Test
	void theLimitAppliesToAllAccountsTogetherButNotToOtherUsers() {
		insertTrades(FREE_TRADES, account("PERSONAL", "USC").expect(201).json("$.id"), Instant.now());
		trade().expectProblem(403, "PLAN_LIMIT_REACHED");

		createUser();
		trade().expect(201);
		assertThat(used()).isOne();
	}

	@Test
	void proPlanHasNoTradeLimit() {
		upgrade();
		insertTrades(FREE_TRADES, this.account, Instant.now());
		trade().expect(201);
		var usage = get(this.user, "/me/usage");
		assertThat(usage.<String>json("$.plan")).isEqualTo("PRO");
		assertThat(usage.<Integer>json("$.tradesThisMonth.used")).isEqualTo(FREE_TRADES + 1);
		assertThat(usage.<Object>json("$.tradesThisMonth.limit")).isNull();
	}

	@Test
	void demoTradesDoNotCount() {
		insertTrades(FREE_TRADES, account("DEMO", "USD").expect(201).json("$.id"), Instant.now());
		assertThat(used()).isZero();
		trade().expect(201);
	}

	@Test
	void theMonthStartsInTheTimezoneOfTheUser() {
		ZoneId zone = ZoneId.of("Pacific/Kiritimati");
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"" + zone + "\",\"dayCutoff\":\"17:00\"}").expect(200);
		Instant start = YearMonth.now(zone).atDay(1).atStartOfDay(zone).toInstant();

		insertTrades(FREE_TRADES, this.account, start.minusMillis(1));
		assertThat(used()).isZero();
		insertTrades(1, this.account, start);
		assertThat(used()).isOne();
		trade().expect(201);
	}

	@Test
	void oldTradesThatAreAddedNowCount() {
		trade().expect(201);
		assertThat(used()).isOne();
	}

	@Test
	void invalidTradesAreReportedBeforeTheLimit() {
		insertTrades(FREE_TRADES, this.account, Instant.now());
		post(this.user, "/trades", tradeJson("\"lot\":\"0\"")).expectInvalid("lot");
	}

	@RepeatedTest(5)
	void concurrentTradesCannotPassTheLimit() throws Exception {
		insertTrades(FREE_TRADES - 1, this.account, Instant.now());
		assertThat(concurrently(() -> trade().status())).containsExactlyInAnyOrder(201, 403, 403, 403);
		assertThat(used()).isEqualTo(FREE_TRADES);
	}

	@Test
	void freePlanHasThreePersonalAccounts() {
		account("PERSONAL", "USC").expect(201);
		account("PERSONAL", "USD").expect(201);
		var refused = account("PERSONAL", "USD");
		refused.expectProblem(403, "PLAN_LIMIT_REACHED");
		assertThat(refused.<String>json("$.detail")).isEqualTo("The Free plan allows 3 personal accounts.");

		account("DEMO", "USD").expect(201);
		assertThat(get(this.user, "/me/usage").<Integer>json("$.personalAccounts.used")).isEqualTo(3);

		delete(this.user, "/accounts/" + this.account).expect(204);
		account("PERSONAL", "USD").expect(201);
	}

	@Test
	void proPlanHasTwentyPersonalAccounts() {
		upgrade();
		for (int i = 1; i < 20; i++) {
			account("PERSONAL", "USD").expect(201);
		}
		account("PERSONAL", "USD").expectProblem(403, "PLAN_LIMIT_REACHED");
	}

	@RepeatedTest(5)
	void concurrentAccountsCannotPassTheLimit() throws Exception {
		account("PERSONAL", "USD").expect(201);
		assertThat(concurrently(() -> account("PERSONAL", "USD").status())).containsExactlyInAnyOrder(201, 403, 403,
				403);
	}

	@Test
	void usageNeedsAuthentication() {
		get(null, "/me/usage").expectProblem(401, "UNAUTHORIZED");
	}

	private List<Integer> concurrently(Callable<Integer> request) throws Exception {
		CyclicBarrier barrier = new CyclicBarrier(4);
		try (var executor = Executors.newFixedThreadPool(4)) {
			var results = IntStream.range(0, 4).mapToObj((i) -> executor.submit(() -> {
				barrier.await();
				return request.call();
			})).toList();
			List<Integer> statuses = new java.util.ArrayList<>();
			for (var result : results) {
				statuses.add(result.get());
			}
			return statuses;
		}
	}

	private int used() {
		return get(this.user, "/me/usage").expect(200).json("$.tradesThisMonth.used");
	}

	private void upgrade() {
		this.jdbc.sql("UPDATE users SET plan = 'PRO' WHERE id = ?").param(this.user).update();
	}

	private Response trade() {
		return post(this.user, "/trades", tradeJson("\"fees\":\"0\""));
	}

	private String tradeJson(String extra) {
		return """
				{ "accountId": "%s", "side": "BUY", "lot": "0.10", "entryPrice": "2650",
				  "openedAt": "2020-01-05T08:00:00Z", %s }""".formatted(this.account, extra);
	}

	private Response account(String type, String currency) {
		return post(this.user, "/accounts",
				"{\"type\":\"%s\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\",\"leverage\":%s}"
					.formatted(type, currency, type.equals("DEMO") ? "100" : "null"));
	}

	private void insertTrades(int count, String accountId, Instant createdAt) {
		this.jdbc.sql("""
				INSERT INTO trades (user_id, account_id, side, lot, entry_price, opened_at, created_at)
				SELECT ?, ?, 'BUY', 0.10, 2650, '2020-01-05T08:00:00Z', ? FROM generate_series(1, ?)
				""")
			.params(this.user, UUID.fromString(accountId), OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC), count)
			.update();
	}

}
