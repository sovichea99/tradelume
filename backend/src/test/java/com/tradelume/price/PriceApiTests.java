package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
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

	@Test
	void needsAuthentication() {
		get(null, "/price/latest").expectProblem(401, "UNAUTHORIZED");
	}

}
