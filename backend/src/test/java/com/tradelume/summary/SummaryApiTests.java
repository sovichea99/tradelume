package com.tradelume.summary;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SummaryApiTests extends ApiTest {

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		this.account = account("USC");
	}

	@Test
	void returnsTheMonth() {
		close("2026-01-05", "2655.50", "0.70");
		close("2026-01-05", "2650.00", "0");
		close("2026-01-01", "2640.00", "0");
		close("2026-01-31", "2650.01", "0");
		close("2026-02-01", "2700.00", "0");
		close("2025-12-31", "2700.00", "0");
		close("2026-01-20", "2650.00", "0");

		var month = month("&month=2026-01").expect(200);

		assertThat(month.<String>json("$.accountId")).isEqualTo(this.account);
		assertThat(month.<String>json("$.currency")).isEqualTo("USC");
		assertThat(month.<String>json("$.month")).isEqualTo("2026-01");
		assertThat(month.<String>json("$.total")).isEqualTo("-45.60");
		assertThat(month.<Integer>json("$.tradeCount")).isEqualTo(5);
		assertThat(month.<Integer>json("$.wins")).isEqualTo(2);
		assertThat(month.<Integer>json("$.losses")).isOne();
		assertThat(month.<Integer>json("$.winningDays")).isEqualTo(2);
		assertThat(month.<Integer>json("$.losingDays")).isOne();
		assertThat(month.<List<String>>json("$.days[*].date")).containsExactly("2026-01-01", "2026-01-05", "2026-01-20",
				"2026-01-31");
		assertThat(month.<List<String>>json("$.days[*].pnl")).containsExactly("-100.00", "54.30", "0.00", "0.10");
		assertThat(month.<List<Integer>>json("$.days[*].tradeCount")).containsExactly(1, 2, 1, 1);
	}

	@Test
	void leapDaysBelongToFebruary() {
		close("2024-02-29", "2651.00", "0");
		assertThat(month("&month=2024-02").<List<String>>json("$.days[*].date")).containsExactly("2024-02-29");
		assertThat(month("&month=2024-03").<List<?>>json("$.days")).isEmpty();
	}

	@Test
	void anEmptyMonthIsZero() {
		var month = month("&month=2026-01").expect(200);
		assertThat(month.<String>json("$.total")).isEqualTo("0.00");
		assertThat(month.<List<?>>json("$.days")).isEmpty();
	}

	@Test
	void todayIsTheTradingDateOfTheUser() {
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"Pacific/Kiritimati\",\"dayCutoff\":\"00:01\"}").expect(200);
		LocalDate before = expectedToday();
		var month = month("").expect(200);
		LocalDate after = expectedToday();
		LocalDate today = LocalDate.parse(month.json("$.today"));
		assertThat(today).isIn(before, after);
		assertThat(month.<String>json("$.month")).isEqualTo(YearMonth.from(today).toString());
	}

	private static LocalDate expectedToday() {
		ZonedDateTime local = ZonedDateTime.now(ZoneId.of("Pacific/Kiritimati"));
		return (local.getHour() == 0 && local.getMinute() == 0) ? local.toLocalDate() : local.toLocalDate().plusDays(1);
	}

	@Test
	void accountsAreSeparate() {
		close("2026-01-05", "2655.00", "0");
		String first = this.account;
		this.account = account("USD");
		assertThat(month("&month=2026-01").<List<?>>json("$.days")).isEmpty();
		this.account = first;
		assertThat(month("&month=2026-01").<List<?>>json("$.days")).hasSize(1);
	}

	@Test
	void archivedAccountsCanBeRead() {
		close("2026-01-05", "2655.00", "0");
		delete(this.user, "/accounts/" + this.account).expect(204);
		assertThat(month("&month=2026-01").expect(200).<String>json("$.total")).isEqualTo("50.00");
	}

	@Test
	void hidesAccountsOfOtherUsers() {
		close("2026-01-05", "2655.00", "0");
		UUID other = newUser();
		get(other, "/summary/daily?month=2026-01&accountId=" + this.account).expectProblem(404, "NOT_FOUND");
		get(other, "/summary/daily?accountId=" + UUID.randomUUID()).expectProblem(404, "NOT_FOUND");
		get(null, "/summary/daily?accountId=" + this.account).expectProblem(401, "UNAUTHORIZED");
	}

	@ParameterizedTest
	@ValueSource(strings = { "1999-12", "2101-01" })
	void rejectsMonthsOutOfRange(String value) {
		month("&month=" + value).expectInvalid("month");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2026-13", "2026", "x", "2026-01-01" })
	void rejectsMalformedMonths(String value) {
		month("&month=" + value).expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void theAccountIsNeeded() {
		get(this.user, "/summary/daily?month=2026-01").expectProblem(400, "MALFORMED_REQUEST");
		get(this.user, "/summary/daily?accountId=1").expectProblem(400, "MALFORMED_REQUEST");
	}

	private Response month(String query) {
		return get(this.user, "/summary/daily?accountId=" + this.account + query);
	}

	private void close(String day, String exit, String fees) {
		post(this.user, "/trades", """
				{ "accountId": "%s", "side": "BUY", "lot": "0.10", "entryPrice": "2650", "exitPrice": "%s", "fees": "%s",
				  "openedAt": "2020-01-01T00:00:00Z", "closedAt": "%sT12:00:00Z" }
				""".formatted(this.account, exit, fees, day)).expect(201);
	}

	private String account(String currency) {
		return post(this.user, "/accounts",
				"{\"type\":\"PERSONAL\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\"}".formatted(currency))
			.expect(201)
			.json("$.id");
	}

}
