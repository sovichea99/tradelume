package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Time only moves when a test moves it, so nothing here depends on the speed of the machine. */
class PriceFeedTests {

	/** A Monday, 13:00 in New York: the market is open. */
	private static final Instant OPEN = Instant.parse("2026-11-30T18:00:00Z");

	private final ManualTime time = new ManualTime(OPEN);

	private final TestProvider provider = new TestProvider();

	private final CandleService candles = new CandleService(this.provider, this.time.clock());

	private final List<PriceUpdate> published = new ArrayList<>();

	private double random;

	private final PriceFeed feed = new PriceFeed(this.provider,
			new PriceProperties.Feed(Duration.ofMillis(250), Duration.ofSeconds(15), Duration.ofSeconds(30),
					Duration.ofSeconds(1), Duration.ofSeconds(60)),
			this.time, this.time.clock(), new RandomGenerator() {
				@Override
				public long nextLong() {
					throw new UnsupportedOperationException();
				}

				@Override
				public double nextDouble() {
					return PriceFeedTests.this.random;
				}
			}, this.candles, this.published::add);

	@Test
	void opensOneConnection() {
		start();
		advance(Duration.ofSeconds(10));
		assertThat(this.provider.connects).hasSize(1);
		assertThat(this.provider.open()).isOne();
	}

	@Test
	void knowsTheLatestPrice() {
		start();
		tick("3630.00");
		tick("3630.50");
		PriceUpdate latest = this.feed.latest();
		assertThat(latest.symbol()).isEqualTo("XAUUSD");
		assertThat(latest.bid()).isEqualByComparingTo("3630.50");
		assertThat(latest.ask()).isEqualByComparingTo("3630.60");
		assertThat(latest.time()).isEqualTo(this.time.now);
		assertThat(latest.status()).isEqualTo(PriceStatus.LIVE);
	}

	@Test
	void hasNoPriceAtFirst() {
		assertThat(this.feed.latest().bid()).isNull();
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.STALE);
	}

	@Test
	void becomesStaleAfter15SecondsAndLiveAgain() {
		start();
		tick("3630.00");
		advance(Duration.ofMillis(14_999));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.LIVE);
		advance(Duration.ofMillis(1));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.STALE);
		assertThat(this.feed.latest().bid()).isEqualByComparingTo("3630.00");
		tick("3631.00");
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.LIVE);
	}

	@Test
	void silenceIsNotStaleWhileTheMarketIsClosed() {
		// 16:59:50 in New York, ten seconds before the break
		this.time.now = Instant.parse("2026-11-30T21:59:50Z");
		start();
		tick("3630.00");
		advance(Duration.ofSeconds(20));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.CLOSED);
		advance(Duration.ofMinutes(59));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.CLOSED);
		assertThat(this.provider.connects).hasSize(1);

		// The first 15 seconds after the opening at 18:00
		advance(Duration.between(this.time.now, Instant.parse("2026-11-30T23:00:14Z")));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.CLOSED);
		advance(Duration.ofSeconds(1));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.STALE);
	}

	@Test
	void aFreshPriceIsLiveEvenOutsideTheHours() {
		this.time.now = Instant.parse("2026-12-05T12:00:00Z");
		start();
		tick("3630.00");
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.LIVE);
	}

	@Test
	void anOldQuoteSentOnConnectingIsNotLive() {
		start();
		this.provider.send("3630.00", this.time.now.minusSeconds(3600));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.STALE);
		assertThat(this.feed.latest().bid()).isEqualByComparingTo("3630.00");
	}

	@Test
	void ignoresOutdatedTicks() {
		start();
		tick("3630.00");
		this.provider.send("3600.00", this.time.now.minusSeconds(1));
		assertThat(this.feed.latest().bid()).isEqualByComparingTo("3630.00");
	}

	@Test
	void aClockThatIsAheadDoesNotKeepAPriceLive() {
		start();
		this.provider.send("3630.00", this.time.now.plusSeconds(3600));
		assertThat(this.feed.latest().time()).isEqualTo(this.time.now);
		tick("3631.00");
		assertThat(this.feed.latest().bid()).isEqualByComparingTo("3631.00");
		advance(Duration.ofSeconds(15));
		assertThat(this.feed.latest().status()).isEqualTo(PriceStatus.STALE);
	}

	@Test
	void publishesAtMostFourTimesASecondAndAlwaysTheNewest() {
		start();
		for (int i = 0; i < 100; i++) {
			advance(Duration.ofMillis(10));
			tick("36%02d.00".formatted(i));
		}
		advance(Duration.ofMillis(250));
		List<PriceUpdate> prices = this.published.stream().filter((update) -> update.bid() != null).toList();
		assertThat(prices).hasSizeBetween(4, 5);
		assertThat(prices.getLast().bid()).isEqualByComparingTo("3699.00");
	}

	@Test
	void publishesOnlyChanges() {
		start();
		tick("3630.00");
		advance(Duration.ofSeconds(10));
		assertThat(statuses()).containsExactly(PriceStatus.LIVE);
		advance(Duration.ofSeconds(10));
		assertThat(statuses()).containsExactly(PriceStatus.LIVE, PriceStatus.STALE);
	}

	@Test
	void reconnectsWithGrowingDelays() {
		this.provider.refuse = true;
		start();
		advance(Duration.ofSeconds(1 + 2 + 4 + 8 + 16 + 32 + 60 + 60));
		assertThat(this.provider.delays()).containsExactly(1000L, 2000L, 4000L, 8000L, 16000L, 32000L, 60000L, 60000L);
		// The shift must not overflow after many failures
		advance(Duration.ofHours(2));
		assertThat(this.provider.delays()).last().isEqualTo(60000L);

		this.provider.refuse = false;
		advance(Duration.ofSeconds(60));
		assertThat(this.provider.open()).isOne();
	}

	@Test
	void theDelayIsALittleRandomButNeverLonger() {
		this.random = 1;
		this.provider.refuse = true;
		start();
		advance(Duration.ofMillis(800 + 1600));
		assertThat(this.provider.delays()).containsExactly(800L, 1600L);
	}

	@Test
	void reconnectsAfterALostConnection() {
		start();
		tick("3630.00");
		this.provider.lose();
		assertThat(this.provider.open()).isZero();
		advance(Duration.ofMillis(999));
		assertThat(this.provider.connects).hasSize(1);
		advance(Duration.ofMillis(1));
		assertThat(this.provider.open()).isOne();
	}

	@Test
	void theDelayStartsAgainOnlyAfterAPrice() {
		start();
		this.provider.lose();
		advance(Duration.ofSeconds(1));
		this.provider.lose();
		advance(Duration.ofSeconds(2));
		// Two connections without a price: the delay keeps growing
		this.provider.lose();
		advance(Duration.ofSeconds(4));
		assertThat(this.provider.delays()).containsExactly(1000L, 2000L, 4000L);

		tick("3630.00");
		this.provider.lose();
		advance(Duration.ofSeconds(1));
		assertThat(this.provider.delays()).last().isEqualTo(1000L);
	}

	@Test
	void ignoresNewsFromAReplacedConnection() {
		start();
		PriceListener old = this.provider.listener;
		this.provider.lose();
		advance(Duration.ofSeconds(1));
		old.onLost(new IllegalStateException("again"));
		advance(Duration.ofSeconds(10));
		assertThat(this.provider.connects).hasSize(2);
		assertThat(this.provider.open()).isOne();
	}

	@Test
	void replacesASilentConnection() {
		start();
		tick("3630.00");
		advance(Duration.ofSeconds(29));
		assertThat(this.provider.connects).hasSize(1);
		advance(Duration.ofSeconds(1));
		assertThat(this.provider.open()).isZero();
		advance(Duration.ofSeconds(1));
		assertThat(this.provider.connects).hasSize(2);
		assertThat(this.provider.open()).isOne();
	}

	@Test
	void keepsASilentConnectionOverTheWeekend() {
		this.time.now = Instant.parse("2026-12-04T22:00:00Z");
		start();
		advance(Duration.between(this.time.now, Instant.parse("2026-12-06T23:00:29Z")));
		assertThat(this.provider.connects).hasSize(1);
		advance(Duration.ofSeconds(2));
		assertThat(this.provider.connects).hasSize(2);
	}

	@Test
	void stopsForGood() {
		start();
		this.feed.stop();
		assertThat(this.provider.open()).isZero();
		advance(Duration.ofMinutes(10));
		assertThat(this.provider.connects).hasSize(1);
	}

	@Test
	void stopsWhileWaitingToReconnect() {
		this.provider.refuse = true;
		start();
		this.feed.stop();
		this.provider.refuse = false;
		advance(Duration.ofMinutes(10));
		assertThat(this.provider.connects).hasSize(1);
	}

	@Test
	void updatesCarryTheMinuteBuiltFromEveryTick() {
		start();
		tick("3630.00");
		// All within one quarter of a second, so only the last one is sent
		for (String bid : List.of("3631.00", "3628.00", "3629.50")) {
			advance(Duration.ofMillis(10));
			tick(bid);
		}
		advance(Duration.ofMillis(250));
		assertThat(this.published.getLast().candle()).isEqualTo(candle("2026-11-30T18:00:00Z", "3630.00", "3631.00",
				"3628.00", "3629.50"));

		advance(Duration.ofMinutes(1));
		tick("3632.00");
		assertThat(this.feed.latest().candle())
			.isEqualTo(candle("2026-11-30T18:01:00Z", "3632.00", "3632.00", "3632.00", "3632.00"));
	}

	@Test
	void oldAndOutdatedTicksDoNotChangeCandles() {
		start();
		this.provider.send("3000.00", this.time.now.minusSeconds(20));
		assertThat(this.feed.latest().candle()).isNull();
		advance(Duration.ofSeconds(5));
		tick("3630.00");
		this.provider.send("3000.00", this.time.now.minusSeconds(1));
		assertThat(this.feed.latest().candle().low()).isEqualByComparingTo("3630.00");
	}

	@Test
	void historyIsLoadedAgainAfterAReconnect() {
		start();
		tick("3630.00");
		this.candles.latest(Timeframe.M1, 10);
		this.candles.latest(Timeframe.M1, 10);
		assertThat(this.provider.loads).isOne();
		this.provider.lose();
		advance(Duration.ofSeconds(1));
		this.candles.latest(Timeframe.M1, 10);
		assertThat(this.provider.loads).isOne();
		tick("3631.00");
		this.candles.latest(Timeframe.M1, 10);
		this.candles.latest(Timeframe.M1, 10);
		assertThat(this.provider.loads).isEqualTo(2);
	}

	private static Candle candle(String time, String open, String high, String low, String close) {
		return new Candle(Instant.parse(time), new BigDecimal(open), new BigDecimal(high), new BigDecimal(low),
				new BigDecimal(close));
	}

	private void start() {
		this.feed.start();
		advance(Duration.ZERO);
	}

	private void advance(Duration duration) {
		this.time.advance(duration);
	}

	private void tick(String bid) {
		this.provider.send(bid, this.time.now);
		this.time.advance(Duration.ZERO);
	}

	private List<PriceStatus> statuses() {
		return this.published.stream().filter((update) -> update.bid() != null).map(PriceUpdate::status).toList();
	}

	private final class TestProvider implements PriceProvider {

		private final List<Instant> connects = new ArrayList<>();

		private final List<Instant> losses = new ArrayList<>();

		private boolean refuse;

		private PriceListener listener;

		private int open;

		private int loads;

		private List<Candle> history = List.of();

		@Override
		public PriceConnection connect(PriceListener listener) {
			this.connects.add(PriceFeedTests.this.time.now);
			if (this.refuse) {
				this.losses.add(PriceFeedTests.this.time.now);
				throw new PriceProviderException("refused");
			}
			this.listener = listener;
			this.open++;
			return new PriceConnection() {
				private boolean closed;

				@Override
				public void close() {
					if (!this.closed) {
						this.closed = true;
						TestProvider.this.open--;
					}
				}
			};
		}

		@Override
		public boolean isSimulated() {
			return false;
		}

		@Override
		public List<Candle> candles(Timeframe timeframe, int count) {
			this.loads++;
			return this.history;
		}

		void send(String bid, Instant time) {
			BigDecimal price = new BigDecimal(bid);
			this.listener.onTick(new Tick("XAUUSD", price, price.add(new BigDecimal("0.10")), time));
		}

		void lose() {
			this.losses.add(PriceFeedTests.this.time.now);
			this.listener.onLost(new PriceProviderException("lost"));
			PriceFeedTests.this.time.advance(Duration.ZERO);
		}

		int open() {
			return this.open;
		}

		/** The time from each loss or refusal to the next attempt. */
		List<Long> delays() {
			List<Long> delays = new ArrayList<>();
			for (Instant loss : this.losses) {
				this.connects.stream()
					.filter((connect) -> connect.isAfter(loss))
					.findFirst()
					.ifPresent((next) -> delays.add(Duration.between(loss, next).toMillis()));
			}
			return delays;
		}

	}

	private static final class ManualTime implements FeedScheduler {

		private final List<Task> tasks = new ArrayList<>();

		private Instant now;

		private boolean closed;

		private long order;

		private ManualTime(Instant now) {
			this.now = now;
		}

		@Override
		public void execute(Runnable task) {
			schedule(task, Duration.ZERO);
		}

		@Override
		public void schedule(Runnable task, Duration delay) {
			if (!this.closed) {
				this.tasks.add(new Task(this.now.plus(delay), this.order++, task));
			}
		}

		@Override
		public void every(Runnable task, Duration period) {
			schedule(() -> {
				task.run();
				every(task, period);
			}, period);
		}

		/** Like the real one, runs what is due now and drops the rest. */
		@Override
		public void close() {
			advance(Duration.ZERO);
			this.closed = true;
			this.tasks.clear();
		}

		private void advance(Duration duration) {
			Instant end = this.now.plus(duration);
			while (true) {
				Task next = this.tasks.stream()
					.filter((task) -> !task.due.isAfter(end))
					.min(Comparator.comparing(Task::due).thenComparing(Task::order))
					.orElse(null);
				if (next == null) {
					break;
				}
				this.tasks.remove(next);
				this.now = next.due;
				next.run.run();
			}
			this.now = end;
		}

		private Clock clock() {
			return new Clock() {
				@Override
				public Instant instant() {
					return ManualTime.this.now;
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

		private record Task(Instant due, long order, Runnable run) {
		}

	}

}
