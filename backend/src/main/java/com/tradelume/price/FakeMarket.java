package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.random.RandomGenerator;

/** Made-up prices: a random walk that is pulled back towards where it started. Counts in whole cents. */
class FakeMarket {

	private static final String SYMBOL = "XAUUSD";

	private static final long START = 363_000;

	private static final int MAX_STEP = 30;

	/** The higher, the further the price wanders off. */
	private static final long PULL = 1000;

	private static final int MIN_SPREAD = 10;

	private static final int MAX_SPREAD = 35;

	private final RandomGenerator random;

	private final FakeHistory history;

	private long bid = START;

	FakeMarket(RandomGenerator random, Instant started) {
		this.random = random;
		this.history = new FakeHistory(started, START);
	}

	/** Everything up to now, as if the market had always been there. */
	List<Candle> candles(Timeframe timeframe, int count, Instant now) {
		return this.history.candles(timeframe, count, now);
	}

	Tick next(Instant time) {
		this.bid += this.random.nextInt(-MAX_STEP, MAX_STEP + 1) - (this.bid - START) / PULL;
		this.history.record(time, this.bid);
		long ask = this.bid + this.random.nextInt(MIN_SPREAD, MAX_SPREAD + 1);
		return new Tick(SYMBOL, BigDecimal.valueOf(this.bid, 2), BigDecimal.valueOf(ask, 2), time);
	}

}
