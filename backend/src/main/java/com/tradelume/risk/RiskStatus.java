package com.tradelume.risk;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/** Amounts are in dollars. */
record RiskStatus(LocalDate today, Instant nextDayAt, BigDecimal pnl, BigDecimal loss,
		@Nullable BigDecimal dailyLossLimit, LimitLevel lossLevel, long tradesToday,
		@Nullable Integer maxTradesPerDay, LimitLevel tradesLevel) {
}
