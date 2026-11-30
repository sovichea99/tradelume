package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class PriceApiTests extends ApiTest {

	@Autowired
	private FakePriceProvider provider;

	@Autowired
	private PriceFeedService feed;

	@Test
	@Timeout(20)
	void returnsTheLivePrice() throws Exception {
		Response price = get(newUser(), "/price/latest").expect(200);
		while (price.json("$.bid") == null) {
			Thread.sleep(50);
			price = get(newUser(), "/price/latest").expect(200);
		}
		assertThat(price.<String>json("$.symbol")).isEqualTo("XAUUSD");
		assertThat(price.<String>json("$.status")).isEqualTo("LIVE");
		assertThat(price.<Boolean>json("$.simulated")).isTrue();
		assertThat(new BigDecimal(price.<String>json("$.ask"))).isGreaterThan(new BigDecimal(price.<String>json("$.bid")));
		assertThat(Instant.parse(price.json("$.time"))).isAfter(Instant.now().minus(Duration.ofSeconds(15)));
	}

	@Test
	@Timeout(20)
	void theServerHasOneConnection() {
		while (this.provider.openConnections() == 0) {
			Thread.onSpinWait();
		}
		assertThat(this.provider.openConnections()).isOne();
	}

	@Test
	void stopsAndStartsAgain() {
		for (int i = 0; i < 20; i++) {
			this.feed.stop();
			this.feed.stop();
			assertThat(this.provider.openConnections()).isZero();
			this.feed.start();
			this.feed.start();
			while (this.provider.openConnections() == 0) {
				Thread.onSpinWait();
			}
			assertThat(this.provider.openConnections()).isOne();
		}
	}

	@ParameterizedTest
	@CsvSource({ "1m, 60", "5m, 300", "15m, 900", "1h, 3600", "4h, 14400", "1d, 86400" })
	void returnsCandles(String timeframe, long seconds) {
		UUID user = newUser();
		assertThat(get(user, "/price/candles?tf=" + timeframe).expect(200).<List<?>>json("$")).hasSize(500);
		var candles = get(user, "/price/candles?limit=1000&tf=" + timeframe).expect(200);
		List<String> times = candles.json("$[*].time");
		assertThat(times).hasSize(1000).doesNotHaveDuplicates();
		assertThat(times.stream().map(Instant::parse).toList()).isSorted()
			.allSatisfy((time) -> assertThat(time.getEpochSecond() % seconds).isZero());
		assertThat(candles.<Object>json("$[0].open")).isInstanceOf(String.class);
		assertThat(get(user, "/price/candles?limit=1&tf=" + timeframe).<List<?>>json("$")).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "tf=2m", "tf=", "tf=M1", "tf=1m&limit=0", "tf=1m&limit=1001" })
	void rejectsInvalidCandleRequests(String query) {
		get(newUser(), "/price/candles?" + query).expectProblem(400, "VALIDATION_ERROR");
	}

	@Test
	void theTimeframeIsNeeded() {
		get(newUser(), "/price/candles").expectProblem(400, "MALFORMED_REQUEST");
		get(null, "/price/candles?tf=1m").expectProblem(401, "UNAUTHORIZED");
	}

	@Test
	void needsAuthentication() {
		get(null, "/price/latest").expectProblem(401, "UNAUTHORIZED");
	}

}
