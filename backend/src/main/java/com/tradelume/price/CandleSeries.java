package com.tradelume.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantLock;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The candles of one timeframe. Ticks must never wait for the history to load, so there are two locks:
 * one for the data, held only briefly, and one that lets a single request load.
 */
class CandleSeries {

	static final int MAX_CANDLES = 1000;

	private static final Logger log = LoggerFactory.getLogger(CandleSeries.class);

	private static final Duration RETRY_AFTER = Duration.ofSeconds(10);

	private final Timeframe timeframe;

	private final PriceProvider provider;

	private final Clock clock;

	private final ReentrantLock loading = new ReentrantLock();

	private final TreeMap<Instant, Candle> candles = new TreeMap<>();

	private boolean loaded;

	/** Counts up with every gap, so that a gap during loading is not forgotten. */
	private long gaps = 1;

	private long gapsFilled;

	private Instant retryAt = Instant.MIN;

	CandleSeries(Timeframe timeframe, PriceProvider provider, Clock clock) {
		this.timeframe = timeframe;
		this.provider = provider;
		this.clock = clock;
	}

	synchronized void add(Tick tick) {
		Instant start = this.timeframe.start(tick.time());
		if (!this.candles.isEmpty() && start.isBefore(this.candles.lastKey())) {
			return;
		}
		this.candles.compute(start,
				(time, candle) -> (candle == null) ? Candle.first(time, tick.bid()) : candle.with(tick.bid()));
		trim();
	}

	synchronized void outdated() {
		this.gaps++;
	}

	synchronized @Nullable Candle last() {
		return this.candles.isEmpty() ? null : this.candles.lastEntry().getValue();
	}

	/** Returns null if there is no history and it cannot be loaded. */
	@Nullable List<Candle> latest(int limit) {
		if (needsLoading()) {
			load();
		}
		return read(limit);
	}

	private synchronized boolean needsLoading() {
		return this.gapsFilled < this.gaps && !this.clock.instant().isBefore(this.retryAt);
	}

	private void load() {
		// Who already has candles does not wait while another request loads newer ones.
		if (isLoaded()) {
			if (!this.loading.tryLock()) {
				return;
			}
		}
		else {
			this.loading.lock();
		}
		try {
			if (!needsLoading()) {
				return;
			}
			long filling = currentGaps();
			merge(this.provider.candles(this.timeframe, MAX_CANDLES), filling);
		}
		catch (RuntimeException ex) {
			log.warn("Could not load the {} candles: {}", this.timeframe, ex.getMessage());
			failed();
		}
		finally {
			this.loading.unlock();
		}
	}

	private synchronized boolean isLoaded() {
		return this.loaded;
	}

	private synchronized long currentGaps() {
		return this.gaps;
	}

	private synchronized void failed() {
		this.retryAt = this.clock.instant().plus(RETRY_AFTER);
	}

	/** The history is complete, except that its last candle may be older than the ticks that arrived meanwhile. */
	private synchronized void merge(List<Candle> history, long filled) {
		TreeMap<Instant, Candle> live = new TreeMap<>(this.candles);
		this.candles.clear();
		history.forEach((candle) -> this.candles.put(candle.time(), candle));
		Instant end = this.candles.isEmpty() ? Instant.MIN : this.candles.lastKey();
		live.tailMap(end, true).forEach((time, candle) -> this.candles.merge(time, candle, Candle::continuedBy));
		trim();
		this.loaded = true;
		this.gapsFilled = filled;
	}

	private synchronized @Nullable List<Candle> read(int limit) {
		if (!this.loaded) {
			return null;
		}
		List<Candle> all = new ArrayList<>(this.candles.values());
		return List.copyOf(all.subList(Math.max(0, all.size() - limit), all.size()));
	}

	private void trim() {
		while (this.candles.size() > MAX_CANDLES) {
			this.candles.pollFirstEntry();
		}
	}

}
