package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class FakeHistoryTests {

	/** Not on a full minute, and the market is open. */
	private static final Instant STARTED = Instant.parse("2026-11-30T18:00:25Z");

	@ParameterizedTest
	@EnumSource(Timeframe.class)
	@Timeout(10)
	void hasEnoughCandlesThatEndAtTheFirstLivePrice(Timeframe timeframe) {
		List<Candle> candles = new FakeHistory(STARTED, 363_000).candles(timeframe, 1000, STARTED);
		assertThat(candles).hasSize(1000);
		assertThat(candles.getLast().close()).isEqualByComparingTo("3630.00");
		assertThat(candles.getLast().time()).isEqualTo(timeframe.start(STARTED));
		for (int i = 1; i < candles.size(); i++) {
			Candle previous = candles.get(i - 1);
			Candle candle = candles.get(i);
			assertThat(candle.time()).isAfter(previous.time());
			if (candle.time().equals(previous.time().plus(timeframe.length()))) {
				assertThat(candle.open().subtract(previous.close()).abs()).isLessThan(new BigDecimal("15"));
			}
			assertThat(candle.low()).isGreaterThan(new BigDecimal("3400"));
			assertThat(candle.high()).isLessThan(new BigDecimal("3900"));
		}
	}

	@Test
	void hasNoCandlesWhileTheMarketIsClosed() {
		List<Candle> candles = new FakeHistory(STARTED, 363_000).candles(Timeframe.H1, 1000, STARTED);
		assertThat(candles).allSatisfy((candle) -> assertThat(MarketHours.openSince(candle.time())).isPresent());
		assertThat(candles).extracting(Candle::time)
			.doesNotContain(Instant.parse("2026-11-28T12:00:00Z"), Instant.parse("2026-11-27T22:00:00Z"))
			.contains(Instant.parse("2026-11-27T21:00:00Z"), Instant.parse("2026-11-29T23:00:00Z"));
	}

	@Test
	void timeframesAgree() {
		FakeMarket market = new FakeMarket(new Random(1), STARTED);
		for (int i = 1; i <= 1200; i++) {
			market.next(STARTED.plusSeconds(i));
		}
		Instant now = STARTED.plusSeconds(1200);
		List<Candle> minutes = market.candles(Timeframe.M1, 1000, now);
		Instant from = minutes.getFirst().time().plus(Duration.ofHours(2));
		for (Timeframe timeframe : List.of(Timeframe.M5, Timeframe.M15, Timeframe.H1)) {
			for (Candle candle : market.candles(timeframe, 1000, now)) {
				if (candle.time().isBefore(from)) {
					continue;
				}
				List<Candle> parts = minutes.stream()
					.filter((minute) -> timeframe.start(minute.time()).equals(candle.time()))
					.toList();
				assertThat(candle.open()).isEqualTo(parts.getFirst().open());
				assertThat(candle.close()).isEqualTo(parts.getLast().close());
				assertThat(candle.high()).isEqualTo(parts.stream().map(Candle::high).reduce(BigDecimal::max).get());
				assertThat(candle.low()).isEqualTo(parts.stream().map(Candle::low).reduce(BigDecimal::min).get());
			}
		}
	}

	@Test
	void containsWhatTheMarketDid() {
		FakeMarket market = new FakeMarket(new Random(1), STARTED);
		BigDecimal high = BigDecimal.ZERO;
		BigDecimal close = null;
		// The whole minute 18:02
		for (int i = 0; i < 60; i++) {
			close = market.next(Instant.parse("2026-11-30T18:02:00Z").plusSeconds(i)).bid();
			high = high.max(close);
		}
		Candle last = market.candles(Timeframe.M1, 10, Instant.parse("2026-11-30T18:02:59Z")).getLast();
		assertThat(last.time()).isEqualTo(Instant.parse("2026-11-30T18:02:00Z"));
		assertThat(last.high()).isEqualByComparingTo(high);
		assertThat(last.close()).isEqualByComparingTo(close);
		// No price between 18:00:25 and 18:02:00, so there is no 18:01
		assertThat(market.candles(Timeframe.M1, 10, Instant.parse("2026-11-30T18:02:59Z"))).extracting(Candle::time)
			.doesNotContain(Instant.parse("2026-11-30T18:01:00Z"))
			.contains(Instant.parse("2026-11-30T18:00:00Z"));
	}

}
