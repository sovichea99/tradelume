package com.tradelume.risk;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import static org.assertj.core.api.Assertions.assertThat;

@Import(RiskStatusTests.FixedClock.class)
class RiskStatusTests extends ApiTest {

	/** The token of a test is valid for a minute from the real time, so the clock must not be ahead of it. */
	private static final Instant REAL = Instant.now();

	private static volatile Instant now;

	@Autowired
	private RiskService risk;

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		now = REAL;
		this.user = newUser();
		this.account = account("PERSONAL", "USD");
		// The day starts an hour ago, wherever the test runs
		settings("null", "null");
	}

	@Test
	void startsEmptyWithoutLimits() {
		var status = status();
		assertThat(status.<String>json("$.pnl")).isEqualTo("0.00");
		assertThat(status.<String>json("$.loss")).isEqualTo("0.00");
		assertThat(status.<Object>json("$.dailyLossLimit")).isNull();
		assertThat(status.<String>json("$.lossLevel")).isEqualTo("OK");
		assertThat(status.<Integer>json("$.tradesToday")).isZero();
		assertThat(status.<Object>json("$.maxTradesPerDay")).isNull();
		assertThat(status.<String>json("$.tradesLevel")).isEqualTo("OK");
	}

	@Test
	void followsTheLossOfTheDay() {
		limits("100", "null");
		close(REAL, "2642.01");
		assertLoss("79.90", "OK");
		close(REAL, "2649.99");
		assertLoss("80.00", "NEAR");
		close(REAL, "2648.00");
		assertLoss("100.00", "REACHED");
		// A win of today counts against it
		close(REAL, "2656.00");
		assertLoss("40.00", "OK");
		close(REAL, "2660.00");
		assertLoss("0.00", "OK");
		assertThat(status().<String>json("$.pnl")).isEqualTo("60.00");
	}

	@Test
	void countsTradesOpenedToday() {
		limits("null", "5");
		for (int i = 0; i < 3; i++) {
			open(REAL);
		}
		assertTrades(3, "OK");
		close(REAL, "2651.00");
		assertTrades(4, "NEAR");
		String last = open(REAL);
		assertTrades(5, "REACHED");
		// It never blocks
		open(REAL);
		assertTrades(6, "REACHED");
		delete(this.user, "/trades/" + last).expect(204);
		assertTrades(5, "REACHED");
	}

	@Test
	void onlyTodayCounts() {
		Instant start = Instant.parse(status().<String>json("$.nextDayAt")).minusSeconds(24 * 3600);
		open(start.minusSeconds(1));
		assertTrades(0, "OK");
		open(start);
		assertTrades(1, "OK");
		// Closed yesterday
		close(start.minusSeconds(1), "2600.00");
		assertThat(status().<String>json("$.loss")).isEqualTo("0.00");
		// Opened yesterday, closed today: a loss of today, but not a trade of today
		post(this.user, "/trades", trade(start.minusSeconds(60),
				"\"exitPrice\":\"2640.00\",\"closedAt\":\"" + start + "\"")).expect(201);
		assertThat(status().<String>json("$.loss")).isEqualTo("100.00");
		assertTrades(1, "OK");
	}

	@Test
	void theDayFollowsTheCutoff() {
		limits("100", "1");
		close(REAL, "2640.00");
		assertLoss("100.00", "REACHED");
		// The next day starts
		now = Instant.parse(status().<String>json("$.nextDayAt"));
		// By then the access token has expired, so the service is asked directly
		assertThat(this.risk.status(this.user).loss()).isEqualByComparingTo("0");
		assertThat(this.risk.status(this.user).tradesToday()).isZero();
		now = now.minusMillis(1);
		assertThat(this.risk.status(this.user).loss()).isEqualByComparingTo("100");
	}

	@Test
	void addsUpPersonalAccountsInDollars() {
		close(REAL, "2640.00");
		this.account = account("PERSONAL", "USC");
		// 2000 cents
		close(REAL, "2450.00");
		assertThat(status().<String>json("$.loss")).isEqualTo("120.00");
		assertTrades(2, "OK");
	}

	@Test
	void smallCentAmountsAreNotLost() {
		this.account = account("PERSONAL", "USC");
		close(REAL, "2649.99");
		assertThat(status().<String>json("$.loss")).isEqualTo("0.001");
	}

	@Test
	void demoAccountsDoNotCount() {
		String demo = account("DEMO", "USD");
		this.jdbc.sql("""
				INSERT INTO trades (user_id, account_id, side, lot, entry_price, exit_price, pnl, opened_at, closed_at, trading_date)
				VALUES (?, ?, 'BUY', 1, 2650, 2600, -5000, ?::timestamptz, ?::timestamptz, ?::date)
				""").params(this.user, UUID.fromString(demo), REAL.toString(), REAL.toString(), status().<String>json("$.today")).update();
		this.jdbc.sql("INSERT INTO daily_summaries (user_id, account_id, date, pnl, trade_count, wins, losses) VALUES (?, ?, ?::date, -5000, 1, 0, 1)")
			.params(this.user, UUID.fromString(demo), status().<String>json("$.today")).update();
		assertThat(status().<String>json("$.loss")).isEqualTo("0.00");
		assertTrades(0, "OK");
	}

	@Test
	void archivingAnAccountDoesNotHideItsLosses() {
		limits("100", "1");
		close(REAL, "2640.00");
		delete(this.user, "/accounts/" + this.account).expect(204);
		assertLoss("100.00", "REACHED");
		assertTrades(1, "REACHED");
	}

	@Test
	void usersAreSeparate() {
		close(REAL, "2640.00");
		this.user = newUser();
		assertThat(status().<String>json("$.loss")).isEqualTo("0.00");
		assertTrades(0, "OK");
	}

	@Test
	void needsAuthentication() {
		get(null, "/risk/status").expectProblem(401, "UNAUTHORIZED");
	}

	private Response status() {
		return get(this.user, "/risk/status").expect(200);
	}

	private void assertLoss(String loss, String level) {
		assertThat(status().<String>json("$.loss")).isEqualTo(loss);
		assertThat(status().<String>json("$.lossLevel")).isEqualTo(level);
	}

	private void assertTrades(int count, String level) {
		assertThat(status().<Integer>json("$.tradesToday")).isEqualTo(count);
		assertThat(status().<String>json("$.tradesLevel")).isEqualTo(level);
	}

	private void limits(String loss, String trades) {
		settings(loss.equals("null") ? "null" : "\"" + loss + "\"", trades);
	}

	private void settings(String loss, String trades) {
		String cutoff = REAL.atZone(ZoneOffset.UTC).minusHours(1).toLocalTime().toString().substring(0, 5);
		put(this.user, "/me", "{\"displayName\":\"A\",\"timezone\":\"UTC\",\"dayCutoff\":\"%s\",\"dailyLossLimit\":%s,\"maxTradesPerDay\":%s}"
			.formatted(cutoff, loss, trades)).expect(200);
	}

	private String open(Instant openedAt) {
		return post(this.user, "/trades", trade(openedAt, "\"fees\":\"0\"")).expect(201).json("$.id");
	}

	private void close(Instant moment, String exit) {
		post(this.user, "/trades", trade(moment, "\"exitPrice\":\"" + exit + "\",\"closedAt\":\"" + moment + "\"")).expect(201);
	}

	private String trade(Instant openedAt, String fields) {
		return "{\"accountId\":\"%s\",\"side\":\"BUY\",\"lot\":\"0.10\",\"entryPrice\":\"2650\",\"openedAt\":\"%s\",%s}"
			.formatted(this.account, openedAt, fields);
	}

	private String account(String type, String currency) {
		return post(this.user, "/accounts",
				"{\"type\":\"%s\",\"currency\":\"%s\",\"name\":\"A\",\"startBalance\":\"1000\",\"leverage\":%s}"
					.formatted(type, currency, type.equals("DEMO") ? "100" : "null"))
			.expect(201)
			.json("$.id");
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class FixedClock {

		@Bean
		@Primary
		Clock fixedClock() {
			return new Clock() {
				@Override
				public Instant instant() {
					return (now != null) ? now : REAL;
				}

				@Override
				public ZoneId getZone() {
					return ZoneOffset.UTC;
				}

				@Override
				public Clock withZone(ZoneId zone) {
					return this;
				}
			};
		}

	}

}
