package com.tradelume.analytics;

import java.util.List;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class BreakdownApiTests extends ApiTest {

	private UUID user;

	private String account;

	private String breakout;

	private String late;

	@BeforeEach
	void createTrades() {
		this.user = newUser();
		this.account = account();
		this.breakout = tag("SETUP", "Breakout");
		String pullback = tag("SETUP", "Pullback");
		this.late = tag("MISTAKE", "Late entry");
		close("2026-01-05T01:00:00Z", "2655", this.breakout, pullback);
		close("2026-01-06T08:00:00Z", "2647", this.breakout, this.late);
		close("2026-01-06T15:00:00Z", "2652");
	}

	@Test
	void session() {
		var result = breakdown("session", "").expect(200);
		assertThat(result.<String>json("$.by")).isEqualTo("session");
		assertThat(result.<String>json("$.currency")).isEqualTo("USC");
		assertThat(result.<List<String>>json("$.groups[*].key")).containsExactly("ASIA", "LONDON", "NEW_YORK");
		assertThat(result.<List<String>>json("$.groups[*].pnl")).containsExactly("50.00", "-30.00", "20.00");
		assertThat(result.<String>json("$.groups[1].winRate")).isEqualTo("0.00");
	}

	@Test
	void weekdayAndHourUseTheSettings() {
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"Asia/Phnom_Penh\",\"dayCutoff\":\"17:00\"}").expect(200);
		assertThat(breakdown("weekday", "").<List<String>>json("$.groups[*].key")).containsExactly("MONDAY", "TUESDAY");
		assertThat(breakdown("hour", "").<List<String>>json("$.groups[*].key")).containsExactly("08", "15", "22");
	}

	@Test
	void setup() {
		var result = breakdown("setup", "").expect(200);
		assertThat(result.<List<String>>json("$.groups[*].name")).containsExactly("Pullback", "Breakout", null);
		assertThat(result.<List<String>>json("$.groups[*].pnl")).containsExactly("50.00", "20.00", "20.00");
		assertThat(result.<String>json("$.groups[1].key")).isEqualTo(this.breakout);
		assertThat(result.<String>json("$.groups[1].avgPnl")).isEqualTo("10.00");
	}

	@Test
	void mistake() {
		var result = breakdown("mistake", "").expect(200);
		assertThat(result.<List<String>>json("$.groups[*].key")).containsExactly(this.late, null);
		assertThat(result.<List<String>>json("$.groups[*].pnl")).containsExactly("-30.00", "70.00");
		assertThat(result.<List<Integer>>json("$.groups[*].tradeCount")).containsExactly(1, 2);
	}

	@Test
	void rangesOpenDeletedAndOtherAccounts() {
		assertThat(breakdown("setup", "&from=2026-01-06").<List<String>>json("$.groups[*].name")).containsExactly("Breakout", null);
		assertThat(breakdown("session", "&to=2026-01-05").<List<String>>json("$.groups[*].key")).containsExactly("ASIA");
		post(this.user, "/trades", "{\"accountId\":\"%s\",\"side\":\"BUY\",\"lot\":\"1\",\"entryPrice\":\"2650\",\"openedAt\":\"2026-01-05T22:00:00Z\",\"tagIds\":[\"%s\"]}"
			.formatted(this.account, this.late)).expect(201);
		delete(this.user, "/trades/" + close("2026-01-05T22:00:00Z", "2600", this.late)).expect(204);
		assertThat(breakdown("session", "").<List<String>>json("$.groups[*].key")).doesNotContain("OFF");
		assertThat(breakdown("mistake", "").<List<Integer>>json("$.groups[*].tradeCount")).containsExactly(1, 2);
		this.account = account();
		for (String by : List.of("session", "weekday", "hour", "setup", "mistake")) {
			assertThat(breakdown(by, "").expect(200).<List<?>>json("$.groups")).as(by).isEmpty();
		}
	}

	@Test
	void agreesWithTheOverview() {
		var overview = get(this.user, "/analytics/overview?accountId=" + this.account);
		for (String by : List.of("session", "weekday", "hour")) {
			var groups = breakdown(by, "");
			assertThat(groups.<List<Integer>>json("$.groups[*].tradeCount").stream().mapToInt(Integer::intValue).sum())
				.isEqualTo(overview.<Integer>json("$.tradeCount"));
			assertThat(groups.<List<String>>json("$.groups[*].pnl").stream().map(java.math.BigDecimal::new)
				.reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)).isEqualByComparingTo(overview.<String>json("$.totalPnl"));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "month", "", "SESSION" })
	void rejectsUnknownGroupings(String by) {
		breakdown(by, "").expectInvalid("by");
	}

	@Test
	void hidesAccountsOfOtherUsers() {
		get(newUser(), "/analytics/breakdown?by=setup&accountId=" + this.account).expectProblem(404, "NOT_FOUND");
		get(null, "/analytics/breakdown?by=setup&accountId=" + this.account).expectProblem(401, "UNAUTHORIZED");
		get(this.user, "/analytics/breakdown?accountId=" + this.account).expectProblem(400, "MALFORMED_REQUEST");
		breakdown("setup", "&from=2026-01-02&to=2026-01-01").expectProblem(400, "VALIDATION_ERROR");
	}

	private Response breakdown(String by, String query) {
		return get(this.user, "/analytics/breakdown?accountId=" + this.account + "&by=" + by + query);
	}

	private String close(String openedAt, String exit, String... tags) {
		String ids = String.join(",", java.util.Arrays.stream(tags).map((id) -> "\"" + id + "\"").toList());
		return post(this.user, "/trades", """
				{ "accountId": "%s", "side": "BUY", "lot": "0.10", "entryPrice": "2650", "exitPrice": "%s",
				  "openedAt": "%s", "closedAt": "%s", "tagIds": [%s] }
				""".formatted(this.account, exit, openedAt, openedAt, ids)).expect(201).json("$.id");
	}

	private String tag(String type, String name) {
		return post(this.user, "/tags", "{\"type\":\"%s\",\"name\":\"%s\"}".formatted(type, name)).expect(201).json("$.id");
	}

	private String account() {
		return post(this.user, "/accounts", "{\"type\":\"PERSONAL\",\"currency\":\"USC\",\"name\":\"A\",\"startBalance\":\"1000\"}")
			.expect(201)
			.json("$.id");
	}

}
