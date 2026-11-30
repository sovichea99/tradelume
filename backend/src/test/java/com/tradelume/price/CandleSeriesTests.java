package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(value = 20, threadMode = ThreadMode.SEPARATE_THREAD)
class CandleSeriesTests {

	private static final Instant NOON = Instant.parse("2026-11-30T12:00:00Z");

	private final AtomicInteger loads = new AtomicInteger();

	private Supplier<List<Candle>> history = List::of;

	private Instant now = NOON;

	private final CandleSeries series = new CandleSeries(Timeframe.M1, new PriceProvider() {
		@Override
		public PriceConnection connect(PriceListener listener) {
			throw new UnsupportedOperationException();
		}

		@Override
		public boolean isSimulated() {
			return false;
		}

		@Override
		public List<Candle> candles(Timeframe timeframe, int count) {
			assertThat(timeframe).isEqualTo(Timeframe.M1);
			assertThat(count).isEqualTo(1000);
			CandleSeriesTests.this.loads.incrementAndGet();
			return CandleSeriesTests.this.history.get();
		}
	}, new Clock() {
		@Override
		public Instant instant() {
			return CandleSeriesTests.this.now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	});

	@Test
	void buildsCandlesFromTicks() {
		tick(0, "10");
		tick(20, "12");
		tick(40, "9");
		tick(59, "11");
		tick(60, "13");
		assertThat(this.series.latest(10)).containsExactly(candle(0, "10", "12", "9", "11"),
				candle(1, "13", "13", "13", "13"));
	}

	@Test
	void minutesWithoutPricesHaveNoCandle() {
		tick(0, "10");
		tick(600, "11");
		assertThat(this.series.latest(10)).extracting(Candle::time).containsExactly(NOON, NOON.plusSeconds(600));
	}

	@Test
	void ignoresTicksForAnEarlierCandle() {
		tick(60, "10");
		tick(59, "99");
		assertThat(this.series.latest(10)).containsExactly(candle(1, "10", "10", "10", "10"));
	}

	@Test
	void continuesTheHistory() {
		// The provider knows the start of the current minute, the server saw the rest of it
		this.history = () -> List.of(candle(-1, "8", "9", "7", "8.5"), candle(0, "8.5", "14", "8", "10"));
		tick(30, "12");
		tick(45, "7.5");
		tick(60, "8");
		assertThat(this.series.latest(10)).containsExactly(candle(-1, "8", "9", "7", "8.5"),
				candle(0, "8.5", "14", "7.5", "7.5"), candle(1, "8", "8", "8", "8"));
	}

	@Test
	void historyThatLagsDoesNotHideNewerCandles() {
		this.history = () -> List.of(candle(-3, "1", "1", "1", "1"));
		tick(0, "10");
		tick(60, "11");
		assertThat(this.series.latest(10)).extracting(Candle::time)
			.containsExactly(NOON.minusSeconds(180), NOON, NOON.plusSeconds(60));
	}

	@Test
	void historyFillsAGap() {
		tick(0, "10");
		this.series.latest(10);
		tick(300, "15");
		this.history = () -> List.of(candle(0, "10", "11", "10", "11"), candle(1, "11", "12", "11", "12"),
				candle(2, "12", "13", "12", "13"), candle(5, "14", "15", "14", "15"));
		this.series.outdated();
		tick(310, "16");

		assertThat(this.series.latest(10)).containsExactly(candle(0, "10", "11", "10", "11"),
				candle(1, "11", "12", "11", "12"), candle(2, "12", "13", "12", "13"), candle(5, "14", "16", "14", "16"));
		assertThat(this.loads).hasValue(2);
	}

	@Test
	void loadsOnlyOnceWithoutAGap() {
		for (int i = 0; i < 5; i++) {
			this.series.latest(10);
		}
		assertThat(this.loads).hasValue(1);
	}

	@Test
	void limits() {
		List<Candle> many = new ArrayList<>();
		for (int i = -1000; i < 0; i++) {
			many.add(candle(i, "1", "1", "1", "1"));
		}
		this.history = () -> many;
		assertThat(this.series.latest(1000)).hasSize(1000);
		tick(0, "2");
		assertThat(this.series.latest(1000)).hasSize(1000)
			.last()
			.isEqualTo(candle(0, "2", "2", "2", "2"));
		assertThat(this.series.latest(3)).extracting(Candle::time)
			.containsExactly(NOON.minusSeconds(120), NOON.minusSeconds(60), NOON);
	}

	@Test
	void aFailureIsNotRetriedAtOnceAndKeepsWhatIsThere() {
		this.history = () -> {
			throw new PriceProviderException("down");
		};
		tick(0, "10");
		assertThat(this.series.latest(10)).isNull();
		assertThat(this.series.latest(10)).isNull();
		assertThat(this.loads).hasValue(1);
		this.now = NOON.plusMillis(9_999);
		this.series.latest(10);
		assertThat(this.loads).hasValue(1);

		this.now = NOON.plusSeconds(10);
		this.history = () -> List.of(candle(-1, "9", "9", "9", "9"));
		assertThat(this.series.latest(10)).hasSize(2);

		this.history = () -> {
			throw new IllegalStateException("broken answer");
		};
		this.series.outdated();
		assertThat(this.series.latest(10)).hasSize(2);
		assertThat(this.loads).hasValue(3);
	}

	@Test
	void manyRequestsLoadOnce() throws Exception {
		CountDownLatch release = new CountDownLatch(1);
		this.history = () -> {
			await(release);
			return List.of(candle(-1, "9", "9", "9", "9"));
		};
		try (var executor = Executors.newFixedThreadPool(20)) {
			List<Future<List<Candle>>> results = new ArrayList<>();
			for (int i = 0; i < 20; i++) {
				results.add(executor.submit(() -> this.series.latest(10)));
			}
			Thread.sleep(100);
			release.countDown();
			for (var result : results) {
				assertThat(result.get()).hasSize(1);
			}
		}
		assertThat(this.loads).hasValue(1);
	}

	@Test
	void ticksAndReadersDoNotWaitForASlowLoad() throws Exception {
		tick(0, "10");
		this.series.latest(10);
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		this.history = () -> {
			started.countDown();
			await(release);
			return List.of(candle(0, "9", "10", "9", "10"));
		};
		this.series.outdated();
		try (var executor = Executors.newSingleThreadExecutor()) {
			var slow = executor.submit(() -> this.series.latest(10));
			assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();

			tick(30, "12");
			assertThat(this.series.latest(10)).containsExactly(candle(0, "10", "12", "10", "12"));
			// A second gap while the first is being filled needs another load
			this.series.outdated();

			release.countDown();
			assertThat(slow.get()).containsExactly(candle(0, "9", "12", "9", "12"));
		}
		this.series.latest(10);
		assertThat(this.loads).hasValue(3);
	}

	private void tick(int second, String bid) {
		BigDecimal price = new BigDecimal(bid);
		this.series.add(new Tick("XAUUSD", price, price, NOON.plusSeconds(second)));
	}

	private static Candle candle(int minute, String open, String high, String low, String close) {
		return new Candle(NOON.plus(Duration.ofMinutes(minute)), new BigDecimal(open), new BigDecimal(high),
				new BigDecimal(low), new BigDecimal(close));
	}

	private static void await(CountDownLatch latch) {
		try {
			latch.await();
		}
		catch (InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
