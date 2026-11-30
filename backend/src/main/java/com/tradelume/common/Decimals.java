package com.tradelume.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.jspecify.annotations.Nullable;

public final class Decimals {

	private static final int MIN_SCALE = 2;

	private Decimals() {
	}

	/** Drops the zeros that NUMERIC(18,5) adds, but keeps at least two decimals. Never rounds. */
	public static @Nullable BigDecimal trim(@Nullable BigDecimal value) {
		if (value == null) {
			return null;
		}
		BigDecimal stripped = value.stripTrailingZeros();
		return (stripped.scale() < MIN_SCALE) ? stripped.setScale(MIN_SCALE, RoundingMode.UNNECESSARY) : stripped;
	}

}
