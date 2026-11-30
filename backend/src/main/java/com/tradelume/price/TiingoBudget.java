package com.tradelume.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Counts what is used of the free plan, and stops before its end. Starts from zero when the server starts. */
class TiingoBudget {

	private static final Logger log = LoggerFactory.getLogger(TiingoBudget.class);

	/** Tiingo starts a month at midnight there. */
	private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

	private static final long MEGABYTE = 1_000_000;

	private static final Duration LOG_EVERY = Duration.ofHours(1);

	private final int requestsPerHour;

	private final long bytesPerMonth;

	private final Clock clock;

	private final Deque<Instant> requests = new ArrayDeque<>();

	private YearMonth month;

	private long bytes;

	private Instant logged;

	TiingoBudget(int requestsPerHour, int megabytesPerMonth, Clock clock) {
		this.requestsPerHour = requestsPerHour;
		this.bytesPerMonth = megabytesPerMonth * MEGABYTE;
		this.clock = clock;
		this.logged = clock.instant();
		this.month = YearMonth.from(this.logged.atZone(NEW_YORK));
	}

	/** Throws if another request could go over the limit. */
	synchronized void request() {
		Instant now = this.clock.instant();
		while (!this.requests.isEmpty() && !this.requests.peek().isAfter(now.minus(Duration.ofHours(1)))) {
			this.requests.remove();
		}
		if (this.requests.size() >= this.requestsPerHour) {
			throw new PriceProviderException("The hourly requests to Tiingo are used up");
		}
		checkBytes();
		this.requests.add(now);
	}

	synchronized void checkBytes() {
		startMonth();
		if (this.bytes >= this.bytesPerMonth) {
			throw new PriceProviderException("The monthly data from Tiingo is used up");
		}
	}

	/** Returns whether there is something left. */
	synchronized boolean received(long count) {
		startMonth();
		this.bytes += count;
		Instant now = this.clock.instant();
		if (Duration.between(this.logged, now).compareTo(LOG_EVERY) >= 0) {
			this.logged = now;
			log.info("Data received from Tiingo this month, since the server started: {} MB", this.bytes / MEGABYTE);
		}
		return this.bytes < this.bytesPerMonth;
	}

	private void startMonth() {
		YearMonth current = YearMonth.from(this.clock.instant().atZone(NEW_YORK));
		if (!current.equals(this.month)) {
			this.month = current;
			this.bytes = 0;
		}
	}

}
