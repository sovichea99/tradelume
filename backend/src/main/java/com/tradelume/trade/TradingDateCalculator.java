package com.tradelume.trade;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Finds the day a moment belongs to for a user, see docs/ARCHITECTURE.md. */
public final class TradingDateCalculator {

	private TradingDateCalculator() {
	}

	/**
	 * From the cutoff on, the next day has started. A cutoff at midnight means normal calendar days.
	 * The local clock decides, also when daylight saving time changes.
	 */
	public static LocalDate tradingDate(Instant moment, ZoneId timezone, LocalTime cutoff) {
		ZonedDateTime local = moment.atZone(timezone);
		boolean nextDay = !cutoff.equals(LocalTime.MIDNIGHT) && !local.toLocalTime().isBefore(cutoff);
		return nextDay ? local.toLocalDate().plusDays(1) : local.toLocalDate();
	}

}
