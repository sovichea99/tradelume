package com.tradelume.price;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MarketHoursTests {

	@ParameterizedTest
	@CsvSource({
			// Winter, New York is UTC-5. 2026-11-29 is a Sunday.
			"2026-11-29T22:59:59Z, ", "2026-11-29T23:00:00Z, 2026-11-29T23:00:00Z",
			"2026-11-30T21:59:59Z, 2026-11-29T23:00:00Z", "2026-11-30T22:00:00Z, ", "2026-11-30T22:59:59Z, ",
			"2026-11-30T23:00:00Z, 2026-11-30T23:00:00Z", "2026-12-03T12:00:00Z, 2026-12-02T23:00:00Z",
			"2026-12-04T21:59:59Z, 2026-12-03T23:00:00Z", "2026-12-04T22:00:00Z, ", "2026-12-04T23:30:00Z, ",
			"2026-12-05T12:00:00Z, ", "2026-12-05T23:30:00Z, ", "2026-12-06T12:00:00Z, ",
			// Summer, UTC-4. 2026-07-05 is a Sunday.
			"2026-07-05T21:59:59Z, ", "2026-07-05T22:00:00Z, 2026-07-05T22:00:00Z", "2026-07-10T20:59:59Z, 2026-07-09T22:00:00Z",
			"2026-07-10T21:00:00Z, ",
			// The clock changes on Sundays at 02:00, while the market is closed
			"2026-03-08T21:59:59Z, ", "2026-03-08T22:00:00Z, 2026-03-08T22:00:00Z", "2026-11-01T22:59:59Z, ",
			"2026-11-01T23:00:00Z, 2026-11-01T23:00:00Z" })
	void knowsTheSessions(Instant moment, Instant opened) {
		assertThat(MarketHours.openSince(moment).orElse(null)).isEqualTo(opened);
	}

	@Test
	void isOpen115HoursAWeek() {
		int minutes = 0;
		Instant start = Instant.parse("2026-11-23T00:00:00Z");
		for (int i = 0; i < 7 * 24 * 60; i++) {
			minutes += MarketHours.openSince(start.plus(Duration.ofMinutes(i))).isPresent() ? 1 : 0;
		}
		assertThat(minutes).isEqualTo(5 * 23 * 60);
	}

}
