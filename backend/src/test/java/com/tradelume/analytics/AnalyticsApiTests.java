package com.tradelume.analytics;

import java.util.List;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class AnalyticsApiTests extends ApiTest {

	private UUID user;

	private String account;

	@BeforeEach
	void createTrades() {
		this.user = newUser();
		this.account = account("USC");
		// Not in the order they closed
		close("2026-01-07", "2644.00");
		close("2026-01-05", "2655.50");
		close("2026-01-06", "2648.00");
		close("2026-01-09", "2652.00");
	}

	/** 1000 → 1055 → 1035 → 975 → 995 */
	@Test
	void overview() {
		var result = overview("").expect(200);
		assertThat(result.<String>json("$.accountId")).isEqualTo(this.account);
		assertThat(result.<String>json("$.currency")).isEqualTo("USC");
		assertThat(result.<String>json("$.startBalance")).isEqualTo("1000.00");
		assertThat(result.<String>json("$.endBalance")).isEqualTo("995.00");
		assertThat(result.<String>json("$.totalPnl")).isEqualTo("-5.00");
		assertThat(result.<Integer>json("$.tradeCount")).isEqualTo(4);
		assertThat(result.<String>json("$.winRate")).isEqualTo("50.00");
		assertThat(result.<String>json("$.profitFactor")).isEqualTo("0.94");
		assertThat(result.<String>json("$.avgWin")).isEqualTo("37.50");
		assertThat(result.<String>json("$.avgLoss")).isEqualTo("-40.00");
		assertThat(result.<String>json("$.maxDrawdown.amount")).isEqualTo("80.00");
		assertThat(result.<String>json("$.maxDrawdown.percent")).isEqualTo("7.58");
		assertThat(result.<String>json("$.bestDay.date")).isEqualTo("2026-01-05");
		assertThat(result.<String>json("$.worstDay.pnl")).isEqualTo("-60.00");
	}

	@Test
	void aRangeStartsAtTheRealBalance() {
		var result = overview("&from=2026-01-06&to=2026-01-07").expect(200);
		assertThat(result.<String>json("$.startBalance")).isEqualTo("1055.00");
		assertThat(result.<String>json("$.endBalance")).isEqualTo("975.00");
		assertThat(result.<Integer>json("$.tradeCount")).isEqualTo(2);
		assertThat(result.<Object>json("$.avgWin")).isNull();

		var curve = curve("&from=2026-01-07").expect(200);
		assertThat(curve.<String>json("$.startBalance")).isEqualTo("1035.00");
		assertThat(curve.<List<String>>json("$.points[*].equity")).containsExactly("975.00", "995.00");
		assertThat(overview("&to=2026-01-05").<String>json("$.endBalance")).isEqualTo("1055.00");
	}

	@Test
	void equityCurve() {
		var result = curve("").expect(200);
		assertThat(result.<String>json("$.startBalance")).isEqualTo("1000.00");
		assertThat(result.<List<String>>json("$.points[*].equity")).containsExactly("1055.00", "1035.00", "975.00",
				"995.00");
		assertThat(result.<String>json("$.points[0].time")).isEqualTo("2026-01-05T12:00:00Z");
	}

	@Test
	void openAndDeletedTradesDoNotCount() {
		post(this.user, "/trades", "{\"accountId\":\"" + this.account
				+ "\",\"side\":\"BUY\",\"lot\":\"1\",\"entryPrice\":\"2650\",\"openedAt\":\"2026-01-05T08:00:00Z\"}").expect(201);
		delete(this.user, "/trades/" + close("2026-01-10", "2700.00")).expect(204);
		assertThat(overview("").<Integer>json("$.tradeCount")).isEqualTo(4);
		assertThat(curve("").<List<?>>json("$.points")).hasSize(4);
		assertThat(overview("&from=2026-01-11").<String>json("$.startBalance")).isEqualTo("995.00");
	}

	@Test
	void changingTheStartBalanceMovesTheCurve() {
		put(this.user, "/accounts/" + this.account, "{\"name\":\"A\",\"startBalance\":\"2000\"}").expect(200);
		assertThat(curve("").<List<String>>json("$.points[*].equity")).first().isEqualTo("2055.00");
	}

	@Test
	void agreesWithTheCalendar() {
		assertThat(overview("&from=2026-01-01&to=2026-01-31").<String>json("$.totalPnl"))
			.isEqualTo(get(this.user, "/summary/daily?month=2026-01&accountId=" + this.account).<String>json("$.total"));
	}

	@Test
	void accountsAreSeparateAndArchivedOnesCanBeRead() {
		String first = this.account;
		this.account = account("USD");
		assertThat(overview("").expect(200).<Integer>json("$.tradeCount")).isZero();
		assertThat(curve("").<List<?>>json("$.points")).isEmpty();
		delete(this.user, "/accounts/" + first).expect(204);
		this.account = first;
		assertThat(overview("").expect(200).<Integer>json("$.tradeCount")).isEqualTo(4);
	}

	@ParameterizedTest
	@ValueSource(strings = { "overview", "equity-curve" })
	void hidesAccountsOfOtherUsers(String path) {
		get(newUser(), "/analytics/" + path + "?accountId=" + this.account).expectProblem(404, "NOT_FOUND");
		get(this.user, "/analytics/" + path + "?accountId=" + UUID.randomUUID()).expectProblem(404, "NOT_FOUND");
		get(null, "/analytics/" + path + "?accountId=" + this.account).expectProblem(401, "UNAUTHORIZED");
		get(this.user, "/analytics/" + path).expectProblem(400, "MALFORMED_REQUEST");
	}

	@ParameterizedTest
	@ValueSource(strings = { "&from=1999-12-31", "&to=2101-01-01", "&from=2026-01-02&to=2026-01-01" })
	void rejectsInvalidRanges(String query) {
		overview(query).expectProblem(400, "VALIDATION_ERROR");
		curve(query).expectProblem(400, "VALIDATION_ERROR");
	}

	private Response overview(String query) {
		return get(this.user, "/analytics/overview?accountId=" + this.account + query);
	}

	private Response curve(String query) {
		return get(this.user, "/analytics/equity-curve?accountId=" + this.account + query);
	}

	private String close(String day, String exit) {
		return post(this.user, "/trades", """
				{ "accountId": "%s", "side": "BUY", "lot": "0.10", "entryPrice": "2650", "exitPrice": "%s",
				  "openedAt": "2020-01-01T00:00:00Z", "closedAt": "%sT12:00:00Z" }
				""".formatted(this.account, exit, day)).expect(201).json("$.id");
	}

	private String account(String currency) {
		return post(this.user, "/accounts",
				"{\"type\":\"PERSONAL\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\"}".formatted(currency))
			.expect(201)
			.json("$.id");
	}

}
