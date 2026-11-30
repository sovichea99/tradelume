package com.tradelume.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the one connection to the price provider, and knows the latest price. Everything except receiving
 * ticks and reading the latest price runs on the scheduler, so the other fields need no locks.
 */
class PriceFeed {

	private static final Logger log = LoggerFactory.getLogger(PriceFeed.class);

	private static final double MAX_SHORTENING = 0.2;

	private final PriceProvider provider;

	private final PriceProperties.Feed properties;

	private final FeedScheduler scheduler;

	private final Clock clock;

	private final RandomGenerator random;

	private final CandleService candles;

	private final Consumer<PriceUpdate> publisher;

	private final AtomicReference<@Nullable Tick> latest = new AtomicReference<>();

	private @Nullable Session session;

	private int failures;

	private @Nullable PriceUpdate published;

	private boolean stopped;

	PriceFeed(PriceProvider provider, PriceProperties.Feed properties, FeedScheduler scheduler, Clock clock,
			RandomGenerator random, CandleService candles, Consumer<PriceUpdate> publisher) {
		this.provider = provider;
		this.properties = properties;
		this.scheduler = scheduler;
		this.clock = clock;
		this.random = random;
		this.candles = candles;
		this.publisher = publisher;
	}

	void start() {
		this.scheduler.execute(this::connect);
		this.scheduler.every(this::publish, this.properties.publishEvery());
		this.scheduler.every(this::replaceSilentConnection, Duration.ofSeconds(1));
	}

	void stop() {
		this.scheduler.execute(() -> {
			this.stopped = true;
			closeSession();
		});
		this.scheduler.close();
	}

	/** Can be called by any thread. */
	PriceUpdate latest() {
		Tick tick = this.latest.get();
		return PriceUpdate.of(tick, status(tick, this.clock.instant()), this.provider.isSimulated(),
				this.candles.currentMinute());
	}

	private PriceStatus status(@Nullable Tick tick, Instant now) {
		if (tick != null && !isOld(tick.time(), now)) {
			return PriceStatus.LIVE;
		}
		Optional<Instant> opened = MarketHours.openSince(now);
		// In the first seconds of a session there has been no time for a price yet.
		return (opened.isPresent() && isOld(opened.get(), now)) ? PriceStatus.STALE : PriceStatus.CLOSED;
	}

	private boolean isOld(Instant time, Instant now) {
		return Duration.between(time, now).compareTo(this.properties.staleAfter()) >= 0;
	}

	private void connect() {
		if (this.stopped) {
			return;
		}
		Session opening = new Session(this.clock.instant());
		this.session = opening;
		try {
			opening.connection = this.provider.connect(opening);
			log.info("Connected to the price provider");
		}
		catch (RuntimeException ex) {
			lost(opening, ex);
		}
	}

	/** Ignores news about a connection that was already replaced. */
	private void lost(Session lost, Throwable cause) {
		if (this.stopped || this.session != lost) {
			return;
		}
		closeSession();
		Duration delay = nextDelay();
		log.warn("No connection to the price provider, trying again in {} ms: {}", delay.toMillis(),
				cause.getMessage());
		this.scheduler.schedule(this::connect, delay);
	}

	private void closeSession() {
		Session closing = this.session;
		this.session = null;
		if (closing != null && closing.connection != null) {
			try {
				closing.connection.close();
			}
			catch (RuntimeException ex) {
				log.warn("Could not close the connection to the price provider", ex);
			}
		}
	}

	/** Doubles with every failure, and is a little random so that clients of a provider do not return all at once. */
	private Duration nextDelay() {
		long min = this.properties.reconnectMin().toMillis();
		long max = this.properties.reconnectMax().toMillis();
		long delay = Math.min(max, min << Math.min(this.failures, 20));
		this.failures++;
		return Duration.ofMillis(Math.round(delay * (1 - MAX_SHORTENING * this.random.nextDouble())));
	}

	/** Some connections stay open without ever delivering anything again. */
	private void replaceSilentConnection() {
		Session current = this.session;
		Instant now = this.clock.instant();
		if (current == null || MarketHours.openSince(now).isEmpty()) {
			return;
		}
		Instant opened = MarketHours.openSince(now).get();
		Instant since = current.lastTick.isAfter(opened) ? current.lastTick : opened;
		if (Duration.between(since, now).compareTo(this.properties.replaceAfter()) >= 0) {
			lost(current, new PriceProviderException("The connection was silent for too long"));
		}
	}

	private void publish() {
		PriceUpdate update = latest();
		if (!update.equals(this.published)) {
			this.published = update;
			this.publisher.accept(update);
		}
	}

	private void received(Session from, Tick tick) {
		Instant now = this.clock.instant();
		from.lastTick = now;
		// A provider whose clock is ahead must not keep a price live for longer.
		Tick bounded = tick.time().isAfter(now) ? new Tick(tick.symbol(), tick.bid(), tick.ask(), now) : tick;
		Tick current = this.latest.accumulateAndGet(bounded,
				(before, next) -> (before != null && next.time().isBefore(before.time())) ? before : next);
		if (!from.delivered) {
			from.delivered = true;
			this.candles.connected();
			this.scheduler.execute(() -> {
				if (this.session == from) {
					this.failures = 0;
				}
			});
		}
		// An old quote sent on connecting says nothing about the candles since then.
		if (current == bounded && !isOld(bounded.time(), now)) {
			this.candles.add(bounded);
		}
	}

	private final class Session implements PriceListener {

		private @Nullable PriceConnection connection;

		private volatile Instant lastTick;

		private volatile boolean delivered;

		private Session(Instant opened) {
			this.lastTick = opened;
		}

		@Override
		public void onTick(Tick tick) {
			received(this, tick);
		}

		@Override
		public void onLost(Throwable cause) {
			PriceFeed.this.scheduler.execute(() -> lost(this, cause));
		}

	}

}
