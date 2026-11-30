package com.tradelume.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Made-up prices for development and tests. Can fall silent or lose its connection on purpose. */
class FakePriceProvider implements PriceProvider {

	private static final Logger log = LoggerFactory.getLogger(FakePriceProvider.class);

	private final PriceProperties.Fake properties;

	private final Clock clock;

	private final FakeMarket market;

	private final Set<Connection> connections = ConcurrentHashMap.newKeySet();

	private volatile boolean paused;

	private volatile boolean refusing;

	FakePriceProvider(PriceProperties.Fake properties, Clock clock, RandomGenerator random) {
		this.properties = properties;
		this.clock = clock;
		this.market = new FakeMarket(random, clock.instant());
	}

	@Override
	public PriceConnection connect(PriceListener listener) {
		if (this.refusing) {
			throw new PriceProviderException("The fake provider refuses connections");
		}
		Connection connection = new Connection(listener);
		this.connections.add(connection);
		connection.start();
		return connection;
	}

	@Override
	public boolean isSimulated() {
		return true;
	}

	@Override
	public synchronized List<Candle> candles(Timeframe timeframe, int count) {
		if (this.refusing) {
			throw new PriceProviderException("The fake provider refuses to load candles");
		}
		return this.market.candles(timeframe, count, this.clock.instant());
	}

	/** Keeps connections open, but sends nothing, like a provider that hangs. */
	void pause() {
		this.paused = true;
	}

	void resume() {
		this.paused = false;
	}

	/** Loses every open connection. */
	void dropConnections() {
		this.connections.forEach(Connection::lose);
	}

	/** Makes new connections fail, like a provider that is down. */
	void refuseConnections(boolean refuse) {
		this.refusing = refuse;
	}

	int openConnections() {
		return this.connections.size();
	}

	private synchronized Tick nextTick(Instant now) {
		return this.market.next(now);
	}

	private final class Connection implements PriceConnection {

		private final PriceListener listener;

		private final Instant opened = FakePriceProvider.this.clock.instant();

		private final ScheduledExecutorService executor = Executors
			.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("fake-price").daemon().factory());

		private boolean closed;

		private Connection(PriceListener listener) {
			this.listener = listener;
		}

		private void start() {
			long nanos = FakePriceProvider.this.properties.interval().toNanos();
			this.executor.scheduleAtFixedRate(this::tick, 0, nanos, TimeUnit.NANOSECONDS);
		}

		// Calling the listener under the lock is what lets close() promise that no call follows it.
		private synchronized void tick() {
			Instant now = FakePriceProvider.this.clock.instant();
			if (this.closed || FakePriceProvider.this.paused || isScheduledPause(now)) {
				return;
			}
			try {
				this.listener.onTick(nextTick(now));
			}
			catch (RuntimeException ex) {
				log.error("A price listener failed", ex);
			}
		}

		private boolean isScheduledPause(Instant now) {
			Duration every = FakePriceProvider.this.properties.pauseEvery();
			Duration length = FakePriceProvider.this.properties.pauseFor();
			if (every.isZero() || length.isZero()) {
				return false;
			}
			long elapsed = Duration.between(this.opened, now).toMillis();
			return elapsed % every.plus(length).toMillis() >= every.toMillis();
		}

		private synchronized void lose() {
			if (this.closed) {
				return;
			}
			close();
			try {
				this.listener.onLost(new PriceProviderException("The fake provider lost the connection"));
			}
			catch (RuntimeException ex) {
				log.error("A price listener failed", ex);
			}
		}

		@Override
		public synchronized void close() {
			this.closed = true;
			this.executor.shutdown();
			FakePriceProvider.this.connections.remove(this);
		}

	}

}
