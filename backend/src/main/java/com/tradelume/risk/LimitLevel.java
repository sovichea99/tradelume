package com.tradelume.risk;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

enum LimitLevel {

	OK, NEAR, REACHED;

	private static final BigDecimal NEAR_SHARE = new BigDecimal("0.8");

	/** A null limit is never reached. */
	static LimitLevel of(BigDecimal used, @Nullable BigDecimal limit) {
		if (limit == null || used.compareTo(limit.multiply(NEAR_SHARE)) < 0) {
			return OK;
		}
		return (used.compareTo(limit) < 0) ? NEAR : REACHED;
	}

}
