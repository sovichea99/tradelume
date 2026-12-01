package com.tradelume.analytics;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

enum BreakdownBy {

	SESSION, WEEKDAY, HOUR, SETUP, MISTAKE;

	static Optional<BreakdownBy> of(String code) {
		return Arrays.stream(values()).filter((by) -> by.code().equals(code)).findFirst();
	}

	String code() {
		return name().toLowerCase(Locale.ROOT);
	}

}
