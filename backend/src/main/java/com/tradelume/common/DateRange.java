package com.tradelume.common;

import java.time.LocalDate;

import com.tradelume.common.error.ApiException;
import org.jspecify.annotations.Nullable;

/** Trading dates, both inclusive and optional. */
public record DateRange(@Nullable LocalDate from, @Nullable LocalDate to) {

	private static final LocalDate FIRST = LocalDate.of(2000, 1, 1);

	private static final LocalDate LAST = LocalDate.of(2100, 12, 31);

	/** Throws a validation error for dates from a request that make no sense. */
	public static DateRange check(@Nullable LocalDate from, @Nullable LocalDate to) {
		checkLimits("from", from);
		checkLimits("to", to);
		if (from != null && to != null && from.isAfter(to)) {
			throw ApiException.invalid("to", "must not be before from");
		}
		return new DateRange(from, to);
	}

	public LocalDate fromOrFirst() {
		// A late cutoff or a timezone can move a trade just past the limits.
		return (this.from != null) ? this.from : FIRST.minusDays(7);
	}

	public LocalDate toOrLast() {
		return (this.to != null) ? this.to : LAST.plusDays(7);
	}

	private static void checkLimits(String field, @Nullable LocalDate date) {
		if (date != null && (date.isBefore(FIRST) || date.isAfter(LAST))) {
			throw ApiException.invalid(field, "must be between 2000 and 2100");
		}
	}

}
