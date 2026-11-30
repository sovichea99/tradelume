package com.tradelume.trade;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class TradeTests extends ApiTest {

	private static final Map<String, String> CLOSED = Map.ofEntries(Map.entry("side", "\"BUY\""),
			Map.entry("lot", "\"0.10\""), Map.entry("entryPrice", "\"2650.00\""),
			Map.entry("exitPrice", "\"2655.50\""), Map.entry("stopLoss", "\"2645.00\""),
			Map.entry("takeProfit", "\"2660.00\""), Map.entry("fees", "\"0.70\""),
			Map.entry("openedAt", "\"2026-01-05T08:00:00Z\""), Map.entry("closedAt", "\"2026-01-05T09:15:00Z\""),
			Map.entry("notes", "\" London\\nbreakout \""), Map.entry("emotion", "\"calm\""),
			Map.entry("rating", "4"));

	private static final String[] OPEN = { "exitPrice", "null", "closedAt", "null" };

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		this.account = account(this.user, "PERSONAL", "USD");
	}

	@Test
	void createsAClosedTrade() {
		var created = create(this.user, this.account).expect(201);

		assertThat(created.<String>json("$.status")).isEqualTo("CLOSED");
		assertThat(created.<String>json("$.symbol")).isEqualTo("XAUUSD");
		assertThat(created.<String>json("$.pnl")).isEqualTo("54.30");
		assertThat(created.<String>json("$.tradingDate")).isEqualTo("2026-01-05");
		assertThat(created.<String>json("$.lot")).isEqualTo("0.10");
		assertThat(created.<String>json("$.notes")).isEqualTo("London\nbreakout");
		assertThat(created.<Integer>json("$.rating")).isEqualTo(4);
		assertThat(created.<Integer>json("$.version")).isZero();
		var read = get(this.user, "/trades/" + created.json("$.id")).expect(200);
		assertThat(read.<String>json("$.pnl")).isEqualTo("54.30");
		assertThat(read.<String>json("$.openedAt")).isEqualTo("2026-01-05T08:00:00Z");
		assertThat(read.body()).doesNotContain("userId", "deletedAt");
	}

	@Test
	void createsAnOpenTrade() {
		var created = create(this.user, this.account, OPEN).expect(201);

		assertThat(created.<String>json("$.status")).isEqualTo("OPEN");
		for (String field : List.of("pnl", "tradingDate", "exitPrice", "closedAt")) {
			assertThat(created.<Object>json("$." + field)).as(field).isNull();
		}
	}

	@Test
	void optionalFieldsCanBeLeftOut() {
		var created = post(this.user, "/trades", """
				{ "accountId": "%s", "side": "SELL", "lot": "1", "entryPrice": "2650", "openedAt": "2026-01-05T08:00:00Z" }
				""".formatted(this.account)).expect(201);
		assertThat(created.<String>json("$.fees")).isEqualTo("0.00");
	}

	@Test
	void resultsFromTheClientAreIgnored() {
		var created = create(this.user, this.account, "pnl", "\"999999\"", "tradingDate", "\"2020-01-01\"", "version",
				"7", "status", "\"OPEN\"", "id", "\"" + UUID.randomUUID() + "\"", "userId",
				"\"" + newUser() + "\"")
			.expect(201);
		assertThat(created.<String>json("$.pnl")).isEqualTo("54.30");
		assertThat(created.<String>json("$.tradingDate")).isEqualTo("2026-01-05");
		assertThat(created.<Integer>json("$.version")).isZero();
		get(this.user, "/trades/" + created.json("$.id")).expect(200);
	}

	@Test
	void centAccountGivesCents() {
		String cents = account(this.user, "PERSONAL", "USC");
		assertThat(create(this.user, cents).expect(201).<String>json("$.pnl")).isEqualTo("54.30");
	}

	@Test
	void theTimezoneAndCutoffOfTheUserDecideTheTradingDate() {
		settings("Asia/Phnom_Penh", "17:00");
		assertThat(create(this.user, this.account, "closedAt", "\"2026-01-05T09:59:59Z\"").<String>json("$.tradingDate"))
			.isEqualTo("2026-01-05");
		assertThat(create(this.user, this.account, "closedAt", "\"2026-01-05T10:00:00Z\"").<String>json("$.tradingDate"))
			.isEqualTo("2026-01-06");
	}

	@Test
	void closesEditsAndReopensATrade() {
		String id = create(this.user, this.account, OPEN).json("$.id");

		var closed = update(id, 0).expect(200);
		assertThat(closed.<String>json("$.pnl")).isEqualTo("54.30");
		assertThat(closed.<Integer>json("$.version")).isEqualTo(1);

		var edited = update(id, 1, "side", "\"SELL\"", "fees", "\"-1\"").expect(200);
		assertThat(edited.<String>json("$.pnl")).isEqualTo("-54.00");

		var reopened = update(id, 2, OPEN).expect(200);
		assertThat(reopened.<String>json("$.status")).isEqualTo("OPEN");
		assertThat(reopened.<Object>json("$.pnl")).isNull();
		assertThat(reopened.<Object>json("$.tradingDate")).isNull();
		assertThat(get(this.user, "/trades/" + id).<Integer>json("$.version")).isEqualTo(3);
	}

	@Test
	void anEditDoesNotMoveTheTradeToAnotherAccount() {
		String id = create(this.user, this.account).json("$.id");
		String other = account(this.user, "PERSONAL", "USC");
		assertThat(update(id, 0, "accountId", "\"" + other + "\"").expect(200).<String>json("$.accountId"))
			.isEqualTo(this.account);
	}

	@Test
	void anOutdatedEditIsRefused() {
		String id = create(this.user, this.account).json("$.id");
		update(id, 0, "notes", "\"first\"").expect(200);

		update(id, 0, "notes", "\"second\"").expectProblem(409, "CONFLICT");
		update(id, 5).expectProblem(409, "CONFLICT");

		assertThat(get(this.user, "/trades/" + id).<String>json("$.notes")).isEqualTo("first");
		put(this.user, "/trades/" + id, json(CLOSED)).expectInvalid("version");
	}

	@RepeatedTest(5)
	void onlyOneOfTwoConcurrentEditsSucceeds() throws Exception {
		String id = create(this.user, this.account).json("$.id");
		CyclicBarrier barrier = new CyclicBarrier(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var results = IntStream.range(0, 2).mapToObj((i) -> executor.submit(() -> {
				barrier.await();
				return update(id, 0, "notes", "\"edit " + i + "\"").status();
			})).toList();
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
		}
	}

	@Test
	void deletesSoftly() {
		String id = create(this.user, this.account).json("$.id");

		delete(this.user, "/trades/" + id).expect(204);

		get(this.user, "/trades/" + id).expectProblem(404, "NOT_FOUND");
		update(id, 0).expectProblem(404, "NOT_FOUND");
		delete(this.user, "/trades/" + id).expectProblem(404, "NOT_FOUND");
		assertThat(ids("")).isEmpty();
		assertThat(this.jdbc.sql("SELECT count(*) FROM trades WHERE id = ? AND deleted_at IS NOT NULL")
			.param(UUID.fromString(id))
			.query(Long.class)
			.single()).isOne();
	}

	@Test
	void hidesTradesOfOtherUsers() {
		String id = create(this.user, this.account).json("$.id");
		UUID other = newUser();
		String otherAccount = account(other, "PERSONAL", "USD");

		get(other, "/trades/" + id).expectProblem(404, "NOT_FOUND");
		put(other, "/trades/" + id, json(CLOSED, "version", "0")).expectProblem(404, "NOT_FOUND");
		delete(other, "/trades/" + id).expectProblem(404, "NOT_FOUND");
		create(other, this.account).expectProblem(404, "NOT_FOUND");
		get(other, "/trades?accountId=" + this.account).expectProblem(404, "NOT_FOUND");
		assertThat(get(other, "/trades").expect(200).<Integer>json("$.total")).isZero();
		assertThat(get(other, "/trades?accountId=" + otherAccount).<Integer>json("$.total")).isZero();
		assertThat(get(other, "/trades/" + id).body()).isEqualTo(get(other, "/trades/" + UUID.randomUUID()).body());
		assertThat(get(this.user, "/trades/" + id).expect(200).<Integer>json("$.version")).isZero();
	}

	@Test
	void demoAccountsTakeNoTypedTrades() {
		String demo = account(this.user, "DEMO", "USC");
		create(this.user, demo).expectInvalid("accountId");

		// As the demo trading of task 3.8 will write it
		UUID id = this.jdbc.sql("""
				INSERT INTO trades (user_id, account_id, side, lot, entry_price, opened_at)
				VALUES (?, ?, 'BUY', 0.10, 2650, '2026-01-05T08:00:00Z') RETURNING id
				""").params(this.user, UUID.fromString(demo)).query(UUID.class).single();
		get(this.user, "/trades/" + id).expect(200);
		update(id.toString(), 0).expectProblem(409, "CONFLICT");
		delete(this.user, "/trades/" + id).expectProblem(409, "CONFLICT");
	}

	@Test
	void tradesOfAnArchivedAccountAreReadOnly() {
		String id = create(this.user, this.account).json("$.id");
		delete(this.user, "/accounts/" + this.account).expect(204);

		get(this.user, "/trades/" + id).expect(200);
		assertThat(ids("")).isEmpty();
		assertThat(ids("?accountId=" + this.account)).containsExactly(id);
		update(id, 0).expectProblem(409, "CONFLICT");
		delete(this.user, "/trades/" + id).expectProblem(409, "CONFLICT");
		create(this.user, this.account).expectProblem(404, "NOT_FOUND");
	}

	@Test
	void filters() {
		String other = account(this.user, "PERSONAL", "USC");
		String buy = create(this.user, this.account).json("$.id");
		String sell = create(this.user, this.account, "side", "\"SELL\"", "openedAt", "\"2026-01-05T08:30:00Z\"")
			.json("$.id");
		String open = create(this.user, other, "exitPrice", "null", "closedAt", "null", "openedAt",
				"\"2026-01-07T00:00:00Z\"")
			.json("$.id");

		assertThat(ids("")).containsExactly(open, sell, buy);
		assertThat(ids("?status=OPEN")).containsExactly(open);
		assertThat(ids("?status=CLOSED")).containsExactly(sell, buy);
		assertThat(ids("?side=SELL")).containsExactly(sell);
		assertThat(ids("?accountId=" + other)).containsExactly(open);
		assertThat(ids("?accountId=" + other + "&status=CLOSED")).isEmpty();
		assertThat(ids("?from=2026-01-06")).containsExactly(open);
		assertThat(ids("?to=2026-01-06")).containsExactly(sell, buy);
		assertThat(ids("?from=2026-01-05&to=2026-01-05")).containsExactly(sell, buy);
		assertThat(ids("?from=2026-01-07&to=2026-01-07")).containsExactly(open);
		assertThat(ids("?from=2026-01-08")).isEmpty();
	}

	@Test
	void dateFiltersFollowTheCutoff() {
		settings("Asia/Phnom_Penh", "17:00");
		// 2026-01-06 runs from 10:00Z on the 5th to 10:00Z on the 6th
		String[] times = { "2026-01-05T09:59:59Z", "2026-01-05T10:00:00Z", "2026-01-06T09:59:59Z",
				"2026-01-06T10:00:00Z" };
		List<String> open = IntStream.range(0, 4)
			.mapToObj((i) -> create(this.user, this.account, "exitPrice", "null", "closedAt", "null", "openedAt",
					"\"" + times[i] + "\"").<String>json("$.id"))
			.toList();
		List<String> closed = IntStream.range(0, 4)
			.mapToObj((i) -> create(this.user, this.account, "openedAt", "\"2026-01-01T00:00:00Z\"", "closedAt",
					"\"" + times[i] + "\"").<String>json("$.id"))
			.toList();

		assertThat(ids("?status=OPEN&from=2026-01-06&to=2026-01-06")).containsExactly(open.get(2), open.get(1));
		assertThat(ids("?status=CLOSED&from=2026-01-06&to=2026-01-06")).containsExactlyInAnyOrder(closed.get(1),
				closed.get(2));
		assertThat(ids("?from=2026-01-06&to=2026-01-06")).hasSize(4);
	}

	@Test
	void pages() {
		for (int i = 0; i < 5; i++) {
			create(this.user, this.account, "openedAt", "\"2026-01-05T08:0" + i + ":00Z\"").expect(201);
		}
		var first = get(this.user, "/trades?size=2").expect(200);
		assertThat(first.<Integer>json("$.total")).isEqualTo(5);
		assertThat(first.<Integer>json("$.page")).isZero();
		assertThat(first.<Integer>json("$.size")).isEqualTo(2);
		var last = get(this.user, "/trades?size=2&page=2").expect(200);
		assertThat(last.<List<String>>json("$.items[*].openedAt")).containsExactly("2026-01-05T08:00:00Z");
		assertThat(get(this.user, "/trades?size=2&page=9").expect(200).<List<?>>json("$.items")).isEmpty();
		assertThat(get(newUser(), "/trades?size=2&page=3").expect(200).<Integer>json("$.total")).isZero();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			side       | null
			lot        | "0"
			lot        | "0.009"
			lot        | "0.015"
			lot        | "1000.01"
			lot        | null
			entryPrice | "0"
			entryPrice | "-1"
			entryPrice | "1000000.01"
			entryPrice | "2650.000001"
			entryPrice | null
			exitPrice  | "0"
			stopLoss   | "-1"
			takeProfit | "0"
			fees       | "1000000.01"
			fees       | "-1000000.01"
			fees       | "0.000001"
			openedAt   | null
			openedAt   | "1999-12-31T23:59:59Z"
			openedAt   | "2026-01-05T09:15:01Z"
			closedAt   | null
			closedAt   | "2026-01-05T07:59:59Z"
			exitPrice  | null
			notes      | "a\\u0000b"
			emotion    | "a\\nb"
			rating     | 0
			rating     | 6
			""")
	void rejectsInvalidValues(String field, String value) {
		String expected = value.equals("\"2026-01-05T09:15:01Z\"") ? "closedAt" : field;
		create(this.user, this.account, field, value).expectInvalid(expected);
		String id = create(this.user, this.account).json("$.id");
		update(id, 0, field, value).expectInvalid(expected);
		assertThat(ids("")).containsExactly(id);
	}

	@Test
	void rejectsTimesInTheFuture() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		create(this.user, this.account, "exitPrice", "null", "closedAt", "null", "openedAt",
				"\"" + now.plusSeconds(120) + "\"")
			.expectInvalid("openedAt");
		create(this.user, this.account, "closedAt", "\"" + now.plusSeconds(120) + "\"").expectInvalid("closedAt");
		create(this.user, this.account, "closedAt", "\"" + now + "\"").expect(201);
	}

	@Test
	void theLargestAllowedTradeFits() {
		var created = create(this.user, this.account, "side", "\"SELL\"", "lot", "\"1000\"", "entryPrice",
				"\"1000000\"", "exitPrice", "\"0.00001\"", "fees", "\"-1000000\"")
			.expect(201);
		assertThat(created.<String>json("$.pnl")).isEqualTo("100000999999.00");
	}

	@Test
	void openingAndClosingAtTheSameMomentIsAllowed() {
		// Differs only below the precision of the database
		create(this.user, this.account, "openedAt", "\"2026-01-05T09:15:00.000000900Z\"", "closedAt",
				"\"2026-01-05T09:15:00.000000100Z\"")
			.expect(201);
	}

	@ParameterizedTest
	@ValueSource(strings = { "size=0", "size=101", "page=-1", "from=1999-12-31", "to=2101-01-01",
			"from=2026-01-02&to=2026-01-01" })
	void rejectsInvalidFilters(String query) {
		get(this.user, "/trades?" + query).expectProblem(400, "VALIDATION_ERROR");
	}

	@ParameterizedTest
	@ValueSource(strings = { "status=DONE", "side=HOLD", "from=yesterday", "from=2026-02-30", "accountId=1", "size=x" })
	void rejectsMalformedFilters(String query) {
		get(this.user, "/trades?" + query).expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void rejectsMalformedRequests() {
		create(this.user, this.account, "openedAt", "\"2026-01-05\"").expectProblem(400, "MALFORMED_REQUEST");
		create(this.user, this.account, "lot", "\"abc\"").expectProblem(400, "MALFORMED_REQUEST");
		post(this.user, "/trades", "{}").expectInvalid("accountId");
		post(this.user, "/trades", "{}").expectInvalid("side");
		get(this.user, "/trades/not-a-uuid").expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void needsAuthentication() {
		get(null, "/trades").expectProblem(401, "UNAUTHORIZED");
		post(null, "/trades", "{}").expectProblem(401, "UNAUTHORIZED");
		get(UUID.randomUUID(), "/trades").expectProblem(401, "UNAUTHORIZED");
	}

	private Response create(UUID owner, String accountId, String... changes) {
		Map<String, String> fields = new HashMap<>(CLOSED);
		fields.put("accountId", "\"" + accountId + "\"");
		return post(owner, "/trades", json(fields, changes));
	}

	private Response update(String id, int version, String... changes) {
		Map<String, String> fields = new HashMap<>(CLOSED);
		fields.put("version", String.valueOf(version));
		return put(this.user, "/trades/" + id, json(fields, changes));
	}

	private List<String> ids(String query) {
		return get(this.user, "/trades" + query).expect(200).json("$.items[*].id");
	}

	private void settings(String timezone, String cutoff) {
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"%s\",\"dayCutoff\":\"%s\"}".formatted(timezone,
				cutoff))
			.expect(200);
	}

	private String account(UUID owner, String type, String currency) {
		return post(owner, "/accounts",
				"{\"type\":\"%s\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\",\"leverage\":%s}"
					.formatted(type, currency, type.equals("DEMO") ? "100" : "null"))
			.expect(201)
			.json("$.id");
	}

	private static String json(Map<String, String> base, String... changes) {
		Map<String, String> fields = new HashMap<>(base);
		for (int i = 0; i < changes.length; i += 2) {
			fields.put(changes[i], changes[i + 1]);
		}
		return fields.entrySet()
			.stream()
			.map((entry) -> "\"%s\":%s".formatted(entry.getKey(), entry.getValue()))
			.collect(Collectors.joining(",", "{", "}"));
	}

}
