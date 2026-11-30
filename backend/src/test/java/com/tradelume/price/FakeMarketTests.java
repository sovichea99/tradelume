package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FakeMarketTests {

	@Test
	void pricesLookLikeGold() {
		for (int seed = 0; seed < 5; seed++) {
			FakeMarket market = new FakeMarket(new Random(seed), Instant.EPOCH);
			BigDecimal previous = new BigDecimal("3630.00");
			for (int i = 0; i < 100_000; i++) {
				Tick tick = market.next(Instant.EPOCH);
				assertThat(tick.symbol()).isEqualTo("XAUUSD");
				assertThat(tick.bid().scale()).isEqualTo(2);
				assertThat(tick.ask().scale()).isEqualTo(2);
				assertThat(tick.ask().subtract(tick.bid())).isBetween(new BigDecimal("0.10"), new BigDecimal("0.35"));
				assertThat(tick.bid()).isBetween(new BigDecimal("3600"), new BigDecimal("3660"));
				assertThat(tick.bid().subtract(previous).abs()).isLessThan(new BigDecimal("0.40"));
				previous = tick.bid();
			}
		}
	}

	@Test
	void pricesMove() {
		FakeMarket market = new FakeMarket(new Random(1), Instant.EPOCH);
		assertThat(IntStream.range(0, 100).mapToObj((i) -> market.next(Instant.EPOCH).bid()).distinct().count())
			.isGreaterThan(20);
	}

	@Test
	void theSameSeedGivesTheSamePrices() {
		assertThat(ticks(7)).isEqualTo(ticks(7)).isNotEqualTo(ticks(8));
	}

	private static List<Tick> ticks(int seed) {
		FakeMarket market = new FakeMarket(new Random(seed), Instant.EPOCH);
		return IntStream.range(0, 20).mapToObj((i) -> market.next(Instant.ofEpochSecond(i))).toList();
	}

}
