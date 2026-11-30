package com.tradelume.price;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

enum Timeframe {

	M1("1m", Duration.ofMinutes(1)), M5("5m", Duration.ofMinutes(5)), M15("15m", Duration.ofMinutes(15)),
	H1("1h", Duration.ofHours(1)), H4("4h", Duration.ofHours(4)), D1("1d", Duration.ofDays(1));

	private final String code;

	private final Duration length;

	Timeframe(String code, Duration length) {
		this.code = code;
		this.length = length;
	}

	static Optional<Timeframe> of(String code) {
		return Arrays.stream(values()).filter((timeframe) -> timeframe.code.equals(code)).findFirst();
	}

	Duration length() {
		return this.length;
	}

	/** The start of the candle a moment belongs to. All timeframes divide a UTC day evenly. */
	Instant start(Instant moment) {
		long seconds = this.length.toSeconds();
		return Instant.ofEpochSecond(Math.floorDiv(moment.getEpochSecond(), seconds) * seconds);
	}

}
