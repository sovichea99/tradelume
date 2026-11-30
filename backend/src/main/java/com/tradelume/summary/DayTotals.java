package com.tradelume.summary;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/** The closed trades of one account and day. Break-even trades are neither wins nor losses. */
public record DayTotals(@Nullable BigDecimal pnl, long tradeCount, long wins, long losses) {
}
