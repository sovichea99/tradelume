package com.tradelume.trade;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class TradingDateCalculatorTests {

	@ParameterizedTest
	@CsvSource({
			// midnight cutoff: calendar days
			"2026-11-30T00:00:00Z, UTC, 00:00, 2026-11-30", "2026-11-30T23:59:59.999999Z, UTC, 00:00, 2026-11-30",
			"2026-12-01T00:00:00Z, UTC, 00:00, 2026-12-01",
			// the exact cutoff belongs to the next day
			"2026-11-30T16:59:59.999999Z, UTC, 17:00, 2026-11-30", "2026-11-30T17:00:00Z, UTC, 17:00, 2026-12-01",
			"2026-11-30T23:59:59Z, UTC, 17:00, 2026-12-01", "2026-12-01T00:00:00Z, UTC, 17:00, 2026-12-01",
			"2026-12-01T16:59:59Z, UTC, 17:00, 2026-12-01",
			// cutoffs next to midnight
			"2026-11-30T00:00:00Z, UTC, 00:01, 2026-11-30", "2026-11-30T00:01:00Z, UTC, 00:01, 2026-12-01",
			"2026-11-30T23:58:59Z, UTC, 23:59, 2026-11-30", "2026-11-30T23:59:00Z, UTC, 23:59, 2026-12-01" })
	void appliesTheCutoff(Instant moment, ZoneId timezone, LocalTime cutoff, LocalDate expected) {
		assertThat(TradingDateCalculator.tradingDate(moment, timezone, cutoff)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({
			// +07:00
			"2026-11-30T16:59:59Z, Asia/Phnom_Penh, 00:00, 2026-11-30",
			"2026-11-30T17:00:00Z, Asia/Phnom_Penh, 00:00, 2026-12-01",
			"2026-11-30T09:59:59Z, Asia/Phnom_Penh, 17:00, 2026-11-30",
			"2026-11-30T10:00:00Z, Asia/Phnom_Penh, 17:00, 2026-12-01",
			// -05:00 in winter: local day is still the 29th
			"2026-11-30T04:59:59Z, America/New_York, 00:00, 2026-11-29",
			"2026-11-30T21:59:59Z, America/New_York, 17:00, 2026-11-30",
			"2026-11-30T22:00:00Z, America/New_York, 17:00, 2026-12-01",
			// offsets that are not whole hours, and the furthest ones
			"2026-11-30T18:29:59Z, Asia/Kolkata, 00:00, 2026-11-30", "2026-11-30T18:30:00Z, Asia/Kolkata, 00:00, 2026-12-01",
			"2026-11-30T18:15:00Z, Asia/Kathmandu, 00:00, 2026-12-01",
			"2026-11-30T10:00:00Z, Pacific/Kiritimati, 00:00, 2026-12-01",
			"2026-11-30T10:59:59Z, Pacific/Pago_Pago, 00:00, 2026-11-29" })
	void usesTheTimezoneOfTheUser(Instant moment, ZoneId timezone, LocalTime cutoff, LocalDate expected) {
		assertThat(TradingDateCalculator.tradingDate(moment, timezone, cutoff)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({
			// New York, 17:00 is 22:00Z in winter and 21:00Z in summer. The clock changed on 2026-03-08.
			"2026-03-06T21:30:00Z, 17:00, 2026-03-06", "2026-03-09T21:30:00Z, 17:00, 2026-03-10",
			// ... and back on 2026-11-01.
			"2026-10-30T21:30:00Z, 17:00, 2026-10-31", "2026-11-02T21:30:00Z, 17:00, 2026-11-02",
			// spring: 02:30 does not exist, the clock jumps from 01:59:59 to 03:00
			"2026-03-08T06:59:59Z, 02:30, 2026-03-08", "2026-03-08T07:00:00Z, 02:30, 2026-03-09",
			// autumn: 01:30 happens twice, and the local clock decides both times
			"2026-11-01T05:29:59Z, 01:30, 2026-11-01", "2026-11-01T05:30:00Z, 01:30, 2026-11-02",
			"2026-11-01T06:00:00Z, 01:30, 2026-11-01", "2026-11-01T06:30:00Z, 01:30, 2026-11-02" })
	void followsDaylightSavingTime(Instant moment, LocalTime cutoff, LocalDate expected) {
		assertThat(TradingDateCalculator.tradingDate(moment, ZoneId.of("America/New_York"), cutoff))
			.isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "2026-01-31T17:00:00Z, 2026-02-01", "2026-12-31T17:00:00Z, 2027-01-01",
			"2027-02-28T17:00:00Z, 2027-03-01", "2028-02-28T17:00:00Z, 2028-02-29", "2028-02-29T17:00:00Z, 2028-03-01",
			// the Friday evening session counts for Saturday: the rule does not skip weekends
			"2026-11-27T17:00:00Z, 2026-11-28" })
	void crossesMonthsYearsAndLeapDays(Instant moment, LocalDate expected) {
		assertThat(TradingDateCalculator.tradingDate(moment, ZoneId.of("UTC"), LocalTime.of(17, 0)))
			.isEqualTo(expected);
	}

	@Test
	void doesNotDependOnTheTimezoneOfTheServer() {
		TimeZone original = TimeZone.getDefault();
		try {
			for (String server : new String[] { "UTC", "Asia/Phnom_Penh", "America/New_York" }) {
				TimeZone.setDefault(TimeZone.getTimeZone(server));
				assertThat(TradingDateCalculator.tradingDate(Instant.parse("2026-11-30T10:00:00Z"),
						ZoneId.of("Asia/Phnom_Penh"), LocalTime.of(17, 0)))
					.isEqualTo(LocalDate.of(2026, 12, 1));
			}
		}
		finally {
			TimeZone.setDefault(original);
		}
	}

	@Test
	void everyDayIsCoveredExactlyOnceWithoutClockChanges() {
		ZoneId timezone = ZoneId.of("Asia/Phnom_Penh");
		Instant start = Instant.parse("2026-11-30T10:00:00Z");
		for (int minute = 0; minute < 3 * 24 * 60; minute++) {
			assertThat(TradingDateCalculator.tradingDate(start.plusSeconds(minute * 60L), timezone,
					LocalTime.of(17, 0)))
				.isEqualTo(LocalDate.of(2026, 12, 1).plusDays(minute / (24 * 60)));
		}
	}

}
