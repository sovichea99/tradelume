package com.tradelume.price;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * The usual hours of spot gold: five sessions a week, each from 18:00 to 17:00 the next day in New York.
 * The first starts on Sunday, the last ends on Friday. Holidays are not known.
 */
final class MarketHours {

	private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

	private static final LocalTime OPEN = LocalTime.of(18, 0);

	private static final LocalTime CLOSE = LocalTime.of(17, 0);

	private MarketHours() {
	}

	/** When the current session started, or empty while the market is closed. */
	static Optional<Instant> openSince(Instant moment) {
		ZonedDateTime local = moment.atZone(NEW_YORK);
		LocalDate day = local.toLocalTime().isBefore(OPEN) ? local.toLocalDate().minusDays(1) : local.toLocalDate();
		if (day.getDayOfWeek() == DayOfWeek.FRIDAY || day.getDayOfWeek() == DayOfWeek.SATURDAY) {
			return Optional.empty();
		}
		boolean closed = !local.isBefore(day.plusDays(1).atTime(CLOSE).atZone(NEW_YORK));
		return closed ? Optional.empty() : Optional.of(day.atTime(OPEN).atZone(NEW_YORK).toInstant());
	}

}
